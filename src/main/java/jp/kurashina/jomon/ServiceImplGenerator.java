package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import jp.kurashina.jomon.RepositoryGraphs.Graph;

import static jp.kurashina.jomon.RepositoryQueries.instructions;
import static jp.kurashina.jomon.RepositoryQueries.plural;
import static jp.kurashina.jomon.RepositoryQueries.upperFirst;
import static jp.kurashina.jomon.ServiceGenerator.names;
import static jp.kurashina.jomon.ServiceGenerator.truth;

final class ServiceImplGenerator {
    record Output(Path relativePath, String source, List<ExplainedMethod> methods) {}
    private final String entity;
    private final String instance;
    private final String repo;
    private final String response;
    private final String list;
    private final String resourceList;
    private final String id;
    private final Map<String, String> types;
    private final List<Graph> graphs;
    private final SingleResult singleResult;
    private final Map<String, SingleResult> repositoryResults;
    private final List<ExplainedMethod> explained = new ArrayList<>();
    private String metadataKey;
    private JsonNode instruction;
    private final List<String> body = new ArrayList<>();

    private ServiceImplGenerator(String entity, String id, Map<String, String> types, List<Graph> graphs, SingleResult singleResult,
                                 List<RepositoryQueries.QueryMethod> queries) {
        this.entity = entity;
        this.id = id;
        this.types = types;
        this.graphs = graphs;
        this.singleResult = singleResult;
        repositoryResults = new java.util.HashMap<>();
        for (var query : queries) {
            var method = query.explanation();
            if (method.singleResult() != null) {
                String declaration = method.declaration();
                repositoryResults.put(declaration.substring(declaration.indexOf(' ') + 1), method.singleResult().result());
            }
        }
        instance = Character.toLowerCase(entity.charAt(0)) + entity.substring(1);
        repo = instance + "Repository";
        response = entity + "Response";
        list = instance + "List";
        resourceList = "get" + entity + "ResponseList";
    }

    static Output generate(Path path, String pkg, String entity, String id, Map<String, String> types,
                           Map<String, String> relations, List<String> imports, JsonNode metadata, SingleResult singleResult,
                           List<RepositoryQueries.QueryMethod> queries) throws IOException {
        var graphs = RepositoryGraphs.parse(metadata.path("ENTITY_GRAPH_FIELDS"), metadata.path("PLURALITY"),
                types, relations, path);
        var generator = new ServiceImplGenerator(entity, id, types, graphs, singleResult, queries);
        generator.methods(metadata, path);
        return generator.render(path, pkg, imports, metadata);
    }

    private void methods(JsonNode metadata, Path path) {
        if (truth(metadata.path("BASIC_SAVE"))) {
            explainFrom("BASIC_SAVE", metadata.path("BASIC_SAVE"));
            start(entity + " save(" + entity + " " + instance + ")", true, false);
            add("    return " + call("save", instance) + ";     ", "}");
        }
        if (truth(metadata.path("BASIC_SAVE_ALL"))) {
            explainFrom("BASIC_SAVE_ALL", metadata.path("BASIC_SAVE_ALL"));
            start("List<" + entity + "> saveAll(List<" + entity + "> " + list + ")", true, false);
            add("    return " + call("saveAll", list) + ";", "}");
        }
        if (truth(metadata.path("BASIC_FIND_ALL"))) {
            explainFrom("BASIC_FIND_ALL", metadata.path("BASIC_FIND_ALL"));
            start("List<" + entity + "> findAll()", true, true);
            add("    return " + call("findAll", "") + ";     ", "}");
            start("List<" + entity + "> findAll(Sort sort)", true, true);
            add("    return " + call("findAll", "sort") + ";     ", "}");
        }
        if (truth(metadata.path("FIND_WITH_DEPENDENCIES_BY_ID_RAW"))) {
            explainFrom("FIND_WITH_DEPENDENCIES_BY_ID_RAW", metadata.path("FIND_WITH_DEPENDENCIES_BY_ID_RAW"));
            for (var graph : graphs) {
                String name = "find" + graph.withName() + "By" + upperFirst(id);
                explained.add(ExplainedMethod.of(entity + " " + name + "(" + types.get(id) + " " + id + ")",
                        metadataKey, instruction));
                add("", "@Override", "@Transactional(readOnly = true)",
                        "public " + entity + " " + name + "(" + types.get(id) + " " + id + "){",
                        "    return " + singleCall(name, id, types.get(id) + " " + id) + ";", "}");
            }
        }
        for (var instruction : unique(instructions(metadata, "SERVICE_FIND_BY", path))) {
            explainFrom("SERVICE_FIND_BY", instruction);
            findBy(instruction);
        }
        for (var instruction : unique(instructions(metadata, "SERVICE_FIND_ONE_BY", path))) {
            explainFrom("SERVICE_FIND_ONE_BY", instruction);
            findOne(instruction);
        }
        for (var instruction : unique(instructions(metadata, "SERVICE_FIND_ALL", path))) {
            explainFrom("SERVICE_FIND_ALL", instruction);
            listQuery(metadata, instruction, false);
        }
        for (var instruction : unique(instructions(metadata, "SERVICE_FIND_ALL_IN", path))) {
            explainFrom("SERVICE_FIND_ALL_IN", instruction);
            listQuery(metadata, instruction, true);
        }
        for (var instruction : new LinkedHashSet<>(ServiceGenerator.pagination(metadata, path))) {
            explainFrom(ServiceGenerator.paginationKey(metadata, instruction), instruction);
            paginate(metadata, instruction, path);
        }
        String collection = instance + "Collection";
        String responses = instance + "ResponseList";
        String signature = "List<" + response + "> " + resourceList + "(Collection<" + entity + "> " + collection
                + ", ResponseField responseField)";
        explained.add(new ExplainedMethod(signature, null, "{}"));
        add("", "private " + signature + " {",
                "    List<" + response + "> " + responses + " = new ArrayList<>();",
                "    if (CollectionUtils.isNotEmpty(" + collection + ")) {",
                "        " + collection + ".forEach(" + instance + " -> " + responses + ".add(new " + response
                        + "(" + instance + ", responseField)));", "    }", "    return " + responses + ";", "}", "");
    }

