package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static jp.kurashina.jomon.RepositoryQueries.commentText;
import static jp.kurashina.jomon.RepositoryQueries.instructions;
import static jp.kurashina.jomon.RepositoryQueries.plural;
import static jp.kurashina.jomon.RepositoryQueries.pythonList;
import static jp.kurashina.jomon.RepositoryQueries.readOptions;
import static jp.kurashina.jomon.RepositoryQueries.upperFirst;

final class ServiceGenerator {
    record Output(Path relativePath, String source, List<ExplainedMethod> methods) {}
    private record Filter(String key, String prefix, String joiner, String suffix, boolean argument) {}
    private static final List<Filter> FILTERS = List.of(
            new Filter("by_fields", "By", "And", "", true),
            new Filter("by_or_fields", "By", "Or", "", true),
            new Filter("by_not_fields", "By", "And", "Not", true),
            new Filter("is_nulls", "", "", "IsNull", false),
            new Filter("is_not_nulls", "", "", "IsNotNull", false));
    record Parts(String suffix, List<String> arguments) {}

    private ServiceGenerator() {}

    static Output generate(Path path, String domainPackage, String entity, String id, Map<String, String> types,
                           Map<String, String> relations, List<String> imports, JsonNode metadata) throws IOException {
        String base = domainPackage.substring(0, domainPackage.length() - ".domain".length());
        String response = entity + "Response";
        String name = entity + (truth(metadata.path("SHARED_SERVICE")) ? "SharedService" : "Service");
        var graphs = RepositoryGraphs.parse(metadata.path("ENTITY_GRAPH_FIELDS"), metadata.path("PLURALITY"),
                types, relations, path);
        String graph = graphs.isEmpty() ? "None" : graphs.getFirst().metadata();
        var methods = new LinkedHashMap<String, ExplainedMethod>();
        String instance = Character.toLowerCase(entity.charAt(0)) + entity.substring(1);
        if (truth(metadata.path("BASIC_SAVE"))) {
            explain(methods, "BASIC_SAVE", entity + " save(" + entity + " " + instance + ");", "");
        }
        if (truth(metadata.path("BASIC_SAVE_ALL"))) {
            explain(methods, "BASIC_SAVE_ALL", "List<" + entity + "> saveAll(List<" + entity + "> " + instance + "List);", "");
        }
        if (truth(metadata.path("BASIC_FIND_ALL"))) {
            explain(methods, "BASIC_FIND_ALL", "List<" + entity + "> findAll();", "");
            explain(methods, "BASIC_FIND_ALL", "List<" + entity + "> findAll(Sort sort);", "");
        }
        if (truth(metadata.path("FIND_WITH_DEPENDENCIES_BY_ID_RAW"))) {
            for (var variant : graphs) {
                explain(methods, "FIND_WITH_DEPENDENCIES_BY_ID_RAW", entity + " find" + variant.withName() + "By" + upperFirst(id)
                        + "(" + types.get(id) + " " + id + ");", "");
            }
        }
        for (var instruction : instructions(metadata, "SERVICE_FIND_BY", path)) {
            var fields = names(instruction.path("by_fields")).stream().sorted().toList();
            if (!types.keySet().containsAll(fields)) {
                continue;
            }
            String arguments = fields.stream().map(field -> types.get(field) + " " + field)
                    .collect(Collectors.joining(", "));
            String method = "findBy" + fields.stream().map(RepositoryQueries::upperFirst)
                    .collect(Collectors.joining("And"));
            var comment = readOptions(instruction, path);
            comment.put("by_fields", pythonList(fields));
            comment.put("repository_instructions", repositoryInstructions("[]"));
            comment.put("entity_graph_collection", graph);
            explain(methods, "SERVICE_FIND_BY", response + " " + method + "(" + (arguments.isEmpty() ? "" : arguments + ", ")
                    + "List<String> fieldList);", commentText(comment));
            String variants = "[{'by_fields': " + pythonList(fields) + ", 'entity_graphs': True}, {'by_fields': "
                    + pythonList(fields) + ", 'entity_graphs': False}]";
            comment.put("repository_instructions", repositoryInstructions(variants));
            explain(methods, "SERVICE_FIND_BY", entity + " " + method + "(" + arguments + ");", commentText(comment));
        }
        for (var instruction : instructions(metadata, "SERVICE_FIND_ONE_BY", path)) {
            var suffix = new ArrayList<String>();
            var args = new ArrayList<String>();
            for (var filter : FILTERS) {
                if (filter.key().equals("by_or_fields")) continue;
                for (String field : names(instruction.path(filter.key()))) {
                    suffix.add(upperFirst(field) + filter.suffix());
                    if (filter.argument()) args.add(types.get(field) + " " + field);
                }
            }
            String type = truth(instruction.path("optional")) ? "Optional<" + entity + ">" : entity;
            explain(methods, "SERVICE_FIND_ONE_BY", type + " findBy" + String.join("And", suffix) + "(" + String.join(", ", args) + ");",
                    "'v2_extension': 'SERVICE_FIND_ONE_BY', " + commentText(readOptions(instruction, path)));
        }
        for (var instruction : instructions(metadata, "SERVICE_FIND_ALL", path)) {
            var parts = parts(instruction, types);
            if (parts == null) parts = new Parts("", new ArrayList<>());
            responseArguments(parts.arguments(), instruction);
            explain(methods, "SERVICE_FIND_ALL", "List<" + response + "> findAll" + parts.suffix() + "("
                    + String.join(", ", parts.arguments()) + ");", serviceComment(metadata, instruction, types, graph, path));
        }
        for (var instruction : instructions(metadata, "SERVICE_FIND_ALL_IN", path)) {
            if (truth(instruction.path("order"))) continue;
            boolean negated = instruction.has("not_in_field");
            String field = instruction.path(negated ? "not_in_field" : "in_field").asText();
            if (!types.containsKey(field)) continue;
            var args = new ArrayList<String>();
            args.add("Collection<" + types.get(field) + "> " + plural(field));
            responseArguments(args, instruction);
            explain(methods, "SERVICE_FIND_ALL_IN", "List<" + response + "> findAllBy" + upperFirst(field)
                    + (negated ? "NotIn" : "In") + "(" + String.join(", ", args) + ");", commentText(readOptions(instruction, path)));
        }
        for (var instruction : pagination(metadata, path)) {
            var parts = parts(instruction, types);
            if (parts == null) continue;
            var args = new ArrayList<String>();
            args.add("Pageable pageable");
            args.addAll(parts.arguments());
            if (truth(instruction.path("searchable_fields"))) args.add("String query");
            args.add("List<String> fieldList");
            String suffix = parts.suffix().isEmpty() || parts.suffix().startsWith("By")
                    ? parts.suffix() : "By" + parts.suffix();
            explain(methods, paginationKey(metadata, instruction), "Pagination<" + response + "> pagination" + suffix
                    + "(" + String.join(", ", args) + ");", serviceComment(metadata, instruction, types, graph, path));
        }
        return new Output(Path.of(base.replace('.', '/'), "service", name + ".java"),
                render(path, base, domainPackage, entity, response, name, methods, imports), List.copyOf(methods.values()));
    }

