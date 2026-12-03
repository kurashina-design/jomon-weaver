package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static jp.kurashina.jomon.RepositoryQueries.IDENTIFIER;
import static jp.kurashina.jomon.RepositoryQueries.plural;
import static jp.kurashina.jomon.RepositoryQueries.pythonList;
import static jp.kurashina.jomon.RepositoryQueries.upperFirst;

final class RepositoryGraphs {
    private RepositoryGraphs() {
    }

    static boolean validPath(String path) {
        return Arrays.stream(path.split("\\.", -1)).allMatch(part -> IDENTIFIER.matcher(part).matches());
    }

    record Graph(String withName, String annotation, String metadata, String dependencies, String paginationDependency) {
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

    static List<Graph> parse(JsonNode pathsNode, JsonNode plurality, Map<String, String> types,
                                           Map<String, String> relations, Path path) {
        if (pathsNode.isMissingNode() || (pathsNode.isBoolean() && !pathsNode.booleanValue())) {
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
            if (!item.isTextual() || !validPath(value)
                    || !relations.containsKey(parts[0]) || !instructions.add(value)) {
                throw new IllegalArgumentException("Invalid EntityGraph path " + item + ": " + path);
            }
            var nested = nestedByRoot.computeIfAbsent(parts[0], ignored -> new ArrayList<>());
            if (parts.length > 1) {
                nested.add(value);
            }
        }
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
            combinations.addAll(FieldCombinations.ofSize(names, size));
        }
        var annotations = combinations.stream().map(namesInGraph ->
                "@EntityGraph(attributePaths = { \"" + namesInGraph.stream().flatMap(name -> {
                    var nested = fields.get(name).nested();
                    return nested.isEmpty() ? Stream.of(name) : nested.stream();
                }).collect(Collectors.joining("\", \""))
                        + "\" }, type = EntityGraph.EntityGraphType.FETCH)").toList();
        var suffixes = combinations.stream().map(namesInGraph -> "With" + namesInGraph.stream()
                .map(RepositoryQueries::upperFirst).collect(Collectors.joining())).toList();
        var screaming = fields.values().stream().map(GraphField::screaming).toList();
        var screamingCombinations = new ArrayList<List<String>>();
        var sortedScreaming = screaming.stream().sorted().toList();
        for (int size = 1; size <= screaming.size(); size++) {
            screamingCombinations.addAll(FieldCombinations.ofSize(sortedScreaming, size));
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
            variants.add(new Graph(suffixes.get(index), annotations.get(index), metadata, dependencies.get(index),
                    index < screaming.size() ? screaming.get(index) : null));
        }
        return variants;
    }

}