    private void findBy(JsonNode instruction) {
        var fields = names(instruction.path("by_fields")).stream().sorted().toList();
        if (!types.keySet().containsAll(fields)) return;
        String suffix = "By" + fields.stream().map(RepositoryQueries::upperFirst).collect(Collectors.joining("And"));
        String args = fields.stream().map(field -> types.get(field) + " " + field).collect(Collectors.joining(", "));
        String values = String.join(", ", fields);
        String fallback = fields.equals(List.of("id")) ? call("findById", "id") + ".orElse(null)"
                : singleCall("find" + suffix, values, args);
        start(entity + " find" + suffix + "(" + args + ")", true, true);
        add("    return " + fallback + ";", "}");
        start(response + " find" + suffix + "(" + args + ", List<String> fieldList)", true, true);
        responseField();
        if (graphs.isEmpty()) add("    " + entity + " " + instance + " = " + fallback + ";");
        else {
            add("    " + entity + " " + instance + ";");
            graphSelection(instance, "find", suffix, values, fallback, false, args);
        }
        add("    if (" + instance + " != null) {", "        return new " + response + "(" + instance + ", responseField);",
                "    }", "    return null;", "}");
    }

    private void findOne(JsonNode instruction) {
        var names = new ArrayList<String>();
        var suffix = new ArrayList<String>();
        for (String key : List.of("by_fields", "by_not_fields", "is_nulls", "is_not_nulls")) {
            for (String field : names(instruction.path(key))) {
                suffix.add(upperFirst(field) + switch (key) {
                    case "by_not_fields" -> "Not";
                    case "is_nulls" -> "IsNull";
                    case "is_not_nulls" -> "IsNotNull";
                    default -> "";
                });
                if (key.startsWith("by_")) names.add(field);
            }
        }
        if (suffix.isEmpty()) return;
        String method = "findBy" + String.join("And", suffix);
        String arguments = names.stream().map(field -> types.get(field) + " " + field).collect(Collectors.joining(", "));
        start(entity + " " + method + "(" + arguments + ")", true, true);
        add("    return " + singleCall(method, String.join(", ", names), arguments) + ";", "}");
    }

    private void listQuery(JsonNode metadata, JsonNode instruction, boolean membership) {
        var signatureArgs = new ArrayList<String>();
        var repoArgs = new ArrayList<String>();
        String suffix;
        if (membership) {
            if (truth(instruction.path("order"))) return;
            boolean not = instruction.has("not_in_field");
            String field = instruction.path(not ? "not_in_field" : "in_field").asText();
            if (!types.containsKey(field)) return;
            suffix = "By" + upperFirst(field) + (not ? "NotIn" : "In");
            signatureArgs.add("Collection<" + types.get(field) + "> " + plural(field));
            repoArgs.add(plural(field));
        } else {
            var parts = ServiceGenerator.parts(instruction, types);
            suffix = parts == null ? "" : parts.suffix();
            if (parts != null) {
                signatureArgs.addAll(parts.arguments());
                parts.arguments().forEach(arg -> repoArgs.add(argumentName(arg)));
            }
        }
        ServiceGenerator.responseArguments(signatureArgs, instruction);
        if (truth(instruction.path("searchable_fields"))) {
            for (int i = 0; i < ServiceGenerator.searchableCount(metadata, instruction, types); i++) repoArgs.add("query");
        }
        boolean sort = instruction.path("sort").booleanValue();
        if (sort) repoArgs.add("sort");
        start("List<" + response + "> findAll" + suffix + "(" + String.join(", ", signatureArgs) + ")",
                !membership, !membership);
        responseField();
        if (sort) add("    Sort sort = SortUtils.getSort(sortList);");
        String values = String.join(", ", repoArgs);
        String fallback = call("findAll" + suffix, values);
        if (graphs.isEmpty()) add("    List<" + entity + "> " + list + " = " + fallback + ";");
        else {
            add("    List<" + entity + "> " + list + (membership ? ";" : " = null;"));
            graphSelection(list, "findAll", suffix, values, fallback, false, null);
        }
        add("    return " + resourceList + "(" + list + ", responseField);", "}");
    }