    private static void explain(Map<String, ExplainedMethod> methods, String key, String signature, String details) {
        methods.putIfAbsent(signature, ExplainedMethod.legacy(signature, key, details));
    }

    static String paginationKey(JsonNode metadata, JsonNode instruction) {
        for (JsonNode explicit : metadata.path("SERVICE_PAGINATION")) {
            if (instruction == explicit) return "SERVICE_PAGINATION";
        }
        return "SERVICE_PAGINATION_COMBINATIONS";
    }

    private static String repositoryInstructions(String findBy) {
        return "{'FIND_BY': " + findBy + ", 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}";
    }

    static void responseArguments(List<String> args, JsonNode instruction) {
        if (truth(instruction.path("searchable_fields"))) args.add("String query");
        args.add("List<String> fieldList");
        if (instruction.path("sort").booleanValue()) args.add("List<String> sortList");
    }

    static Parts parts(JsonNode instruction, Map<String, String> types) {
        var suffix = new StringBuilder();
        var arguments = new ArrayList<String>();
        for (var filter : FILTERS) {
            var fields = names(instruction.path(filter.key()));
            if (fields.isEmpty()) continue;
            if (!types.keySet().containsAll(fields)) return null;
            if (filter.argument()) fields = fields.stream().sorted().toList();
            suffix.append(filter.prefix()).append(fields.stream().map(field -> upperFirst(field) + filter.suffix())
                    .collect(Collectors.joining(filter.joiner())));
            if (filter.argument()) fields.forEach(field -> arguments.add(types.get(field) + " " + field));
        }
        return new Parts(suffix.toString(), arguments);
    }

    private static String serviceComment(JsonNode metadata, JsonNode instruction, Map<String, String> types,
                                         String graph, Path path) {
        var comment = readOptions(instruction, path);
        var by = names(instruction.path("by_fields"));
        if (!by.isEmpty()) comment.put("by_fields", pythonList(by.stream().sorted().toList()));
        comment.put("repository_instructions", repositoryInstructions("[]"));
        comment.put("entity_graph_collection", graph);
        comment.put("searchable_field_length", Integer.toString(searchableCount(metadata, instruction, types)));
        return commentText(comment);
    }

