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
    private static final Pattern SERVICE_GRAPH_OPTION =
            Pattern.compile("/SERVICE_(FIND_BY|FIND_ALL|FIND_ALL_IN)/\\d+/entity_graphs");
    private static final Pattern DUPLICATE_KEY = Pattern.compile("Duplicate field '(.*?)' for ");
    private static final String FIND_ONE = "SERVICE_FIND_ONE_BY";
    private static final Set<String> EXTENSIONS = Set.of("EXISTS_BY", "COUNT_BY", "DELETE_BY", "FIND_ONE_BY",
            "FIND_FIRST_BY", "MAX");
    private static final Set<String> METADATA_KEYS = Set.of("SERVICE_FIND_BY", FIND_ONE, "ENTITY_GRAPH_FIELDS",
            "SERVICE_PAGINATION", "SEARCHABLE_FIELDS", "PLURALITY", "FIND_ALL", "SERVICE_FIND_ALL", "FIND_ALL_IN",
            "SERVICE_FIND_ALL_IN", "FIND_BY", "PAGINATION", "SERVICE_PAGINATION_COMBINATIONS",
            "SEARCHABLE_FIELDS_OPTIONS");
    // These keys govern other v2 generators and cannot change Repository output.
    private static final Set<String> NON_REPOSITORY_KEYS = Set.of("BASIC_SAVE", "BASIC_SAVE_ALL", "BASIC_FIND_ALL",
            "FIND_WITH_DEPENDENCIES_BY_ID_RAW", "RESPONSE", "SHARED_SERVICE");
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

    record QueryMethod(ExplainedMethod explanation, String annotation, String query) {
        String source() {
            return (annotation.isEmpty() ? "" : "    " + annotation + "\n")
                    + (query == null ? "" : "    @Query(\"" + query + "\")\n")
                    + "    " + explanation.signature() + "\n";
        }
    }

    static final class OrderedMethods {
        private record MethodKey(String signature, String annotation, String query) {
        }

        private final Map<MethodKey, QueryMethod> entries = new LinkedHashMap<>();

        void add(String key, String signature, String comment, Graph graph, String query) {
            String annotation = graph == null ? "" : graph.annotation();
            entries.putIfAbsent(new MethodKey(signature, annotation, query), method(key, comment, graph, query, signature));
        }

        List<QueryMethod> rendered() {
            return entries.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(MethodKey::signature)))
                    .map(Map.Entry::getValue).toList();
        }

        List<QueryMethod> inOrder() {
            return List.copyOf(entries.values());
        }
    }

    private RepositoryQueries() {
    }

    record Queries(List<QueryMethod> methods, List<String> warnings, JsonNode metadata, Path metadataSource) {
    }

    static Queries parse(Path path, String entity, String id, Map<String, String> fieldTypes,
                         Map<String, String> relations, boolean extendedQueries, SingleResult singleResult)
            throws IOException {
        String source = Files.readString(path);
        var matcher = METADATA.matcher(source);
        boolean comment = matcher.find();
        Path sidecar = path.resolveSibling(path.getFileName().toString().replaceFirst("\\.java$", ".json"));
        boolean external = Files.exists(sidecar);
        var marker = Pattern.compile("/\\*\\s*\\[REPOSITORY]").matcher(source);
        boolean hasMarker = marker.find();
        if (external && hasMarker) {
            int line = lineAt(source, marker.start());
            throw new IllegalArgumentException(path + ":" + line + ": metadata is also defined in "
                    + sidecar + ":1. Keep either the Entity comment or the JSON file.");
        }
        if (!comment && !external) {
            if (hasMarker) {
                throw new IllegalArgumentException("Malformed repository metadata: " + path);
            }
            return new Queries(List.of(), List.of(), JSON.createObjectNode(), null);
        }
        Path metadataPath = external ? sidecar : path;
        String json = external ? Files.readString(sidecar) : matcher.group(1);
        int firstLine = external ? 1 : lineAt(source, matcher.start(1));
        JsonNode metadata;
        var warnings = new ArrayList<String>();
        try {
            metadata = JSON.readTree(json);
        } catch (JsonProcessingException error) {
            int line = firstLine;
            if (error.getLocation() != null) {
                line += Math.max(0, error.getLocation().getLineNr() - 1);
            }
            String message = error.getOriginalMessage();
            var duplicate = DUPLICATE_KEY.matcher(message);
            if (duplicate.lookingAt()) {
                message = "duplicate key \"" + duplicate.group(1)
                        + "\"; keep one key and merge or remove the duplicate values.";
            } else {
                message = "invalid JSON: " + message;
            }
            // The message already names the file and line, so the parser's exception is not
            // attached: Maven would print its message, with parser internals, a second time.
            throw new IllegalArgumentException(metadataPath + ":" + line + ": " + message);
        }
        validateInstructionOptions(metadataPath, firstLine, json, fieldTypes);
        if ((comment && matcher.find()) || metadata == null || !metadata.isObject()) {
            throw new IllegalArgumentException(metadataPath + ":" + firstLine + ": expected one repository metadata object.");
        }
        ((com.fasterxml.jackson.databind.node.ObjectNode) metadata).remove("$schema");
        validateMembership(metadataPath, firstLine, json, metadata, fieldTypes);
        try {
            return generateQueries(metadataPath, entity, id, fieldTypes, relations, extendedQueries, singleResult, metadata, warnings);
        } catch (IllegalArgumentException | UnsupportedOperationException error) {
            if (!external) throw error;
            String message = error.getMessage();
            String suffix = ": " + metadataPath;
            if (message.endsWith(suffix)) message = message.substring(0, message.length() - suffix.length());
            // Maven prints a distinct cause message again. Keep the original stack with the located diagnostic.
            var located = new IllegalArgumentException(metadataPath + ":" + diagnosticLine(json, message) + ": " + message);
            located.setStackTrace(error.getStackTrace());
            throw located;
        }
    }

    private static int lineAt(String source, int offset) {
        return source.substring(0, offset).split("\\R", -1).length;
    }

    private static int diagnosticLine(String json, String message) throws IOException {
        // Semantic validators identify the offending key or value in their message.
        int line = 1;
        int longest = 0;
        try (var parser = JSON.createParser(json)) {
            while (parser.nextToken() != null) {
                if (parser.currentToken() == com.fasterxml.jackson.core.JsonToken.FIELD_NAME
                        || parser.currentToken() == com.fasterxml.jackson.core.JsonToken.VALUE_STRING) {
                    String token = parser.getText();
                    if (token.length() > longest && !token.isBlank()
                            && Pattern.compile("(?<![\\w$])" + Pattern.quote(token) + "(?![\\w$])")
                                    .matcher(message).find()) {
                        longest = token.length();
                        line = parser.currentTokenLocation().getLineNr();
                    }
                }
            }
        }
        return line;
    }

    private static Queries generateQueries(Path path, String entity, String id, Map<String, String> fieldTypes,
                                           Map<String, String> relations, boolean extendedQueries, SingleResult singleResult, JsonNode metadata,
                                           List<String> warnings) {
        metadata.fieldNames().forEachRemaining(key -> {
            if (key.equals("FETCH_PAGE")) {
                warnings.add(path + ": FETCH_PAGE is ignored; use SERVICE_PAGINATION to generate page queries.");
            } else if (EXTENSIONS.contains(key)) {
                if (!extendedQueries) {
                    warnings.add(path + ": " + key + " requires -Djomon.extendedQueries=true.");
                }
            } else if (!METADATA_KEYS.contains(key) && !NON_REPOSITORY_KEYS.contains(key)) {
                throw new UnsupportedOperationException("Unsupported repository metadata " + key + ": " + path);
            }
        });
        var plurality = metadata.path("PLURALITY");
        List<Graph> graphs = RepositoryGraphs.parse(metadata.path("ENTITY_GRAPH_FIELDS"), plurality,
                fieldTypes, relations, path);
        GraphSelection selectGraphs = setting -> {
            if (setting.isMissingNode() || (setting.isBoolean() && setting.booleanValue())) {
                return graphs;
            }
            if (setting.isArray()) {
                return RepositoryGraphs.parse(setting, plurality, fieldTypes, relations, path);
            }
            if (setting.isBoolean()) {
                return List.of();
            }
            throw new IllegalArgumentException("entity_graphs must be a boolean or path array: " + path);
        };
        var methods = new TreeMap<String, QueryMethod>();
        addFindBy(methods, metadata, entity, fieldTypes, selectGraphs, path, false, warnings, singleResult);
        addFindBy(methods, metadata, entity, fieldTypes, selectGraphs, path, true, warnings, singleResult);
        addDerived(methods, metadata.path(FIND_ONE), FIND_ONE, "findBy", entity, true, fieldTypes, path, singleResult);
        var extensions = new TreeMap<String, QueryMethod>();
        if (extendedQueries) {
            addDerived(extensions, metadata.path("EXISTS_BY"), "EXISTS_BY", "existsBy", "boolean", false, fieldTypes, path, singleResult);
            addDerived(extensions, metadata.path("COUNT_BY"), "COUNT_BY", "countBy", "long", false, fieldTypes, path, singleResult);
            addDerived(extensions, metadata.path("DELETE_BY"), "DELETE_BY", "deleteBy", "long", false, fieldTypes, path, singleResult);
            addDerived(extensions, metadata.path("FIND_ONE_BY"), "FIND_ONE_BY", "findBy", entity, true, fieldTypes, path, singleResult);
            addDerived(extensions, metadata.path("FIND_FIRST_BY"), "FIND_FIRST_BY", "findFirstBy", entity, true,
                    fieldTypes, path, singleResult);
            addDerived(extensions, metadata.path("MAX"), "MAX", "findMax", entity, false, fieldTypes, path, singleResult);
            for (var entry : extensions.entrySet()) {
                if (methods.containsKey(entry.getKey())) {
                    mergeSingleResult(methods, entry.getKey(), entry.getValue(), path);
                }
            }
        }
        var result = new ArrayList<>(methods.values().stream()
                .sorted(java.util.Comparator.comparing(method -> method.explanation().signature())).toList());
        var lists = new OrderedMethods();
        addFindAll(lists, metadata, entity, fieldTypes, selectGraphs, path, false);
        addFindAll(lists, metadata, entity, fieldTypes, selectGraphs, path, true);
        result.addAll(lists.rendered());

        var membership = new OrderedMethods();
        addFindAllIn(membership, metadata, entity, fieldTypes, selectGraphs, graphs, path, false);
        addFindAllIn(membership, metadata, entity, fieldTypes, selectGraphs, graphs, path, true);
        var pages = RepositoryPagination.render(metadata, entity, id, fieldTypes, graphs, path, membership);
        result.addAll(membership.rendered());
        result.addAll(pages);
        extensions.entrySet().stream().filter(entry -> !methods.containsKey(entry.getKey()))
                .map(Map.Entry::getValue).sorted(java.util.Comparator.comparing(method -> method.explanation().signature()))
                .filter(value -> result.stream().noneMatch(existing -> existing.source().equals(value.source())))
                .forEach(result::add);
        return new Queries(List.copyOf(result), List.copyOf(warnings), metadata, path);
    }

    private static void addFindBy(Map<String, QueryMethod> methods, JsonNode metadata, String entity,
                                  Map<String, String> fieldTypes, GraphSelection selectGraphs, Path path,
                                  boolean service, List<String> warnings, SingleResult singleResult) {
        String key = service ? "SERVICE_FIND_BY" : "FIND_BY";
        for (JsonNode instruction : instructions(metadata, key, path)) {
            var options = readOptions(instruction, path);
            validateOptions(options, Set.of("by_fields", "is_nulls", "entity_graphs", "optional"), List.of(), path);
            List<String> fields = optionalFields(instruction, "by_fields", fieldTypes, path).stream().sorted().toList();
            if (fields.isEmpty()) {
                throw new IllegalArgumentException("Expected " + key + " with nonempty by_fields: " + path);
            }
            if (options.remove("is_nulls") != null && service && !instruction.path("is_nulls").isEmpty()) {
                warnings.add(path + ": SERVICE_FIND_BY.is_nulls is ignored; use SERVICE_FIND_ONE_BY for null predicates.");
            }
            options.put("by_fields", pythonList(fields));
            String suffix = fields.stream().map(RepositoryQueries::upperFirst).collect(Collectors.joining("And"));
            String arguments = fields.stream().map(name -> fieldTypes.get(name) + " " + name)
                    .collect(Collectors.joining(", "));
            String where = fields.stream().map(name -> "a." + name + " = :" + name)
                    .collect(Collectors.joining(" AND "));
            String query = "SELECT a FROM " + entity + " a WHERE " + where;
            var setting = instruction.path("entity_graphs");
            var decision = singleResult.resolve(instruction);
            if (!graphOnly(setting) && !fields.equals(List.of("id"))) {
                var plain = new LinkedHashMap<>(options);
                if (service) {
                    plain.putIfAbsent("entity_graphs", "False");
                }
                plain.put("entity_graph_collection", "None");
                addSingleResult(methods, key, entity, "findBy" + suffix, arguments, commentText(plain), null, query, decision, path);
            }
            for (Graph graph : selectGraphs.resolve(setting)) {
                var comment = new LinkedHashMap<>(options);
                comment.put("entity_graphs", "True");
                comment.put("entity_graph_collection", graph.metadata());
                addSingleResult(methods, key, entity, "find" + graph.withName() + "By" + suffix, arguments,
                        commentText(comment), graph, query, decision, path);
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
            var allowed = new HashSet<>(Set.of("searchable_fields", "sort", "entity_graphs"));
            validateOptions(options, allowed,
                    LIST_FILTERS.stream().map(ListFilter::key).toList(), path);
            var search = searchFields(instruction, metadata, types, path).stream()
                    .filter(field -> !excluded.contains(field)).toList();
            if (!search.isEmpty()) {
                predicates.add(searchPredicate(search));
                addSearchArgument(arguments, path);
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
                finishListMethod(methods, key, entity, name.toString(), arguments, comment, null, search.size(), query);
            }
            if (wantsGraphs || (service && !instruction.has("entity_graphs"))) {
                for (var graph : graphs) {
                    var comment = new LinkedHashMap<>(options);
                    comment.remove("searchable_fields", "False");
                    comment.putIfAbsent("entity_graphs", "True");
                    finishListMethod(methods, key, entity, name.toString(), arguments, comment, graph, search.size(), query);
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
            var allowed = new HashSet<>(Set.of("in_field", "not_in_field", "searchable_fields", "sort", "entity_graphs"));
            validateOptions(options, allowed, List.of(), path);
            boolean notIn = instruction.has("not_in_field");
            String fieldKey = notIn ? "not_in_field" : "in_field";
            String field = instruction.path(fieldKey).asText();
            String argument = plural(field);
            var search = searchFields(instruction, metadata, types, path).stream()
                    .filter(name -> !name.equals(field)).toList();
            boolean sorted = trueOption(instruction, "sort", path);
            var setting = instruction.path("entity_graphs");
            boolean wantsGraphs = graphOnly(setting);
            var graphs = selectGraphs.resolve(setting);
            var arguments = new ArrayList<String>();
            arguments.add("Collection<" + types.get(field) + "> " + argument);
            if (!search.isEmpty()) {
                addSearchArgument(arguments, path);
            }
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
                finishListMethod(methods, key, entity, name, arguments, comment, graph, search.size(), query);
            }
        }
    }

    private static void finishListMethod(OrderedMethods methods, String key, String entity, String name, List<String> arguments,
                                         Map<String, String> comment, Graph graph, int searchCount, String query) {
        comment.put("entity_graph_collection", graph == null ? "None" : graph.metadata());
        comment.put("searchable_field_length", Integer.toString(searchCount));
        String signature = "List<" + entity + "> findAll" + (graph == null ? "" : graph.withName())
                + name + "(" + String.join(", ", arguments) + ");";
        methods.add(key, signature, commentText(comment), graph, query);
    }

    private static final Pattern SINGLE_RESULT_OPTION = Pattern.compile(
            "/(?:FIND_BY|SERVICE_FIND_BY|SERVICE_FIND_ONE_BY|FIND_ONE_BY|FIND_FIRST_BY)/[0-9]+/optional");

    private static final Pattern LIST_FILTER_VALUE = Pattern.compile(
            "/(?:FIND_ALL|SERVICE_FIND_ALL)/[0-9]+/(?:by_fields|by_or_fields|by_not_fields|is_nulls|is_not_nulls)/[0-9]+");

    private static void validateInstructionOptions(Path path, int firstLine, String json,
                                             Map<String, String> fields) throws IOException {
        try (var parser = JSON.createParser(json)) {
            while (parser.nextToken() != null) {
                String pointer = parser.getParsingContext().pathAsPointer().toString();
                int line = firstLine + parser.currentTokenLocation().getLineNr() - 1;
                if (parser.currentToken() == com.fasterxml.jackson.core.JsonToken.FIELD_NAME
                        && parser.currentName().equals("ordered")) {
                    throw new IllegalArgumentException(path + ":" + line + ": " + pointer
                            + ": remove the legacy 'ordered' key. Use 'sort' where supported for explicit sorting.");
                }
                if (parser.currentToken() == com.fasterxml.jackson.core.JsonToken.FIELD_NAME
                        && parser.currentName().equals("entity_graphs")
                        && SERVICE_GRAPH_OPTION.matcher(pointer).matches()) {
                    String key = pointer.substring(1, pointer.indexOf('/', 1));
                    throw new IllegalArgumentException(path + ":" + line + ": " + pointer
                            + ": remove 'entity_graphs'. The Service loads the associations that the field list"
                            + " selects, so it needs every graph variant. To choose graph variants yourself, use "
                            + key.substring("SERVICE_".length()) + " in the Repository.");
                }
                if (parser.currentToken() == com.fasterxml.jackson.core.JsonToken.FIELD_NAME
                        && pointer.equals("/$schema") && parser.nextToken() != com.fasterxml.jackson.core.JsonToken.VALUE_STRING) {
                    throw new IllegalArgumentException(path + ":" + line + ": /$schema: use a JSON string or remove the key.");
                }
                if (parser.currentToken() == com.fasterxml.jackson.core.JsonToken.FIELD_NAME
                        && parser.currentName().equals("optional")) {
                    if (!SINGLE_RESULT_OPTION.matcher(pointer).matches()) {
                        throw new IllegalArgumentException(path + ":" + line + ": " + pointer
                                + ": remove 'optional'. It applies only to single-Entity lookup instructions.");
                    }
                    if (!parser.nextToken().isBoolean()) {
                        throw new IllegalArgumentException(path + ":" + line + ": " + pointer
                                + ": 'optional' must be true or false. Use a JSON boolean or remove the key.");
                    }
                }
                if (parser.currentToken() == com.fasterxml.jackson.core.JsonToken.VALUE_STRING
                        && LIST_FILTER_VALUE.matcher(pointer).matches() && !fields.containsKey(parser.getText())) {
                    throw new IllegalArgumentException(path + ":" + line + ": " + pointer + ": unknown field '"
                            + parser.getText() + "'. Use a declared Entity field or remove the condition if unintended.");
                }
            }
        }
    }

    private static void validateMembership(Path source, int firstLine, String json, JsonNode metadata,
                                           Map<String, String> fields) throws IOException {
        for (String key : List.of("FIND_ALL_IN", "SERVICE_FIND_ALL_IN")) {
            var instructions = metadata.path(key);
            if (!instructions.isArray()) continue;
            for (int index = 0; index < instructions.size(); index++) {
                var instruction = instructions.get(index);
                if (!instruction.isObject()) continue;
                String location = key + "[" + index + "]";
                String pointer = "/" + key + "/" + index;
                boolean hasIn = instruction.has("in_field");
                boolean hasNotIn = instruction.has("not_in_field");
                if (hasIn && hasNotIn) {
                    throw membershipError(source, firstLine, json, pointer + "/not_in_field", location
                            + " specifies both in_field=" + instruction.get("in_field")
                            + " and not_in_field=" + instruction.get("not_in_field") + ". Keep exactly one.");
                }
                if (!hasIn && !hasNotIn) {
                    throw membershipError(source, firstLine, json, pointer, location
                            + " is missing both in_field and not_in_field. Add one with a declared Entity field.");
                }
                String option = hasIn ? "in_field" : "not_in_field";
                var value = instruction.get(option);
                if (!fields.containsKey(value.asText())) {
                    throw membershipError(source, firstLine, json, pointer + "/" + option, location + "." + option
                            + " uses unknown field " + value + ". Use a declared Entity field: "
                            + String.join(", ", new java.util.TreeSet<>(fields.keySet())) + ".");
                }
            }
        }
    }

    private static IllegalArgumentException membershipError(Path source, int firstLine, String json,
                                                             String pointer, String message) throws IOException {
        try (var parser = JSON.createParser(json)) {
            while (parser.nextToken() != null) {
                if (!parser.getParsingContext().pathAsPointer().toString().equals(pointer)) continue;
                int line = firstLine + parser.currentTokenLocation().getLineNr() - 1;
                return new IllegalArgumentException(source + ":" + line + ": " + message);
            }
        }
        return new IllegalArgumentException(source + ":" + firstLine + ": " + message);
    }

    static String commentText(Map<String, String> options) {
        return options.entrySet().stream().map(entry -> "'" + entry.getKey() + "': " + entry.getValue())
                .collect(Collectors.joining(", "));
    }

    static JsonNode instructions(JsonNode metadata, String key, Path path) {
        var value = metadata.path(key);
        if (!value.isMissingNode() && !value.isArray()) {
            throw new IllegalArgumentException(key + " must be an array: " + path);
        }
        return value;
    }

    static Map<String, String> readOptions(JsonNode instruction, Path path) {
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

    static void validateOptions(Map<String, String> options, Set<String> allowed,
                                        List<String> additional, Path path) {
        for (String key : options.keySet()) {
            if (!allowed.contains(key) && !additional.contains(key)) {
                throw new UnsupportedOperationException("Unsupported query option " + key + ": " + path);
            }
        }
    }

    static boolean trueOption(JsonNode instruction, String key, Path path) {
        var value = instruction.path(key);
        if (!value.isBoolean() && !value.isMissingNode()) {
            throw new IllegalArgumentException(key + " must be a boolean: " + path);
        }
        return value.booleanValue();
    }

    private static boolean graphOnly(JsonNode value) {
        return value.booleanValue() || (value.isArray() && !value.isEmpty());
    }

    static List<String> searchFields(JsonNode instruction, JsonNode metadata, Map<String, String> types,
                                             Path path) {
        var value = instruction.path("searchable_fields");
        if (value.isBoolean() && value.booleanValue()) {
            return globalSearchFields(metadata, types, path);
        }
        return stringFields(value, types, path);
    }

    private static void addDerived(Map<String, QueryMethod> methods, JsonNode instructions, String metadataKey,
                                   String prefix, String returnType, boolean supportsOptional,
                                   Map<String, String> types, Path path, SingleResult singleResult) {
        if (instructions.isMissingNode()) {
            return;
        }
        if (!instructions.isArray()) {
            throw new IllegalArgumentException(metadataKey + " must be an array: " + path);
        }
        for (JsonNode instruction : instructions) {
            if (!instruction.isObject()) {
                throw new IllegalArgumentException("Expected an object in " + metadataKey + ": " + path);
            }
            var suffixes = new ArrayList<String>();
            var arguments = new ArrayList<String>();
            var where = new ArrayList<String>();
            boolean first = metadataKey.equals("FIND_FIRST_BY");
            boolean max = metadataKey.equals("MAX");
            for (PredicateGroup predicate : PREDICATES) {
                if (!instruction.has(predicate.key())) {
                    continue;
                }
                for (String field : readFields(instruction.get(predicate.key()), types, path)) {
                    suffixes.add(upperFirst(field) + predicate.suffix());
                    if (predicate.argument()) {
                        arguments.add(types.get(field) + " " + field);
                    }
                    if (max) {
                        where.add("a." + field + switch (predicate.key()) {
                            case "by_fields" -> " = :" + field;
                            case "by_not_fields" -> " <> :" + field;
                            case "is_nulls" -> " IS NULL";
                            default -> " IS NOT NULL";
                        });
                    }
                }
            }
            if (suffixes.isEmpty() && !first && !max) {
                throw new IllegalArgumentException(metadataKey + " needs at least one predicate: " + path);
            }
            var comment = new StringBuilder("'v2_extension': '").append(metadataKey).append("'");
            var orderTerms = new ArrayList<String>();
            String numberField = instruction.path("number_field").asText();
            if (max && (!instruction.path("number_field").isTextual() || !types.containsKey(numberField))) {
                throw new IllegalArgumentException("MAX needs a declared number_field: " + path);
            }
            instruction.fields().forEachRemaining(entry -> {
                String key = entry.getKey();
                JsonNode value = entry.getValue();
                if (supportsOptional && key.equals("optional") && value.isBoolean()) {
                    comment.append(", 'optional': ").append(pythonBoolean(value.booleanValue()));
                } else if (max && key.equals("number_field")) {
                    comment.append(", 'number_field': '").append(numberField).append("'");
                } else if (first && key.equals("order_by") && value.isArray()) {
                    var orderComments = new ArrayList<String>();
                    for (var order : value) {
                        String field = order.path("field").asText();
                        String direction = order.path("direction").asText();
                        if (!order.isObject() || order.size() != 2 || !types.containsKey(field)
                                || !Set.of("asc", "desc").contains(direction)) {
                            throw new IllegalArgumentException("Invalid FIND_FIRST_BY order term: " + path);
                        }
                        orderTerms.add(upperFirst(field) + upperFirst(direction));
                        orderComments.add(order.fieldNames().next().equals("field")
                                ? "{'field': '" + field + "', 'direction': '" + direction + "'}"
                                : "{'direction': '" + direction + "', 'field': '" + field + "'}");
                    }
                    comment.append(", 'order_by': [").append(String.join(", ", orderComments)).append("]");
                } else if (PREDICATES.stream().anyMatch(predicate -> predicate.key().equals(key))) {
                    comment.append(", '").append(key).append("': ").append(pythonList(readFields(value, types, path)));
                } else {
                    throw new UnsupportedOperationException("Unsupported " + metadataKey + " option " + key + ": " + path);
                }
            });
            if (first && orderTerms.isEmpty()) {
                throw new IllegalArgumentException("FIND_FIRST_BY needs a nonempty order_by: " + path);
            }
            String resultType = max ? types.get(numberField) : returnType;
            String filter = String.join("And", suffixes);
            String name = max ? prefix + upperFirst(numberField) + (filter.isEmpty() ? "" : "By" + filter)
                    : prefix + filter + (first ? "OrderBy" + String.join("", orderTerms) : "");
            String signature = resultType + " " + name + "(" + String.join(", ", arguments) + ");";
            String query = max ? "SELECT MAX(a." + numberField + ") FROM " + returnType + " a"
                    + (where.isEmpty() ? "" : " WHERE " + String.join(" AND ", where)) : null;
            if (supportsOptional) {
                addSingleResult(methods, metadataKey, returnType, name, String.join(", ", arguments),
                        comment.toString(), null, null, singleResult.resolve(instruction), path);
            } else {
                methods.putIfAbsent(signature, method(metadataKey, comment.toString(), null, query, signature));
            }
        }
    }

    private static void addSingleResult(Map<String, QueryMethod> methods, String key, String entity,
                                        String name, String arguments, String details, Graph graph, String query,
                                        SingleResult.Decision decision, Path path) {
        String method = name + "(" + arguments + ")";
        String signature = decision.result().repositoryType(entity) + " " + method + ";";
        var attempt = new QueryMethod(ExplainedMethod.legacy(signature, key, details, decision),
                graph == null ? "" : graph.annotation(), query);
        mergeSingleResult(methods, method, attempt, path);
    }

    private static void mergeSingleResult(Map<String, QueryMethod> methods, String key, QueryMethod attempt, Path path) {
        var previous = methods.putIfAbsent(key, attempt);
        if (previous == null) return;
        var existing = previous.explanation().singleResult();
        var decision = attempt.explanation().singleResult();
        if (!decision.local()) return;
        if (existing.local() && existing.result() != decision.result()) {
            throw new IllegalArgumentException(path + ": conflicting 'optional' values for " + key
                    + ". Keep one override or use the same boolean in both instructions.");
        }
        if (!existing.local()) {
            var updated = attempt.explanation();
            methods.put(key, new QueryMethod(updated, previous.annotation(), previous.query()));
        }
    }

    static List<String> readFields(JsonNode fields, Map<String, String> fieldTypes, Path path) {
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

    static List<String> optionalFields(JsonNode object, String key, Map<String, String> types, Path path) {
        return object.has(key) ? readFields(object.get(key), types, path) : List.of();
    }

    static List<String> globalSearchFields(JsonNode metadata, Map<String, String> types, Path path) {
        var options = metadata.path("SEARCHABLE_FIELDS_OPTIONS");
        List<String> excluded = List.of();
        if (!options.isMissingNode()) {
            if (!options.isObject() || (options.size() > 0 && (options.size() != 1 || !options.has("exclusion")))) {
                throw new IllegalArgumentException("Expected SEARCHABLE_FIELDS_OPTIONS with optional exclusion: " + path);
            }
            excluded = optionalFields(options, "exclusion", types, path);
        }
        return stringFields(metadata.path("SEARCHABLE_FIELDS"), types, path).stream()
                .filter(java.util.function.Predicate.not(excluded::contains)).toList();
    }

    private static List<String> stringFields(JsonNode setting, Map<String, String> types, Path path) {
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

    static String whereClause(List<String> predicates) {
        return switch (predicates.size()) {
            case 0 -> "";
            case 1 -> " WHERE " + predicates.getFirst();
            default -> " WHERE (" + String.join(") AND (", predicates) + ")";
        };
    }

    /**
     * A contains search over the given fields with one {@code query} parameter. A null or empty term matches
     * every row, including rows whose searched fields are null. {@code !} escapes {@code %}, {@code _}, and
     * itself in the term; the generated Service escapes the term with {@code SearchTerms.contains}.
     */
    static String searchPredicate(List<String> search) {
        return ":" + SEARCH_PARAMETER + " IS NULL OR :" + SEARCH_PARAMETER + " = '' OR "
                + search.stream().map(name -> "a." + name + " LIKE CONCAT('%', :" + SEARCH_PARAMETER + ", '%') ESCAPE '!'")
                .collect(Collectors.joining(" OR "));
    }

    static final String SEARCH_PARAMETER = "query";

    static void addSearchArgument(List<String> arguments, Path path) {
        if (arguments.stream().anyMatch(argument -> argument.endsWith(" " + SEARCH_PARAMETER))) {
            throw searchNameClash(path);
        }
        arguments.add("String " + SEARCH_PARAMETER);
    }

    static IllegalArgumentException searchNameClash(Path path) {
        return new IllegalArgumentException(path + ": a filter field named \"" + SEARCH_PARAMETER
                + "\" cannot be combined with searchable_fields, because the search term is passed as \""
                + SEARCH_PARAMETER + "\". Rename the field or remove searchable_fields.");
    }

    private static QueryMethod method(String key, String details, Graph graph, String query, String signature) {
        return new QueryMethod(ExplainedMethod.legacy(signature, key, details),
                graph == null ? "" : graph.annotation(), query);
    }

    static String pythonList(List<String> fields) {
        return fields.stream().map(name -> "'" + name + "'").collect(Collectors.joining(", ", "[", "]"));
    }

    static String pythonBoolean(boolean value) {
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
