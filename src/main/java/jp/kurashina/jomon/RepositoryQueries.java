package jp.kurashina.jomon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class RepositoryQueries {
    private static final Pattern METADATA = Pattern.compile(
            "/\\*\\s*\\[REPOSITORY]\\s*(.*?)\\s*\\[/REPOSITORY]\\s*\\*/", Pattern.DOTALL);
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
    private static final String FIND_ONE = "SERVICE_FIND_ONE_BY";
    private static final List<PredicateGroup> PREDICATES = List.of(
            new PredicateGroup("by_fields", "", true),
            new PredicateGroup("by_not_fields", "Not", true),
            new PredicateGroup("is_nulls", "IsNull", false),
            new PredicateGroup("is_not_nulls", "IsNotNull", false));

    private record PredicateGroup(String key, String suffix, boolean argument) {
    }

    private record PageFilter(List<String> equal, List<String> nulls, List<String> notNulls) {
        private static final PageFilter NONE = new PageFilter(List.of(), List.of(), List.of());

        boolean excludes(String field) {
            return equal.contains(field) || nulls.contains(field) || notNulls.contains(field);
        }
    }

    private RepositoryQueries() {
    }

    static List<String> parse(Path path, String entity, String id, Map<String, String> fieldTypes,
                              Map<String, String> relations) throws IOException {
        String source = Files.readString(path);
        var matcher = METADATA.matcher(source);
        if (!matcher.find()) {
            if (source.contains("[REPOSITORY]")) {
                throw new IllegalArgumentException("Malformed repository metadata: " + path);
            }
            return List.of();
        }
        JsonNode metadata;
        try {
            metadata = JSON.readTree(matcher.group(1));
        } catch (JsonProcessingException error) {
            int line = source.substring(0, matcher.start(1)).split("\\R", -1).length;
            if (error.getLocation() != null) {
                line += Math.max(0, error.getLocation().getLineNr() - 1);
            }
            throw new IllegalArgumentException(path + ":" + line + ": " + error.getOriginalMessage(), error);
        }
        if (matcher.find() || metadata == null || !metadata.isObject()) {
            throw new IllegalArgumentException("Expected one repository metadata object: " + path);
        }
        metadata.fieldNames().forEachRemaining(key -> {
            if (!Set.of("SERVICE_FIND_BY", FIND_ONE, "ENTITY_GRAPH_FIELDS", "SERVICE_PAGINATION", "SEARCHABLE_FIELDS")
                    .contains(key)) {
                throw new UnsupportedOperationException("Unsupported repository metadata " + key + ": " + path);
            }
        });
        Graph graph = null;
        if (metadata.has("ENTITY_GRAPH_FIELDS")) {
            var fields = readFields(metadata.get("ENTITY_GRAPH_FIELDS"), fieldTypes, path);
            if (fields.size() != 1 || !relations.containsKey(fields.getFirst())) {
                throw new UnsupportedOperationException("Expected one to-one EntityGraph field: " + path);
            }
            String field = fields.getFirst();
            graph = new Graph(field, fieldTypes.get(field), relations.get(field));
        }
        var methods = new TreeMap<String, String>();
        JsonNode instructions = metadata.path("SERVICE_FIND_BY");
        if (!instructions.isMissingNode() && !instructions.isArray()) {
            throw new IllegalArgumentException("SERVICE_FIND_BY must be an array: " + path);
        }
        for (JsonNode instruction : instructions) {
            JsonNode fields = instruction.path("by_fields");
            if (!instruction.isObject() || instruction.size() != 1 || !fields.isArray() || fields.isEmpty()) {
                throw new IllegalArgumentException("Expected SERVICE_FIND_BY with nonempty by_fields: " + path);
            }
            var sortedFields = readFields(fields, fieldTypes, path).stream().sorted().toList();
            String suffix = sortedFields.stream().map(RepositoryQueries::upperFirst)
                    .collect(Collectors.joining("And"));
            String arguments = sortedFields.stream().map(name -> fieldTypes.get(name) + " " + name)
                    .collect(Collectors.joining(", "));
            String where = sortedFields.stream().map(name -> "a." + name + " = :" + name)
                    .collect(Collectors.joining(" AND "));
            String comment = "'by_fields': " + pythonList(sortedFields);
            String query = "SELECT a FROM " + entity + " a WHERE " + where;
            if (!sortedFields.equals(List.of("id"))) {
                String signature = entity + " findBy" + suffix + "(" + arguments + ");";
                methods.putIfAbsent(signature, method(comment + graphMetadata(null), null, query, signature));
            }
            if (graph != null) {
                String signature = entity + " find" + graph.withName() + "By" + suffix + "(" + arguments + ");";
                methods.putIfAbsent(signature, method(comment + graphMetadata(graph), graph, query, signature));
            }
        }
        addFindOne(methods, metadata.path(FIND_ONE), entity, fieldTypes, path);
        var result = new ArrayList<>(methods.values());
        if (metadata.has("SERVICE_PAGINATION")) {
            JsonNode pagination = metadata.get("SERVICE_PAGINATION");
            if (!pagination.isArray() || pagination.size() != 1 || !pagination.get(0).isObject()
                    || !pagination.get(0).path("searchable_fields").isBoolean()) {
                throw new UnsupportedOperationException("Expected one searchable_fields pagination instruction: " + path);
            }
            var instruction = pagination.get(0);
            instruction.fieldNames().forEachRemaining(key -> {
                if (!Set.of("by_fields", "is_nulls", "is_not_nulls", "searchable_fields").contains(key)) {
                    throw new UnsupportedOperationException("Unsupported pagination option " + key + ": " + path);
                }
            });
            PageFilter filter = new PageFilter(
                    optionalFields(instruction, "by_fields", fieldTypes, path).stream().sorted().toList(),
                    optionalFields(instruction, "is_nulls", fieldTypes, path),
                    optionalFields(instruction, "is_not_nulls", fieldTypes, path));
            boolean searches = instruction.get("searchable_fields").booleanValue();
            var search = searches ? globalSearchFields(metadata.path("SEARCHABLE_FIELDS"), fieldTypes, path)
                    : List.<String>of();
            result.addAll(pagination(entity, id, fieldTypes, search, searches, graph, filter));
        }
        return result;
    }

    private static void addFindOne(Map<String, String> methods, JsonNode instructions, String entity,
                                   Map<String, String> types, Path path) {
        if (instructions.isMissingNode()) {
            return;
        }
        if (!instructions.isArray()) {
            throw new IllegalArgumentException(FIND_ONE + " must be an array: " + path);
        }
        for (JsonNode instruction : instructions) {
            if (!instruction.isObject()) {
                throw new IllegalArgumentException("Expected an object in " + FIND_ONE + ": " + path);
            }
            var suffixes = new ArrayList<String>();
            var arguments = new ArrayList<String>();
            for (PredicateGroup predicate : PREDICATES) {
                if (!instruction.has(predicate.key())) {
                    continue;
                }
                for (String field : readFields(instruction.get(predicate.key()), types, path)) {
                    suffixes.add(upperFirst(field) + predicate.suffix());
                    if (predicate.argument()) {
                        arguments.add(types.get(field) + " " + field);
                    }
                }
            }
            if (suffixes.isEmpty()) {
                throw new IllegalArgumentException(FIND_ONE + " needs at least one predicate: " + path);
            }
            var comment = new StringBuilder("'v2_extension': '").append(FIND_ONE).append("'");
            instruction.fields().forEachRemaining(entry -> {
                String key = entry.getKey();
                JsonNode value = entry.getValue();
                if (key.equals("optional") && value.isBoolean()) {
                    comment.append(", 'optional': ").append(pythonBoolean(value.booleanValue()));
                } else if (PREDICATES.stream().anyMatch(predicate -> predicate.key().equals(key))) {
                    comment.append(", '").append(key).append("': ").append(pythonList(readFields(value, types, path)));
                } else {
                    throw new UnsupportedOperationException("Unsupported " + FIND_ONE + " option " + key + ": " + path);
                }
            });
            String resultType = instruction.path("optional").booleanValue() ? "Optional<" + entity + ">" : entity;
            String signature = resultType + " findBy" + String.join("And", suffixes)
                    + "(" + String.join(", ", arguments) + ");";
            methods.putIfAbsent(signature, method(comment.toString(), null, null, signature));
        }
    }

    private static List<String> readFields(JsonNode fields, Map<String, String> fieldTypes, Path path) {
        if (!fields.isArray()) {
            throw new UnsupportedOperationException("Expected an explicit array of field names: " + path);
        }
        var names = new LinkedHashSet<String>();
        for (JsonNode field : fields) {
            String name = field.asText();
            if (!field.isTextual() || !IDENTIFIER.matcher(name).matches() || !fieldTypes.containsKey(name)
                    || !names.add(name)) {
                throw new IllegalArgumentException("Invalid repository field " + field + ": " + path);
            }
        }
        return List.copyOf(names);
    }

    private static List<String> optionalFields(JsonNode object, String key, Map<String, String> types, Path path) {
        return object.has(key) ? readFields(object.get(key), types, path) : List.of();
    }

    private static List<String> globalSearchFields(JsonNode setting, Map<String, String> types, Path path) {
        if (setting.isArray()) {
            return readFields(setting, types, path).stream().filter(name -> types.get(name).equals("String")).toList();
        }
        if (setting.isMissingNode() || (setting.isBoolean() && !setting.booleanValue())) {
            return List.of();
        }
        if (setting.isBoolean()) {
            return types.entrySet().stream().filter(field -> field.getValue().equals("String"))
                    .map(Map.Entry::getKey).toList();
        }
        throw new IllegalArgumentException("SEARCHABLE_FIELDS must be a boolean or field array: " + path);
    }

    private static List<String> pagination(String entity, String id, Map<String, String> types,
                                           List<String> search, boolean searches, Graph graph, PageFilter filter) {
        var result = new ArrayList<String>();
        String idType = types.get(id);
        List<String> derivedSearch = search.stream().filter(name -> !filter.equal().contains(name)).toList();
        if (graph != null) {
            List<String> reloadSearch = derivedSearch.stream().filter(name -> !name.equals(id)).toList();
            for (Graph variant : new Graph[]{null, graph}) {
                String plainSearchMetadata = searches && reloadSearch.isEmpty() ? pythonList(derivedSearch) : "False";
                result.add(reload(entity, id, idType, List.of(), plainSearchMetadata, variant));
                if (!reloadSearch.isEmpty()) {
                    result.add(reload(entity, id, idType, reloadSearch, pythonList(derivedSearch), variant));
                }
            }
        }
        var pages = new TreeMap<String, String>();
        var filteredSearch = search.stream().filter(name -> !filter.excludes(name)).toList();
        page(pages, entity, id, types, filteredSearch, false, filter);
        page(pages, entity, id, types, filteredSearch, true, filter);
        if (graph != null) {
            page(pages, entity, id, types, List.of(), true, PageFilter.NONE);
            page(pages, entity, id, types, derivedSearch, true, PageFilter.NONE);
        }
        result.addAll(pages.values());
        return result;
    }

    private static String reload(String entity, String id, String idType, List<String> search,
                                 String searchMetadata, Graph graph) {
        String ids = plural(id);
        String predicate = "a." + id + " IN :" + ids;
        if (!search.isEmpty()) {
            predicate = "(" + predicate + ") AND (" + searchPredicate(search) + ")";
        }
        String comment = "'in_field': '" + id + "', 'entity_graphs': " + pythonBoolean(graph != null)
                + ", 'searchable_fields': " + searchMetadata + ", 'sort': True"
                + ", 'entity_graph_collection': " + (graph == null ? "None" : graph.metadata())
                + ", 'searchable_field_length': " + search.size();
        String signature = "List<" + entity + "> findAll" + (graph == null ? "" : graph.withName())
                + "By" + upperFirst(id) + "In(Collection<" + idType + "> " + ids
                + searchArguments(search) + ", Sort sort);";
        return method(comment, graph, "SELECT a FROM " + entity + " a WHERE " + predicate, signature);
    }

    private static void page(Map<String, String> pages, String entity, String id, Map<String, String> types,
                             List<String> search, boolean identifier, PageFilter filter) {
        var predicates = new ArrayList<String>();
        var parts = new StringBuilder();
        var arguments = new StringBuilder();
        if (!filter.equal().isEmpty()) {
            predicates.add(filter.equal().stream().map(name -> "a." + name + " = :" + name)
                    .collect(Collectors.joining(" AND ")));
            parts.append(filter.equal().stream().map(RepositoryQueries::upperFirst)
                    .collect(Collectors.joining("And")));
            filter.equal().forEach(name -> arguments.append(", ").append(types.get(name)).append(' ').append(name));
        }
        filter.nulls().forEach(name -> {
            predicates.add("a." + name + " IS NULL");
            parts.append(upperFirst(name)).append("IsNull");
        });
        filter.notNulls().forEach(name -> {
            predicates.add("a." + name + " IS NOT NULL");
            parts.append(upperFirst(name)).append("IsNotNull");
        });
        if (!search.isEmpty()) {
            predicates.add(searchPredicate(search));
        }
        String where = switch (predicates.size()) {
            case 0 -> "";
            case 1 -> " WHERE " + predicates.getFirst();
            default -> " WHERE " + String.join(") AND (", predicates).transform(value -> "(" + value + ")");
        };
        String query = "SELECT a" + (identifier ? "." + id : "") + " FROM " + entity + " a" + where;
        String signature = "Page<" + (identifier ? types.get(id) : entity) + "> fetchPage"
                + (identifier ? "Of" + upperFirst(plural(id)) : "")
                + (parts.isEmpty() ? "" : "By" + parts)
                + "(Pageable pageable" + arguments + searchArguments(search) + ");";
        String comment = "'identifier': " + pythonBoolean(identifier) + ", 'searchable_fields': "
                + searchMetadata(search) + fieldComment("by_fields", filter.equal())
                + fieldComment("is_nulls", filter.nulls()) + fieldComment("is_not_nulls", filter.notNulls())
                + ", 'entity_graph_collection': None, 'searchable_field_length': "
                + search.size();
        pages.put(signature, method(comment, null, query, signature));
    }

    private static String fieldComment(String key, List<String> fields) {
        return fields.isEmpty() ? "" : ", '" + key + "': " + pythonList(fields);
    }

    private static String searchPredicate(List<String> search) {
        return search.stream().map(name -> "a." + name + " LIKE CONCAT('%', :" + name + ", '%')")
                .collect(Collectors.joining(" OR "));
    }

    private static String searchArguments(List<String> search) {
        return search.stream().map(name -> ", String " + name).collect(Collectors.joining());
    }

    private static String searchMetadata(List<String> search) {
        return search.isEmpty() ? "False" : pythonList(search);
    }

    private static String graphMetadata(Graph graph) {
        return ", 'entity_graphs': " + pythonBoolean(graph != null) + ", 'entity_graph_collection': "
                + (graph == null ? "None" : graph.metadata());
    }

    private static String method(String comment, Graph graph, String query, String signature) {
        return "    /* {" + comment + "} */\n" + (graph == null ? "" : "    " + graph.annotation() + "\n")
                + (query == null ? "" : "    @Query(\"" + query + "\")\n")
                + "    " + signature + "\n";
    }

    private static String pythonList(List<String> fields) {
        return fields.stream().map(name -> "'" + name + "'").collect(Collectors.joining(", ", "[", "]"));
    }

    private static String pythonBoolean(boolean value) {
        return value ? "True" : "False";
    }

    private static String upperFirst(String name) {
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private static String plural(String name) {
        if (name.length() > 1 && name.endsWith("y")
                && "aeiou".indexOf(Character.toLowerCase(name.charAt(name.length() - 2))) < 0) {
            return name.substring(0, name.length() - 1) + "ies";
        }
        return name.endsWith("s") ? name + "es" : name + "s";
    }

    private record Graph(String field, String type, String relation) {
        String withName() {
            return "With" + upperFirst(field);
        }

        String annotation() {
            return "@EntityGraph(attributePaths = { \"" + field + "\" }, type = EntityGraph.EntityGraphType.FETCH)";
        }

        String metadata() {
            String pascal = upperFirst(field);
            String singular = relation.equals("OneToOne") ? field : field.substring(0, field.length() - 1);
            String plural = relation.equals("OneToOne") ? plural(field) : field;
            String singularPascal = singular.isEmpty() ? "" : upperFirst(singular);
            String label = pascal.replaceAll("(?<!^)(?=[A-Z])", " ");
            String screaming = label.replace(' ', '_').toUpperCase(Locale.ROOT);
            return "{'entity_graph_schemas': [{'class_name': '%s', 'camel_name': '%s', 'pascal_name': '%s', 'label': '%s', "
                    .formatted(type, field, pascal, label)
                    + "'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@%s'], "
                    .formatted(relation)
                    + "'plural_camel_name': '%s', 'plural_pascal_name': '%s', 'singular_camel_name': '%s', "
                    .formatted(plural, upperFirst(plural), singular)
                    + "'singular_pascal_name': '%s'}], 'screaming_dependencies': ['%s'], "
                    .formatted(singularPascal, screaming)
                    + "'dependencies_screaming_combinations': ['%s'], 'entity_graph_annotations': ['%s'], "
                    .formatted(screaming, annotation())
                    + "'with_dependencies': ['%s'], 'instructions': ['%s']}".formatted(withName(), field);
        }
    }
}