    private void paginate(JsonNode metadata, JsonNode instruction, Path path) {
        if (truth(instruction.path("by_or_fields")) || truth(instruction.path("by_not_fields"))
                || instruction.has("by_field_hints")) return;
        var parts = ServiceGenerator.parts(instruction, types);
        if (parts == null) return;
        var signature = new ArrayList<String>();
        var arguments = new ArrayList<String>();
        signature.add("Pageable pageable");
        signature.addAll(parts.arguments());
        arguments.add("pageable");
        var filters = names(instruction.path("by_fields"));
        parts.arguments().stream().map(ServiceImplGenerator::argumentName).filter(filters::contains).forEach(arguments::add);
        var search = RepositoryQueries.searchFields(instruction, metadata, types, path).stream()
                .filter(field -> parts.arguments().stream().map(ServiceImplGenerator::argumentName).noneMatch(field::equals)).toList();
        String query = "null";
        if (!search.isEmpty()) {
            signature.add("String query");
            search.forEach(field -> arguments.add("query"));
            query = "query";
        }
        signature.add("List<String> fieldList");
        String suffix = parts.suffix();
        if (!suffix.isEmpty() && !suffix.startsWith("By")) suffix = "By" + suffix;
        start("Pagination<" + response + "> pagination" + suffix + "(" + String.join(", ", signature) + ")", true, true);
        responseField();
        if (graphs.isEmpty()) {
            add("    Page<" + entity + "> page = " + call("fetchPage" + suffix, String.join(", ", arguments)) + ";",
                    "    return paginationHelper.get(page, " + query + ", responseField, "
                            + resourceList + "(page.getContent(), responseField));", "}");
        } else {
            String pageOf = "pageOf" + upperFirst(plural(id));
            add("    List<" + entity + "> " + list + ";", "    Sort sort = pageable.getSort();",
                    "    Page<" + types.get(id) + "> " + pageOf + " = "
                            + call("fetchPageOf" + upperFirst(plural(id)) + suffix, String.join(", ", arguments)) + ";");
            String reloadSuffix = "By" + upperFirst(id) + "In";
            String reload = pageOf + ".getContent(), sort";
            graphSelection(list, "findAll", reloadSuffix, reload, call("findAll" + reloadSuffix, reload), true, null);
            add("    Page<" + entity + "> page = new PageImpl<>(" + list + ", pageable, " + pageOf + ".getTotalElements());",
                    "    return paginationHelper.get(page, " + query + ", responseField, " + resourceList
                            + "(" + list + ", responseField));", "}");
        }
    }

    private void graphSelection(String variable, String prefix, String suffix, String arguments, String fallback,
                                boolean pagination, String singleResultParameters) {
        add("    if (ResponseFieldUtils.isNotEmpty(responseField)) {");
        boolean first = true;
        for (var graph : graphs) {
            String dependency = pagination ? graph.paginationDependency() : graph.dependencies();
            if (dependency == null) break;
            String method = prefix + graph.withName() + suffix;
            String query = singleResultParameters == null ? call(method, arguments)
                    : singleCall(method, arguments, singleResultParameters);
            add("        " + (first ? "if" : "} else if") + " (responseField.containsAll(" + dependency + ")) {",
                    "            " + variable + " = " + query + ";");
            first = false;
        }
        add("        } else {", "            " + variable + " = " + fallback + ";", "        }",
                "    } else {", "        " + variable + " = " + fallback + ";", "    }");
    }

