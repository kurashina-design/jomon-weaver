package jp.kurashina.jomon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import jp.kurashina.jomon.RepositoryGraphs.Graph;

final class RepositoryQueries {
    private static final Pattern METADATA = Pattern.compile(
            "/\\*\\s*\\[REPOSITORY]\\s*(.*?)\\s*\\[/REPOSITORY]\\s*\\*/", Pattern.DOTALL);
    static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
    private static final String FIND_ONE = "SERVICE_FIND_ONE_BY";
    private static final Set<String> METADATA_KEYS = Set.of("SERVICE_FIND_BY", FIND_ONE, "ENTITY_GRAPH_FIELDS",
            "SERVICE_PAGINATION", "SEARCHABLE_FIELDS", "PLURALITY", "FIND_ALL", "SERVICE_FIND_ALL", "FIND_ALL_IN",
            "SERVICE_FIND_ALL_IN", "FIND_BY", "PAGINATION", "SERVICE_PAGINATION_COMBINATIONS");
    private static final List<PredicateGroup> PREDICATES = List.of(
            new PredicateGroup("by_fields", "", true),
            new PredicateGroup("by_not_fields", "Not", true),
            new PredicateGroup("is_nulls", "IsNull", false),
            new PredicateGroup("is_not_nulls", "IsNotNull", false));

    private record PredicateGroup(String key, String suffix, boolean argument) {
    }

    @FunctionalInterface
    private interface GraphSelection {
        List<Graph> resolve(JsonNode setting);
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
        private record MethodKey(String signature, String annotation, String query) {
        }

        private final Map<MethodKey, String> entries = new LinkedHashMap<>();

        void add(String signature, String comment, Graph graph, String query) {
            String annotation = graph == null ? "" : graph.annotation();
            entries.putIfAbsent(new MethodKey(signature, annotation, query), method(comment, graph, query, signature));
        }