    static int searchableCount(JsonNode metadata, JsonNode instruction, Map<String, String> types) {
        var search = instruction.path("searchable_fields");
        var excluded = new LinkedHashSet<String>();
        for (var filter : FILTERS) {
            if (!filter.key().equals("by_not_fields")) excluded.addAll(names(instruction.path(filter.key())));
        }
        List<String> candidates;
        if (search.isArray()) {
            candidates = names(search);
        } else if (truth(search)) {
            var exclusions = names(metadata.path("SEARCHABLE_FIELDS_OPTIONS").path("exclusion"));
            candidates = types.keySet().stream().filter(field -> !exclusions.contains(field)).toList();
        } else {
            candidates = List.of();
        }
        return (int) candidates.stream().filter(field -> "String".equals(types.get(field))
                && !excluded.contains(field)).count();
    }

    static List<JsonNode> pagination(JsonNode metadata, Path path) {
        var result = new ArrayList<JsonNode>();
        instructions(metadata, "SERVICE_PAGINATION", path).forEach(result::add);
        for (var combination : instructions(metadata, "SERVICE_PAGINATION_COMBINATIONS", path)) {
            var fields = names(combination.path("by_fields"));
            var searches = new LinkedHashSet<Boolean>();
            if (combination.has("searchable_fields")) {
                combination.path("searchable_fields").forEach(node -> searches.add(node.booleanValue()));
            } else {
                searches.add(false);
                searches.add(true);
            }
            int first = !combination.has("include_empty") || combination.path("include_empty").booleanValue() ? 0 : 1;
            for (int size = first; size <= fields.size(); size++) {
                for (var selected : FieldCombinations.ofSize(fields, size)) {
                    for (boolean search : searches) {
                        var instruction = JsonNodeFactory.instance.objectNode();
                        if (!selected.isEmpty()) selected.forEach(instruction.putArray("by_fields")::add);
                        instruction.put("searchable_fields", search);
                        if (!result.contains(instruction)) result.add(instruction);
                    }
                }
            }
        }
        return result;
    }

    static List<String> names(JsonNode array) {
        var result = new ArrayList<String>();
        array.forEach(item -> result.add(item.asText()));
        return result;
    }

    static boolean truth(JsonNode node) {
        return node.booleanValue() || (node.isArray() && !node.isEmpty());
    }

    private static String render(Path path, String base, String domainPackage, String entity, String response,
                                 String name, Map<String, ExplainedMethod> methods, List<String> entityImports) throws IOException {
        var other = new TreeSet<String>();
        var java = new TreeSet<String>();
        var knownTypes = new LinkedHashMap<>(Map.of(
                "List", "java.util.List", "Collection", "java.util.Collection", "Optional", "java.util.Optional",
                "Sort", "org.springframework.data.domain.Sort", "Pageable", "org.springframework.data.domain.Pageable",
                "Pagination", SupportGenerator.packageFor(domainPackage) + ".Pagination"));
        knownTypes.put(entity, domainPackage + "." + entity);
        knownTypes.put(response, base + ".resource." + response);
        entityImports.stream().filter(value -> value.startsWith("java.") && !value.endsWith(".*"))
                .forEach(value -> knownTypes.put(value.substring(value.lastIndexOf('.') + 1), value));
        knownTypes.forEach((type, qualified) -> {
            var pattern = Pattern.compile("(?<![\\w$.])" + Pattern.quote(type) + "(?=[<\\[>,\\s])");
            if (methods.keySet().stream().anyMatch(method -> pattern.matcher(method).find())) {
                (qualified.startsWith("java.") ? java : other).add(qualified);
            }
        });
        var out = new StringBuilder("package ").append(base).append(".service;\n\n");
        other.forEach(value -> out.append("import ").append(value).append(";\n"));
        if (!other.isEmpty() && !java.isEmpty()) out.append('\n');
        java.forEach(value -> out.append("import ").append(value).append(";\n"));
        if (!other.isEmpty() || !java.isEmpty()) out.append('\n');
        out.append("\npublic interface ").append(name).append(" {\n");
        Path insertionPath = path.resolveSibling(entity + "Service.txt");
        if (Files.exists(insertionPath)) {
            String insertion = Files.readString(insertionPath).replace("\r\n", "\n").replace('\r', '\n');
            out.append('\n');
            if (!insertion.isEmpty()) {
                for (String line : insertion.split("\n", -1)) out.append("    ").append(line).append('\n');
            }
            out.append("\n\n");
        }
        boolean inserted = Files.exists(insertionPath);
        for (String signature : methods.keySet()) {
            if (!inserted) out.append('\n');
            inserted = false;
            out.append("    ").append(signature).append('\n');
        }
        if (!methods.isEmpty() || Files.exists(insertionPath)) out.append('\n');
        return out.append("}\n").toString();
    }
}