    private Output render(Path path, String pkg, List<String> entityImports, JsonNode metadata) throws IOException {
        String name = entity + (truth(metadata.path("SHARED_SERVICE")) ? "SharedService" : "Service");
        String servicePackage = pkg.replace("domain", "service");
        var imports = new TreeSet<>(List.of(pkg + "." + entity, pkg.replace("domain", "repository") + "." + entity + "Repository",
                pkg.replace("domain", "resource") + "." + response, SupportGenerator.packageFor(pkg) + ".PaginationHelper",
                SupportGenerator.packageFor(pkg) + ".ResponseField", SupportGenerator.packageFor(pkg) + ".CollectionUtils",
                "java.util.ArrayList", "java.util.Collection", "java.util.List", "lombok.RequiredArgsConstructor",
                "lombok.extern.slf4j.Slf4j", "org.springframework.stereotype.Service",
                "org.springframework.transaction.annotation.Transactional"));
        var symbols = Map.of("Optional<", "java.util.Optional", "ResponseFieldUtils.", SupportGenerator.packageFor(pkg) + ".ResponseFieldUtils",
                "SortUtils.", SupportGenerator.packageFor(pkg) + ".SortUtils", "Sort sort", "org.springframework.data.domain.Sort",
                "Pagination<", SupportGenerator.packageFor(pkg) + ".Pagination", "Pageable pageable", "org.springframework.data.domain.Pageable",
                "Page<", "org.springframework.data.domain.Page", "new PageImpl<", "org.springframework.data.domain.PageImpl");
        String content = String.join("\n", body);
        symbols.forEach((symbol, imported) -> { if (content.contains(symbol)) imports.add(imported); });
        for (String imported : entityImports) {
            if (!imported.startsWith("java.") || imported.endsWith(".*")) continue;
            String type = imported.substring(imported.lastIndexOf('.') + 1);
            Pattern use = Pattern.compile("(?<![\\w$.])" + Pattern.quote(type) + "(?=[<\\[>,\\s])");
            if (body.stream().anyMatch(line -> line.startsWith("public ") && use.matcher(line).find())
                    || (content.contains("Page<" + type + ">") && types.get(id).equals(type))) imports.add(imported);
        }
        Path insertion = path.resolveSibling(entity + "ServiceImpl.txt");
        String manual = Files.exists(insertion) ? Files.readString(insertion) : null;
        if (manual != null && manual.contains("BeanUtils")) imports.add(SupportGenerator.packageFor(pkg) + ".BeanUtils");
        var out = new StringBuilder("package ").append(servicePackage).append(";\n\n");
        imports.stream().filter(value -> !value.startsWith("java.")).forEach(value -> out.append("import ").append(value).append(";\n"));
        out.append('\n');
        imports.stream().filter(value -> value.startsWith("java.")).forEach(value -> out.append("import ").append(value).append(";\n"));
        if (!graphs.isEmpty()) out.append("\nimport static ").append(pkg).append('.').append(entity).append("_.*;\n");
        out.append("\n\n@Service\n@Transactional\n@Slf4j\n@RequiredArgsConstructor\npublic class ")
                .append(name).append("Impl implements ").append(name).append(" {\n\n")
                .append("    private final ").append(entity).append("Repository ").append(repo).append(";\n")
                .append("    private final PaginationHelper<").append(entity).append(", ").append(response)
                .append("> paginationHelper = new PaginationHelper<>();\n");
        if (manual != null) {
            out.append('\n');
            if (!manual.isEmpty()) {
                for (String line : manual.split("\\R", -1)) out.append("    ").append(line).append('\n');
            }
            out.append("\n\n");
        }
        body.subList(manual == null ? 0 : 1, body.size())
                .forEach(line -> out.append(line.isEmpty() ? "" : "    ").append(line).append('\n'));
        return new Output(Path.of(servicePackage.replace('.', '/'), name + "Impl.java"), out.append("}\n").toString(), List.copyOf(explained));
    }

    private void explainFrom(String key, JsonNode value) {
        metadataKey = key;
        instruction = value;
    }

    private void start(String signature, boolean override, boolean transactional) {
        add("");
        if (override) add("@Override");
        if (transactional) add("@Transactional(readOnly = true)");
        explained.add(ExplainedMethod.of(signature, metadataKey, instruction));
        add("public " + signature + " {");
    }

    private void responseField() {
        add("    ResponseField responseField = ResponseFieldUtils.build(fieldList);");
    }

    private String singleCall(String method, String arguments, String parameters) {
        var result = repositoryResults.getOrDefault(method + "(" + parameters + ")",
                singleResult.resolve(instruction).result());
        return result.unwrap(call(method, arguments));
    }

    private String call(String method, String arguments) {
        return repo + "." + method + "(" + arguments + ")";
    }

    private void add(String... lines) {
        body.addAll(List.of(lines));
    }

    private static LinkedHashSet<JsonNode> unique(JsonNode instructions) {
        var result = new LinkedHashSet<JsonNode>();
        instructions.forEach(result::add);
        return result;
    }

    private static String argumentName(String argument) {
        return argument.substring(argument.lastIndexOf(' ') + 1);
    }
}
