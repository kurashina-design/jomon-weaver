package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static jp.kurashina.jomon.RepositoryQueries.upperFirst;

final class ResponseGenerator {
    record Output(Path relativePath, String source, List<ExplainedMethod> methods) {}
    private static final Set<String> AUDIT = Set.of("createdBy", "createdDate", "lastModifiedBy", "lastModifiedDate", "version");
    private static final Map<String, String> TYPE_IMPORTS = Map.of(
            "BigDecimal", "java.math.BigDecimal", "Timestamp", "java.sql.Timestamp",
            "LocalDate", "java.time.LocalDate", "LocalDateTime", "java.time.LocalDateTime",
            "LocalTime", "java.time.LocalTime", "YearMonth", "java.time.YearMonth",
            "ZonedDateTime", "java.time.ZonedDateTime", "UUID", "java.util.UUID");
    private static final Map<String, String> MAPPERS = Map.of("String", "String::trim", "Long", "Long::parseLong",
            "Integer", "Integer::parseInt", "Double", "Double::parseDouble");

    private ResponseGenerator() {}

    static Output generate(Path path, String domainPackage, String entity, Map<String, String> types,
                           Map<String, String> relations, JsonNode metadata) throws IOException {
        String pkg = domainPackage.replace("domain", "resource");
        String name = entity + "Response";
        String instance = lowerFirst(entity);
        var instruction = metadata.path("RESPONSE");
        var excluded = new TreeSet<String>();
        instruction.path("exclusions").forEach(value -> excluded.add(value.asText()));
        var stringLists = new LinkedHashMap<String, String>();
        for (var entry : instruction.path("string_to_list")) {
            if (!entry.isObject()) {
                throw new IllegalArgumentException("RESPONSE.string_to_list entries must be objects: " + path);
            }
            if (entry.hasNonNull("field_name")) {
                stringLists.put(entry.path("field_name").asText(), entry.path("class_name").asText());
            }
        }
        var graphFields = new TreeSet<String>();
        metadata.path("ENTITY_GRAPH_FIELDS").forEach(value -> graphFields.add(value.asText().split("\\.", 2)[0]));
        var fields = new LinkedHashMap<>(types);
        excluded.forEach(fields::remove);
        var related = fields.keySet().stream().filter(relations::containsKey).toList();
        var nested = related.stream().filter(graphFields::contains).toList();
        var ignored = new TreeSet<>(related);
        ignored.addAll(stringLists.keySet());
        var constants = ignored.stream().map(ResponseGenerator::constant).toList();

        var imports = new TreeSet<>(List.of("com.fasterxml.jackson.annotation.JsonInclude", domainPackage + "." + entity,
                SupportGenerator.packageFor(domainPackage) + ".ResponseField", SupportGenerator.packageFor(domainPackage) + ".AbstractEntityResponse",
                SupportGenerator.packageFor(domainPackage) + ".BeanUtils", SupportGenerator.packageFor(domainPackage) + ".CollectionUtils",
                SupportGenerator.packageFor(domainPackage) + ".ResponseFieldUtils", "lombok.Data", "lombok.EqualsAndHashCode",
                "java.util.Collection", "java.util.Set"));
        var body = new ArrayList<>(List.of(
                "private static final Set<String> IGNORE_PROPERTY_SET = Set.of(" + String.join(", ", constants) + ");",
                "", "public " + name + "() {};", "",
                "public " + name + "(" + entity + " " + instance + ") {",
                "    rawConstructor(" + instance + ", Set.of());", "}", "",
                "private void rawConstructor(" + entity + " " + instance + ", Set<String> excludedFields) {",
                "    BeanUtils.copyProperties(" + instance
                        + ", this, ResponseFieldUtils.ignoring(IGNORE_PROPERTY_SET, excludedFields));"));
        stringLists.forEach((field, type) -> stringList(body, instance, field, type, false));
        body.addAll(List.of("}", "", "public " + name + "(" + entity + " " + instance
                        + ", ResponseField responseField) {;",
                "    if (ResponseFieldUtils.isEmpty(responseField)) {",
                "        rawConstructor(" + instance + ", ResponseFieldUtils.excludedFields(responseField));",
                "        return;", "    }",
                "    Set<String> rootFields = responseField.getRootFields();",
                "    if (CollectionUtils.isNotEmpty(rootFields)) {",
                "        rootFieldsConstructor(" + instance + ", rootFields, responseField.getExcludedFields());",
                "    }"));
        if (!nested.isEmpty()) {
            body.addAll(List.of("    for (String nestedFieldKey : responseField.getNestedFieldKeySet()) {",
                    "        ResponseField nestedField = responseField.getNestedField(nestedFieldKey);",
                    "        switch (nestedFieldKey) {"));
            for (String field : nested) {
                body.add("            case " + constant(field) + ":");
                nestedAssignment(body, instance, field, fields.get(field), "                ", true);
                body.add("                break;");
            }
            body.addAll(List.of("        }", "    }"));
        }
        body.addAll(List.of("}", "private void rootFieldsConstructor(" + entity + " " + instance
                        + ", Collection<String> rootFields, Set<String> excludedFields) {",
                "    if (rootFields.contains(\"ALL\")) {", "        rawConstructor(" + instance + ", excludedFields);",
                "    } else {", "        BeanUtils.copySpecificProperties(" + instance
                        + ", this, rootFields, IGNORE_PROPERTY_SET);"));
        stringLists.forEach((field, type) -> stringList(body, instance, field, type, true));
        body.add("    }");
        for (String field : nested) {
            body.add("    if (rootFields.contains(" + constant(field) + ")) {");
            nestedAssignment(body, instance, field, fields.get(field), "        ", false);
            body.add("    }");
        }
        body.addAll(List.of("}", ""));
        fields.forEach((field, type) -> {
            if (AUDIT.contains(field) || relations.containsKey(field)) return;
            String imported = TYPE_IMPORTS.get(type.split("<", 2)[0].strip());
            if (imported != null) imports.add(imported);
            if (field.contains("YearMonth")) imports.add("java.time.YearMonth");
            if (stringLists.containsKey(field)) {
                body.add("private List<" + box(stringLists.get(field)) + "> " + field + " = new ArrayList<>();");
            } else {
                body.add("private " + box(type) + " " + field + ";");
            }
            body.add("");
        });
        for (String field : nested) {
            String type = fields.get(field);
            String element = element(type);
            imports.add(domainPackage + "." + element);
            if (collection(type)) {
                imports.addAll(List.of("java.util.ArrayList", "java.util.List"));
            } else {
                imports.add(pkg + "." + element + "Response");
            }
            body.add("private " + (collection(type) ? "List<" + element + "Response>" : element + "Response")
                    + " " + field + ";");
            body.add("");
        }
        if (!stringLists.isEmpty()) {
            imports.addAll(List.of("java.util.ArrayList", "java.util.List", "java.util.Arrays",
                    "java.util.stream.Collectors", SupportGenerator.packageFor(domainPackage) + ".StringUtils"));
        }
        var options = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        if (!instruction.isMissingNode()) options.set("response", instruction);
        if (metadata.has("ENTITY_GRAPH_FIELDS")) options.set("entityGraphFields", metadata.get("ENTITY_GRAPH_FIELDS"));
        var methods = body.stream().filter(line -> line.startsWith("public ") || line.startsWith("private "))
                .filter(line -> line.endsWith("{") || line.endsWith("{};") || line.endsWith("{;"))
                .map(line -> line.substring(line.indexOf(' ') + 1, line.indexOf('{')).stripTrailing())
                .map(signature -> ExplainedMethod.of(signature, instruction.isMissingNode()
                        ? (metadata.has("ENTITY_GRAPH_FIELDS") ? "ENTITY_GRAPH_FIELDS" : null) : "RESPONSE", options))
                .toList();
        return new Output(Path.of(pkg.replace('.', '/'), name + ".java"),
                render(path, entity, name, pkg, domainPackage, imports, constants, body), methods);
    }

