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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
    private static final Set<String> METADATA_KEYS = Set.of("SERVICE_FIND_BY", FIND_ONE, "ENTITY_GRAPH_FIELDS",
            "SERVICE_PAGINATION", "SEARCHABLE_FIELDS", "PLURALITY", "FIND_ALL", "SERVICE_FIND_ALL", "FIND_ALL_IN",
            "SERVICE_FIND_ALL_IN");
    private static final List<PredicateGroup> PREDICATES = List.of(
            new PredicateGroup("by_fields", "", true),
            new PredicateGroup("by_not_fields", "Not", true),
            new PredicateGroup("is_nulls", "IsNull", false),
            new PredicateGroup("is_not_nulls", "IsNotNull", false));

    private record PredicateGroup(String key, String suffix, boolean argument) {
    }

    private record ListFilter(String key, String joiner, String comparison, String suffix, boolean argument) {
    }

    private static final List<ListFilter> LIST_FILTERS = List.of(
            new ListFilter("by_fields", " AND ", " = :", "", true),
            new ListFilter("by_or_fields", " OR ", " = :", "", true),
            new ListFilter("by_not_fields", " AND ", " != :", "Not", true),
            new ListFilter("is_nulls", " AND ", " IS NULL", "IsNull", false),
            new ListFilter("is_not_nulls", " AND ", " IS NOT NULL", "IsNotNull", false));

    private record PageFilter(List<String> equal, List<String> nulls, List<String> notNulls) {
        private static final PageFilter NONE = new PageFilter(List.of(), List.of(), List.of());

        boolean excludes(String field) {
            return equal.contains(field) || nulls.contains(field) || notNulls.contains(field);
        }
    }

    private record PaginationRequest(PageFilter filter, List<String> search, List<String> derivedSearch,
                                     String reloadSearchComment) {
        List<String> reloadSearch(String id) {
            return derivedSearch.stream().filter(name -> !name.equals(id)).toList();
        }
    }

    private static final class OrderedMethods {
        private final Map<String, Map<String, String>> entries = new TreeMap<>();

        void add(String signature, String comment, Graph graph, String query) {
            String annotation = graph == null ? "" : graph.annotation();
            entries.computeIfAbsent(signature, ignored -> new LinkedHashMap<>())
                    .putIfAbsent(annotation + "\n" + query, method(comment, graph, query, signature));
        }

        List<String> rendered() {
            return entries.values().stream().flatMap(group -> group.values().stream()).toList();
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
            if (!METADATA_KEYS.contains(key)) {
                throw new UnsupportedOperationException("Unsupported repository metadata " + key + ": " + path);
            }
        });
        List<Graph> graphs = parseGraphs(metadata, fieldTypes, relations, path);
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
            for (Graph graph : graphs) {
                String signature = entity + " find" + graph.withName() + "By" + suffix + "(" + arguments + ");";
                methods.putIfAbsent(signature, method(comment + graphMetadata(graph), graph, query, signature));
            }
        }
        addFindOne(methods, metadata.path(FIND_ONE), entity, fieldTypes, path);
        var result = new ArrayList<>(methods.values());
        var lists = new OrderedMethods();
        addFindAll(lists, metadata, entity, fieldTypes, graphs, path, false);
        addFindAll(lists, metadata, entity, fieldTypes, graphs, path, true);
        result.addAll(lists.rendered());

        var membership = new OrderedMethods();
        addFindAllIn(membership, metadata, entity, fieldTypes, graphs, path, false);
        addFindAllIn(membership, metadata, entity, fieldTypes, graphs, path, true);
        List<String> pages = List.of();
        if (metadata.has("SERVICE_PAGINATION")) {
            pages = pagination(entity, id, fieldTypes, graphs, paginationRequests(metadata, fieldTypes, path), membership);
        }
        result.addAll(membership.rendered());
        result.addAll(pages);
        return result;
    }

    private static void addFindAll(OrderedMethods methods, JsonNode metadata, String entity,
                                   Map<String, String> types, List<Graph> graphs, Path path, boolean service) {
        String key = service ? "SERVICE_FIND_ALL" : "FIND_ALL";
        for (JsonNode instruction : instructions(metadata, key, path)) {
            var options = readOptions(instruction, path);
            var predicates = new ArrayList<String>();
            var name = new StringBuilder();
            var arguments = new ArrayList<String>();
            var excluded = new HashSet<String>();
            boolean usesServiceFilters = false;
            for (var filter : LIST_FILTERS) {
                var fields = optionalFields(instruction, filter.key(), types, path);
                if (fields.isEmpty()) {
                    continue;
                }
                if (filter.argument()) {
                    fields = fields.stream().sorted().toList();
                    String methodJoiner = filter.key().equals("by_or_fields") ? "Or" : "And";
                    name.append("By").append(fields.stream().map(field -> upperFirst(field) + filter.suffix())
                            .collect(Collectors.joining(methodJoiner)));
                    fields.forEach(field -> arguments.add(types.get(field) + " " + field));
                } else {
                    fields.forEach(field -> name.append(upperFirst(field)).append(filter.suffix()));
                }
                predicates.add(fields.stream().map(field -> "a." + field + filter.comparison()
                        + (filter.argument() ? field : "")).collect(Collectors.joining(filter.joiner())));
                if (!filter.key().equals("by_not_fields")) {
                    excluded.addAll(fields);
                }
                usesServiceFilters |= !filter.key().equals("by_not_fields") && !filter.key().equals("by_or_fields");
            }
            validateOptions(options, Set.of("searchable_fields", "sort", "entity_graphs"),
                    LIST_FILTERS.stream().map(ListFilter::key).toList(), path);
            var search = searchFields(instruction, metadata, types, path).stream()
                    .filter(field -> !excluded.contains(field)).toList();
            if (!search.isEmpty()) {
                predicates.add(searchPredicate(search));
                search.forEach(field -> arguments.add("String " + field));
            }
            if (trueOption(instruction, "sort", path)) {
                arguments.add("Sort sort");
            }
            boolean wantsGraphs = trueOption(instruction, "entity_graphs", path);
            String query = "SELECT a FROM " + entity + " a" + whereClause(predicates);
            if (!wantsGraphs && (!name.isEmpty() || !search.isEmpty())) {
                var comment = new LinkedHashMap<String, String>();
                if (!graphs.isEmpty() || (service && usesServiceFilters)) {
                    comment.put("entity_graphs", "False");
                }
                options.forEach((option, value) -> {
                    if (!option.equals("entity_graphs")) {
                        comment.put(option, value);
                    }
                });
                finishListMethod(methods, entity, name.toString(), arguments, comment, null, search.size(), query);
            }
            if (wantsGraphs || (service && !instruction.has("entity_graphs"))) {
                for (var graph : graphs) {
                    var comment = new LinkedHashMap<>(options);
                    comment.remove("searchable_fields", "False");
                    comment.put("entity_graphs", "True");
                    finishListMethod(methods, entity, name.toString(), arguments, comment, graph, search.size(), query);
                }
            }
        }
    }

    private static void addFindAllIn(OrderedMethods methods, JsonNode metadata, String entity,
                                     Map<String, String> types, List<Graph> graphs, Path path, boolean service) {
        String key = service ? "SERVICE_FIND_ALL_IN" : "FIND_ALL_IN";
        for (JsonNode instruction : instructions(metadata, key, path)) {
            var options = readOptions(instruction, path);
            validateOptions(options, Set.of("in_field", "not_in_field", "searchable_fields", "sort", "entity_graphs"),
                    List.of(), path);
            boolean notIn = instruction.has("not_in_field");
            String fieldKey = notIn ? "not_in_field" : "in_field";
            String field = instruction.path(fieldKey).asText();
            if ((notIn && instruction.has("in_field")) || !types.containsKey(field)) {
                throw new IllegalArgumentException("Expected one valid in_field or not_in_field: " + path);
            }
            String argument = plural(field);
            var search = searchFields(instruction, metadata, types, path).stream()
                    .filter(name -> !name.equals(field)).toList();
            boolean sorted = trueOption(instruction, "sort", path);
            boolean wantsGraphs = trueOption(instruction, "entity_graphs", path);
            var arguments = new ArrayList<String>();
            arguments.add("Collection<" + types.get(field) + "> " + argument);
            search.forEach(name -> arguments.add("String " + name));
            if (sorted) {
                arguments.add("Sort sort");
            }
            var predicates = new ArrayList<String>();
            predicates.add("a." + field + (notIn ? " NOT IN :" : " IN :") + argument);
            if (!search.isEmpty()) {
                predicates.add(searchPredicate(search));
            }
            String query = "SELECT a FROM " + entity + " a" + whereClause(predicates);
            String name = "By" + upperFirst(field) + (notIn ? "NotIn" : "In");
            var variants = new ArrayList<Graph>();
            if (!wantsGraphs) {
                variants.add(null);
            }
            if (wantsGraphs || service) {
                variants.addAll(graphs);
            }
            for (var graph : variants) {
                var comment = new LinkedHashMap<String, String>();
                String withGraph = pythonBoolean(graph != null);
                if (service && !instruction.has("searchable_fields")) {
                    comment.put("entity_graphs", withGraph);
                    comment.put("in_field", "'" + field + "'");
                    if (sorted) {
                        comment.put("sort", "True");
                    }
                } else if (!service && !instruction.has("searchable_fields") && !instruction.has("entity_graphs")) {
                    comment.putAll(options);
                } else {
                    comment.put(fieldKey, "'" + field + "'");
                    comment.put("entity_graphs", withGraph);
                    comment.put("searchable_fields", options.getOrDefault("searchable_fields", "False"));
                    comment.put("sort", options.getOrDefault("sort", "False"));
                }
                finishListMethod(methods, entity, name, arguments, comment, graph, search.size(), query);
            }
        }
    }

    private static void finishListMethod(OrderedMethods methods, String entity, String name, List<String> arguments,
                                         Map<String, String> comment, Graph graph, int searchCount, String query) {
        comment.put("entity_graph_collection", graph == null ? "None" : graph.metadata());
        comment.put("searchable_field_length", Integer.toString(searchCount));
        String content = comment.entrySet().stream().map(entry -> "'" + entry.getKey() + "': " + entry.getValue())
                .collect(Collectors.joining(", "));
        String signature = "List<" + entity + "> findAll" + (graph == null ? "" : graph.withName())
                + name + "(" + String.join(", ", arguments) + ");";
        methods.add(signature, content, graph, query);
    }

    private static JsonNode instructions(JsonNode metadata, String key, Path path) {
        var value = metadata.path(key);
        if (!value.isMissingNode() && !value.isArray()) {
            throw new IllegalArgumentException(key + " must be an array: " + path);
        }
        return value;
    }

    private static Map<String, String> readOptions(JsonNode instruction, Path path) {
        if (!instruction.isObject()) {
            throw new IllegalArgumentException("Expected a query instruction object: " + path);
        }
        var options = new LinkedHashMap<String, String>();
        instruction.fields().forEachRemaining(entry -> {
            var value = entry.getValue();
            String formatted;
            if (value.isBoolean()) {
                formatted = pythonBoolean(value.booleanValue());
            } else if (value.isTextual() && IDENTIFIER.matcher(value.asText()).matches()) {
                formatted = "'" + value.asText() + "'";
            } else if (value.isArray()) {
                var fields = new ArrayList<String>();
                for (var item : value) {
                    if (!item.isTextual() || !IDENTIFIER.matcher(item.asText()).matches()) {
                        throw new IllegalArgumentException("Expected field names for " + entry.getKey() + ": " + path);
                    }
                    fields.add(item.asText());
                }
                formatted = pythonList(fields);
            } else {
                throw new IllegalArgumentException("Invalid query option " + entry.getKey() + ": " + path);
            }
            options.put(entry.getKey(), formatted);
        });
        return options;
    }

    private static void validateOptions(Map<String, String> options, Set<String> allowed,
                                        List<String> additional, Path path) {
        for (String key : options.keySet()) {
            if (!allowed.contains(key) && !additional.contains(key)) {
                throw new UnsupportedOperationException("Unsupported query option " + key + ": " + path);
            }
        }
    }

    private static boolean trueOption(JsonNode instruction, String key, Path path) {
        var value = instruction.path(key);
        if (!value.isBoolean() && !value.isMissingNode()) {
            throw new IllegalArgumentException(key + " must be a boolean: " + path);
        }
        return value.booleanValue();
    }

    private static List<String> searchFields(JsonNode instruction, JsonNode metadata, Map<String, String> types,
                                             Path path) {
        var value = instruction.path("searchable_fields");
        if (value.isBoolean() && value.booleanValue()) {
            return globalSearchFields(metadata.path("SEARCHABLE_FIELDS"), types, path);
        }
        return globalSearchFields(value, types, path);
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

    private static List<PaginationRequest> paginationRequests(JsonNode metadata, Map<String, String> types, Path path) {
        var instructions = metadata.get("SERVICE_PAGINATION");
        if (!instructions.isArray()) {
            throw new IllegalArgumentException("SERVICE_PAGINATION must be an array: " + path);
        }
        var requests = new ArrayList<PaginationRequest>();
        for (JsonNode instruction : instructions) {
            if (!instruction.isObject()) {
                throw new IllegalArgumentException("Expected a pagination instruction object: " + path);
            }
            instruction.fieldNames().forEachRemaining(key -> {
                if (!Set.of("by_fields", "is_nulls", "is_not_nulls", "searchable_fields").contains(key)) {
                    throw new UnsupportedOperationException("Unsupported pagination option " + key + ": " + path);
                }
            });
            var filter = new PageFilter(
                    optionalFields(instruction, "by_fields", types, path).stream().sorted().toList(),
                    optionalFields(instruction, "is_nulls", types, path),
                    optionalFields(instruction, "is_not_nulls", types, path));
            JsonNode setting = instruction.path("searchable_fields");
            List<String> search = List.of();
            List<String> derived = List.of();
            String debugSearch = "None";
            if (setting.isBoolean()) {
                if (setting.booleanValue()) {
                    search = globalSearchFields(metadata.path("SEARCHABLE_FIELDS"), types, path);
                    derived = search.stream().filter(name -> !filter.equal().contains(name)).toList();
                    debugSearch = pythonList(derived);
                } else {
                    debugSearch = "False";
                }
            } else if (setting.isArray()) {
                var names = readFields(setting, types, path);
                search = names.stream().filter(name -> types.get(name).equals("String")).toList();
                derived = search;
                debugSearch = pythonList(names);
            } else if (!setting.isMissingNode() && !setting.isNull()) {
                throw new IllegalArgumentException("searchable_fields must be a boolean or field array: " + path);
            }
            requests.add(new PaginationRequest(filter, search, derived, debugSearch));
        }
        return requests;
    }

    private static Set<Integer> collidingArities(List<List<String>> fieldLists) {
        var namesAtArity = new HashMap<Integer, List<String>>();
        var collisions = new HashSet<Integer>();
        for (var fields : fieldLists) {
            List<String> first = namesAtArity.putIfAbsent(fields.size(), fields);
            if (first != null && !first.equals(fields)) {
                collisions.add(fields.size());
            }
        }
        return collisions;
    }

    private static List<String> pagination(String entity, String id, Map<String, String> types,
                                           List<Graph> graphs, List<PaginationRequest> requests, OrderedMethods reloads) {
        var pages = new OrderedMethods();
        var pageCollisions = collidingArities(requests.stream().map(PaginationRequest::derivedSearch).toList());
        var reloadCollisions = collidingArities(requests.stream().map(request -> request.reloadSearch(id)).toList());
        var variants = new ArrayList<Graph>();
        variants.add(null);
        variants.addAll(graphs);
        for (var request : requests) {
            var filter = request.filter();
            var filteredSearch = request.search().stream().filter(name -> !filter.excludes(name)).toList();
            page(pages, entity, id, types, filteredSearch, true, filter);
            page(pages, entity, id, types, filteredSearch, false, filter);
            if (graphs.isEmpty()) {
                continue;
            }
            if (filter.equal().isEmpty() || !pageCollisions.contains(request.derivedSearch().size())) {
                page(pages, entity, id, types, request.derivedSearch(), true, PageFilter.NONE);
            }
            page(pages, entity, id, types, List.of(), true, PageFilter.NONE);
            var search = request.reloadSearch(id);
            boolean collision = !filter.equal().isEmpty() && reloadCollisions.contains(search.size());
            for (Graph variant : variants) {
                reload(reloads, entity, id, types.get(id), collision ? List.of() : search,
                        collision ? "False" : request.reloadSearchComment(), variant);
            }
        }
        if (!graphs.isEmpty() && !requests.isEmpty()) {
            for (Graph variant : variants) {
                reload(reloads, entity, id, types.get(id), List.of(), "False", variant);
            }
        }
        return pages.rendered();
    }

    private static void reload(OrderedMethods methods, String entity, String id, String idType, List<String> search,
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
        methods.add(signature, comment, graph, "SELECT a FROM " + entity + " a WHERE " + predicate);
    }

    private static void page(OrderedMethods pages, String entity, String id, Map<String, String> types,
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
        String query = "SELECT a" + (identifier ? "." + id : "") + " FROM " + entity + " a" + whereClause(predicates);
        String signature = "Page<" + (identifier ? types.get(id) : entity) + "> fetchPage"
                + (identifier ? "Of" + upperFirst(plural(id)) : "")
                + (parts.isEmpty() ? "" : "By" + parts)
                + "(Pageable pageable" + arguments + searchArguments(search) + ");";
        String comment = "'identifier': " + pythonBoolean(identifier) + ", 'searchable_fields': "
                + searchMetadata(search) + fieldComment("by_fields", filter.equal())
                + fieldComment("is_nulls", filter.nulls()) + fieldComment("is_not_nulls", filter.notNulls())
                + ", 'entity_graph_collection': None, 'searchable_field_length': "
                + search.size();
        pages.add(signature, comment, null, query);
    }

    private static String fieldComment(String key, List<String> fields) {
        return fields.isEmpty() ? "" : ", '" + key + "': " + pythonList(fields);
    }

    private static String whereClause(List<String> predicates) {
        return switch (predicates.size()) {
            case 0 -> "";
            case 1 -> " WHERE " + predicates.getFirst();
            default -> " WHERE (" + String.join(") AND (", predicates) + ")";
        };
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

    private record Graph(String withName, String annotation, String metadata) {
    }

    private record GraphField(String field, String type, String relation, String explicitSingular, List<String> nested) {
        String label() {
            return upperFirst(field).replaceAll("(?<!^)(?=[A-Z])", " ");
        }

        String screaming() {
            return label().replace(' ', '_').toUpperCase(Locale.ROOT);
        }

        String schema() {
            String pascal = upperFirst(field);
            int genericStart = type.indexOf('<');
            boolean collection = genericStart >= 0 && type.endsWith(">");
            String collectionType = collection ? type.substring(0, genericStart) : "";
            String elementType = collection ? type.substring(genericStart + 1, type.length() - 1) : "";
            boolean oneToOne = !collection && relation.equals("OneToOne");
            String singular = collection && explicitSingular != null ? explicitSingular
                    : oneToOne ? field : field.substring(0, field.length() - 1);
            String plural = oneToOne ? plural(field) : field;
            String singularPascal = singular.isEmpty() ? "" : upperFirst(singular);
            return "{'class_name': '%s', 'camel_name': '%s', 'pascal_name': '%s', 'label': '%s', "
                    .formatted(type, field, pascal, label())
                    + "'collection_class_name': '%s', 'collection_singular_class_name': '%s', 'annotations': ['@%s'], "
                    .formatted(collectionType, elementType, relation)
                    + "'plural_camel_name': '%s', 'plural_pascal_name': '%s', 'singular_camel_name': '%s', "
                    .formatted(plural, upperFirst(plural), singular)
                    + "'singular_pascal_name': '%s'".formatted(singularPascal)
                    + (nested.isEmpty() ? "" : ", 'nested': " + pythonList(nested)) + "}";
        }
    }

    private static List<Graph> parseGraphs(JsonNode metadata, Map<String, String> types,
                                           Map<String, String> relations, Path path) {
        var pathsNode = metadata.path("ENTITY_GRAPH_FIELDS");
        if (pathsNode.isMissingNode()) {
            return List.of();
        }
        if (!pathsNode.isArray()) {
            throw new IllegalArgumentException("ENTITY_GRAPH_FIELDS must be an array: " + path);
        }
        var instructions = new LinkedHashSet<String>();
        var nestedByRoot = new LinkedHashMap<String, List<String>>();
        for (JsonNode item : pathsNode) {
            String value = item.asText();
            String[] parts = value.split("\\.", -1);
            if (!item.isTextual() || java.util.Arrays.stream(parts).anyMatch(part -> !IDENTIFIER.matcher(part).matches())
                    || !relations.containsKey(parts[0]) || !instructions.add(value)) {
                throw new IllegalArgumentException("Invalid EntityGraph path " + item + ": " + path);
            }
            var nested = nestedByRoot.computeIfAbsent(parts[0], ignored -> new ArrayList<>());
            if (parts.length > 1) {
                nested.add(value);
            }
        }
        var plurality = metadata.path("PLURALITY");
        if (!plurality.isMissingNode() && !plurality.isArray()) {
            throw new IllegalArgumentException("PLURALITY must be an array: " + path);
        }
        var singulars = new HashMap<String, String>();
        for (JsonNode entry : plurality) {
            String field = entry.path("field").asText();
            String singular = entry.path("singular_field").asText();
            String plural = entry.path("plural_field").asText();
            if (List.of(field, singular, plural).stream().anyMatch(name -> !IDENTIFIER.matcher(name).matches())) {
                throw new IllegalArgumentException("Expected field, singular_field and plural_field in PLURALITY: " + path);
            }
            singulars.putIfAbsent(field, singular);
            singulars.putIfAbsent(plural, singular);
        }
        var fields = new LinkedHashMap<String, GraphField>();
        nestedByRoot.forEach((name, nested) -> fields.put(name,
                new GraphField(name, types.get(name), relations.get(name), singulars.get(name), nested)));
        return graphVariants(fields, List.copyOf(instructions));
    }

    private static List<Graph> graphVariants(Map<String, GraphField> fields, List<String> instructions) {
        var names = fields.keySet().stream().sorted().toList();
        var combinations = new ArrayList<List<String>>();
        for (int size = names.size(); size > 0; size--) {
            combinations(names, size, 0, new ArrayList<>(), combinations);
        }
        var annotations = combinations.stream().map(namesInGraph ->
                "@EntityGraph(attributePaths = { \"" + namesInGraph.stream().flatMap(name -> {
                    var nested = fields.get(name).nested();
                    return nested.isEmpty() ? java.util.stream.Stream.of(name) : nested.stream();
                }).collect(Collectors.joining("\", \""))
                        + "\" }, type = EntityGraph.EntityGraphType.FETCH)").toList();
        var suffixes = combinations.stream().map(namesInGraph -> "With" + namesInGraph.stream()
                .map(RepositoryQueries::upperFirst).collect(Collectors.joining())).toList();
        var screaming = fields.values().stream().map(GraphField::screaming).toList();
        var screamingCombinations = new ArrayList<List<String>>();
        var sortedScreaming = screaming.stream().sorted().toList();
        for (int size = 1; size <= screaming.size(); size++) {
            combinations(sortedScreaming, size, 0, new ArrayList<>(), screamingCombinations);
        }
        var dependencies = screamingCombinations.stream().map(values -> String.join(",", values))
                .sorted(Comparator.comparing((String value) -> !value.contains(",")).thenComparing(value -> value))
                .toList();
        String metadata = "{'entity_graph_schemas': [" + fields.values().stream().map(GraphField::schema)
                .collect(Collectors.joining(", ")) + "], 'screaming_dependencies': " + pythonList(screaming)
                + ", 'dependencies_screaming_combinations': " + pythonList(dependencies)
                + ", 'entity_graph_annotations': " + pythonList(annotations)
                + ", 'with_dependencies': " + pythonList(suffixes)
                + ", 'instructions': " + pythonList(instructions) + "}";
        var variants = new ArrayList<Graph>();
        for (int index = 0; index < annotations.size(); index++) {
            variants.add(new Graph(suffixes.get(index), annotations.get(index), metadata));
        }
        return variants;
    }

    private static void combinations(List<String> values, int remaining, int start,
                                     List<String> selected, List<List<String>> output) {
        if (remaining == 0) {
            output.add(List.copyOf(selected));
            return;
        }
        for (int index = start; index <= values.size() - remaining; index++) {
            selected.add(values.get(index));
            combinations(values, remaining - 1, index + 1, selected, output);
            selected.removeLast();
        }
    }
}