        List<String> rendered() {
            return entries.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(MethodKey::signature)))
                    .map(Map.Entry::getValue).toList();
        }

        List<String> inOrder() {
            return List.copyOf(entries.values());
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
        List<Graph> graphs = RepositoryGraphs.parse(metadata.path("ENTITY_GRAPH_FIELDS"), metadata.path("PLURALITY"),
                fieldTypes, relations, path);
        GraphSelection selectGraphs = setting -> {
            if (setting.isMissingNode() || (setting.isBoolean() && setting.booleanValue())) {
                return graphs;
            }
            if (setting.isArray()) {
                return RepositoryGraphs.parse(setting, metadata.path("PLURALITY"), fieldTypes, relations, path);
            }
            if (setting.isBoolean()) {
                return List.of();
            }
            throw new IllegalArgumentException("entity_graphs must be a boolean or path array: " + path);
        };
        var methods = new TreeMap<String, String>();
        addFindBy(methods, metadata, entity, fieldTypes, selectGraphs, path, false);
        addFindBy(methods, metadata, entity, fieldTypes, selectGraphs, path, true);
        addFindOne(methods, metadata.path(FIND_ONE), entity, fieldTypes, path);
        var result = new ArrayList<>(methods.values());
        var lists = new OrderedMethods();
        addFindAll(lists, metadata, entity, fieldTypes, selectGraphs, path, false);
        addFindAll(lists, metadata, entity, fieldTypes, selectGraphs, path, true);
        result.addAll(lists.rendered());

        var membership = new OrderedMethods();
        addFindAllIn(membership, metadata, entity, fieldTypes, selectGraphs, graphs, path, false);
        addFindAllIn(membership, metadata, entity, fieldTypes, selectGraphs, graphs, path, true);
        List<String> pages = List.of();
        if (metadata.has("SERVICE_PAGINATION") || metadata.has("SERVICE_PAGINATION_COMBINATIONS")) {
            pages = pagination(entity, id, fieldTypes, graphs, paginationRequests(metadata, fieldTypes, path),
                    membership);
        }
        result.addAll(membership.rendered());
        result.addAll(directPagination(metadata, entity, id, fieldTypes, path));
        pages.stream().filter(page -> !result.contains(page)).forEach(result::add);
        return result;
    }

    private static void addFindBy(Map<String, String> methods, JsonNode metadata, String entity,
                                  Map<String, String> fieldTypes, GraphSelection selectGraphs, Path path,
                                  boolean service) {
        String key = service ? "SERVICE_FIND_BY" : "FIND_BY";
        for (JsonNode instruction : instructions(metadata, key, path)) {
            var options = readOptions(instruction, path);
            validateOptions(options, Set.of("by_fields", "is_nulls", "entity_graphs"), List.of(), path);
            List<String> fields = optionalFields(instruction, "by_fields", fieldTypes, path).stream().sorted().toList();
            if (fields.isEmpty()) {
                throw new IllegalArgumentException("Expected " + key + " with nonempty by_fields: " + path);
            }
            options.remove("is_nulls");
            options.put("by_fields", pythonList(fields));
            String suffix = fields.stream().map(RepositoryQueries::upperFirst).collect(Collectors.joining("And"));
            String arguments = fields.stream().map(name -> fieldTypes.get(name) + " " + name)
                    .collect(Collectors.joining(", "));
            String where = fields.stream().map(name -> "a." + name + " = :" + name)
                    .collect(Collectors.joining(" AND "));
            String query = "SELECT a FROM " + entity + " a WHERE " + where;
            var setting = instruction.path("entity_graphs");
            if (!graphOnly(setting) && !fields.equals(List.of("id"))) {
                var plain = new LinkedHashMap<>(options);
                if (service) {
                    plain.putIfAbsent("entity_graphs", "False");
                }
                plain.put("entity_graph_collection", "None");
                String signature = entity + " findBy" + suffix + "(" + arguments + ");";
                methods.putIfAbsent(signature, method(commentText(plain), null, query, signature));
            }
            for (Graph graph : selectGraphs.resolve(setting)) {
                var comment = new LinkedHashMap<>(options);
                comment.put("entity_graphs", "True");
                comment.put("entity_graph_collection", graph.metadata());
                String signature = entity + " find" + graph.withName() + "By" + suffix + "(" + arguments + ");";
                methods.putIfAbsent(signature, method(commentText(comment), graph, query, signature));
            }
        }
    }

    private static void addFindAll(OrderedMethods methods, JsonNode metadata, String entity,
                                   Map<String, String> types, GraphSelection selectGraphs, Path path, boolean service) {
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
            var setting = instruction.path("entity_graphs");
            boolean wantsGraphs = graphOnly(setting);
            var graphs = selectGraphs.resolve(setting);
            String query = "SELECT a FROM " + entity + " a" + whereClause(predicates);
            if (!wantsGraphs && (!name.isEmpty() || !search.isEmpty())) {
                var comment = new LinkedHashMap<String, String>();
                if (!selectGraphs.resolve(MissingNode.getInstance()).isEmpty() || (service && usesServiceFilters)) {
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
                    comment.putIfAbsent("entity_graphs", "True");
                    finishListMethod(methods, entity, name.toString(), arguments, comment, graph, search.size(), query);
                }
            }
        }
    }

    private static void addFindAllIn(OrderedMethods methods, JsonNode metadata, String entity,
                                     Map<String, String> types, GraphSelection selectGraphs, List<Graph> defaultGraphs,
                                     Path path, boolean service) {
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
            var setting = instruction.path("entity_graphs");
            boolean wantsGraphs = graphOnly(setting);
            var graphs = selectGraphs.resolve(setting);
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
            if (service) {
                variants.addAll(defaultGraphs);
            } else if (wantsGraphs) {
                variants.addAll(graphs);
            }
            for (var graph : variants) {
                var comment = new LinkedHashMap<String, String>();
                String withGraph = !service && graph != null
                        ? options.getOrDefault("entity_graphs", "True") : pythonBoolean(graph != null);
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
        String signature = "List<" + entity + "> findAll" + (graph == null ? "" : graph.withName())
                + name + "(" + String.join(", ", arguments) + ");";
        methods.add(signature, commentText(comment), graph, query);
    }

    private static String commentText(Map<String, String> options) {
        return options.entrySet().stream().map(entry -> "'" + entry.getKey() + "': " + entry.getValue())
                .collect(Collectors.joining(", "));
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
                    boolean valid = entry.getKey().equals("entity_graphs") ? RepositoryGraphs.validPath(item.asText())
                            : IDENTIFIER.matcher(item.asText()).matches();
                    if (!item.isTextual() || !valid) {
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

    private static boolean graphOnly(JsonNode value) {
        return value.booleanValue() || (value.isArray() && !value.isEmpty());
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
        var requests = new ArrayList<PaginationRequest>();
        for (JsonNode instruction : instructions(metadata, "SERVICE_PAGINATION", path)) {
            if (!instruction.isObject()) {
                throw new IllegalArgumentException("Expected a pagination instruction object: " + path);
            }
            instruction.fieldNames().forEachRemaining(key -> {
                if (!Set.of("by_fields", "is_nulls", "is_not_nulls", "searchable_fields").contains(key)) {
                    throw new UnsupportedOperationException("Unsupported pagination option " + key + ": " + path);
                }
            });
            var filter = pageFilter(instruction, types, path);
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
        for (JsonNode configuration : instructions(metadata, "SERVICE_PAGINATION_COMBINATIONS", path)) {
            var options = configuration.fieldNames();
            if (!configuration.isObject()) {
                throw new IllegalArgumentException("Expected a pagination combination object: " + path);
            }
            options.forEachRemaining(option -> {
                if (!Set.of("by_fields", "searchable_fields", "include_empty").contains(option)) {
                    throw new UnsupportedOperationException("Unsupported pagination combination option " + option + ": " + path);
                }
            });
            var fields = optionalFields(configuration, "by_fields", types, path);
            if (fields.isEmpty() || fields.size() > 8) {
                throw new IllegalArgumentException("Pagination combinations require 1 to 8 by_fields: " + path);
            }
            var settings = new LinkedHashSet<Boolean>();
            if (configuration.has("searchable_fields")) {
                var values = configuration.get("searchable_fields");
                if (!values.isArray() || values.isEmpty()) {
                    throw new IllegalArgumentException("Pagination combinations require a nonempty search boolean array: " + path);
                }
                for (JsonNode value : values) {
                    if (!value.isBoolean()) {
                        throw new IllegalArgumentException("Pagination combinations expect boolean search settings: " + path);
                    }
                    settings.add(value.booleanValue());
                }
            } else {
                settings.add(false);
                settings.add(true);
            }
            boolean includeEmpty = !configuration.has("include_empty")
                    || trueOption(configuration, "include_empty", path);
            for (int size = includeEmpty ? 0 : 1; size <= fields.size(); size++) {
                for (var combination : FieldCombinations.ofSize(fields, size)) {
                    var sorted = combination.stream().sorted().toList();
                    var filter = new PageFilter(sorted, List.of(), List.of());
                    for (boolean searches : settings) {
                        var search = searches ? globalSearchFields(metadata.path("SEARCHABLE_FIELDS"), types, path)
                                : List.<String>of();
                        var derived = search.stream().filter(name -> !sorted.contains(name)).toList();
                        requests.add(new PaginationRequest(filter, search, derived,
                                searches ? pythonList(derived) : "False"));
                    }
                }
            }
        }
        return requests;
    }

    private static PageFilter pageFilter(JsonNode instruction, Map<String, String> types, Path path) {
        return new PageFilter(optionalFields(instruction, "by_fields", types, path).stream().sorted().toList(),
                optionalFields(instruction, "is_nulls", types, path),
                optionalFields(instruction, "is_not_nulls", types, path));
    }

    private static List<String> directPagination(JsonNode metadata, String entity, String id, Map<String, String> types,
                                                Path path) {
        var pages = new OrderedMethods();
        for (JsonNode instruction : instructions(metadata, "PAGINATION", path)) {
            var options = readOptions(instruction, path);
            validateOptions(options, Set.of("by_fields", "is_nulls", "is_not_nulls", "searchable_fields",
                    "identifier", "with_identifier", "entity_graphs"), List.of(), path);
            if (trueOption(instruction, "entity_graphs", path)) {
                continue;
            }
            var filter = pageFilter(instruction, types, path);
            var search = searchFields(instruction, metadata, types, path).stream()
                    .filter(name -> !filter.excludes(name)).toList();
            boolean identifier = trueOption(instruction, "identifier", path)
                    || trueOption(instruction, "with_identifier", path);
            page(pages, entity, id, types, search, identifier, filter);
        }
        return pages.inOrder();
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

    private static String method(String comment, Graph graph, String query, String signature) {
        return "    /* {" + comment + "} */\n" + (graph == null ? "" : "    " + graph.annotation() + "\n")
                + (query == null ? "" : "    @Query(\"" + query + "\")\n")
                + "    " + signature + "\n";
    }

    static String pythonList(List<String> fields) {
        return fields.stream().map(name -> "'" + name + "'").collect(Collectors.joining(", ", "[", "]"));
    }

    private static String pythonBoolean(boolean value) {
        return value ? "True" : "False";
    }

    static String upperFirst(String name) {
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    static String plural(String name) {
        if (name.length() > 1 && name.endsWith("y")
                && "aeiou".indexOf(Character.toLowerCase(name.charAt(name.length() - 2))) < 0) {
            return name.substring(0, name.length() - 1) + "ies";
        }
        return name.endsWith("s") ? name + "es" : name + "s";
    }

}