    private static String render(Path path, String entity, String name, String pkg, String domainPackage,
                                 Set<String> imports, List<String> constants, List<String> body) throws IOException {
        var out = new StringBuilder("package ").append(pkg).append(";\n\n");
        imports.stream().filter(value -> !value.startsWith("java.")).forEach(value -> out.append("import ").append(value).append(";\n"));
        out.append('\n');
        imports.stream().filter(value -> value.startsWith("java.")).forEach(value -> out.append("import ").append(value).append(";\n"));
        if (!constants.isEmpty()) {
            out.append('\n');
            constants.stream().sorted(Comparator.comparing((String constant) -> constant.contains("_"))
                    .thenComparing(Comparator.naturalOrder())).forEach(constant -> out.append("import static ")
                            .append(domainPackage).append('.').append(entity).append("_.").append(constant).append(";\n"));
        }
        out.append("\n\n@Data\n@EqualsAndHashCode(callSuper = true)\n@JsonInclude(JsonInclude.Include.NON_EMPTY)\n")
                .append("public class ").append(name).append(" extends AbstractEntityResponse {\n\n");
        body.forEach(line -> out.append(line.isEmpty() ? "" : "    ").append(line).append('\n'));
        Path insertion = path.resolveSibling(name + ".txt");
        if (Files.exists(insertion)) {
            String value = Files.readString(insertion);
            if (!value.isEmpty()) {
                for (String line : value.split("\\R", -1)) {
                    out.append("    ").append(line).append('\n');
                }
            }
            out.append("\n\n");
        }
        return out.append("}\n").toString();
    }

    private static void nestedAssignment(List<String> body, String instance, String field, String type,
                                         String indent, boolean nested) {
        String element = element(type);
        String suffix = nested ? ", nestedField" : "";
        body.add(indent + type + " " + field + " = " + instance + ".get" + upperFirst(field) + "();");
        if (collection(type)) {
            String variable = field.equals("children") ? "child" : lowerFirst(element);
            body.add(indent + "if (CollectionUtils.isNotEmpty(" + field + ")) {");
            body.add(indent + "    this." + field + " = new ArrayList<>();");
            body.add(indent + "    for (" + element + " " + variable + " : " + field + ") {");
            body.add(indent + "        this." + field + ".add(new " + element + "Response(" + variable + suffix + "));");
            body.add(indent + "    }");
        } else {
            body.add(indent + "if (" + field + " != null) {");
            body.add(indent + "    this." + field + " = new " + element + "Response(" + field + suffix + ");");
        }
        body.add(indent + "}");
    }

    private static void stringList(List<String> body, String instance, String field, String type, boolean root) {
        String mapper = MAPPERS.get(type);
        if (mapper == null) return;
        String getter = instance + ".get" + upperFirst(field) + "()";
        String assignment = "this." + field + " = Arrays.stream(" + getter
                + ".split(\",\")).map(" + mapper + ").collect(Collectors.toList());";
        if (root) {
            body.addAll(List.of("        if (rootFields.contains(" + constant(field) + ")) {",
                    "            if (StringUtils.isNotEmpty(" + getter + ")) {", "        " + assignment,
                    "            }", "        }"));
        } else {
            body.addAll(List.of("    if (!excludedFields.contains(" + constant(field) + ") && StringUtils.isNotEmpty("
                    + getter + ")) {", "        " + assignment, "    }"));
        }
    }

    private static boolean collection(String type) {
        return type.startsWith("List<") || type.startsWith("Set<") || type.startsWith("Collection<");
    }

    private static String element(String type) {
        String element = collection(type) ? type.substring(type.indexOf('<') + 1, type.lastIndexOf('>')).strip() : type;
        return element.substring(element.lastIndexOf('.') + 1);
    }

    private static String box(String type) {
        return type.equals("boolean") ? "Boolean" : type;
    }

    private static String constant(String name) {
        return upperFirst(name).replaceAll("(?<!^)(?=[A-Z])", "_").toUpperCase(Locale.ROOT);
    }

    private static String lowerFirst(String name) {
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
