package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class RepositoryQueries {
    private static final Pattern METADATA = Pattern.compile(
            "/\\*\\s*\\[REPOSITORY]\\s*(.*?)\\s*\\[/REPOSITORY]\\s*\\*/", Pattern.DOTALL);
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);

    private RepositoryQueries() {
    }

    static List<String> parse(Path path, String entity, Map<String, String> fieldTypes) throws IOException {
        String source = Files.readString(path);
        var matcher = METADATA.matcher(source);
        if (!matcher.find()) {
            if (source.contains("[REPOSITORY]")) {
                throw new IllegalArgumentException("Malformed repository metadata: " + path);
            }
            return List.of();
        }
        JsonNode metadata = JSON.readTree(matcher.group(1));
        if (matcher.find() || metadata == null || !metadata.isObject()) {
            throw new IllegalArgumentException("Expected one repository metadata object: " + path);
        }
        metadata.fieldNames().forEachRemaining(key -> {
            if (!key.equals("SERVICE_FIND_BY")) {
                throw new UnsupportedOperationException("Unsupported repository metadata " + key + ": " + path);
            }
        });
        var methods = new TreeMap<String, String>();
        JsonNode instructions = metadata.path("SERVICE_FIND_BY");
        if (instructions.isMissingNode()) {
            return List.of();
        }
        if (!instructions.isArray()) {
            throw new IllegalArgumentException("SERVICE_FIND_BY must be an array: " + path);
        }
        for (JsonNode instruction : instructions) {
            JsonNode fields = instruction.path("by_fields");
            if (!instruction.isObject() || instruction.size() != 1 || !fields.isArray() || fields.isEmpty()) {
                throw new IllegalArgumentException("Expected SERVICE_FIND_BY with nonempty by_fields: " + path);
            }
            var sortedFields = new TreeSet<String>();
            for (JsonNode field : fields) {
                String name = field.asText();
                if (!field.isTextual() || !IDENTIFIER.matcher(name).matches() || !fieldTypes.containsKey(name)
                        || !sortedFields.add(name)) {
                    throw new IllegalArgumentException("Invalid SERVICE_FIND_BY field " + field + ": " + path);
                }
            }
            if (sortedFields.size() == 1 && sortedFields.contains("id")) {
                continue;
            }
            String suffix = sortedFields.stream().map(name -> Character.toUpperCase(name.charAt(0))
                    + name.substring(1)).collect(Collectors.joining("And"));
            String arguments = sortedFields.stream().map(name -> fieldTypes.get(name) + " " + name)
                    .collect(Collectors.joining(", "));
            String where = sortedFields.stream().map(name -> "a." + name + " = :" + name)
                    .collect(Collectors.joining(" AND "));
            String fieldList = sortedFields.stream().map(name -> "'" + name + "'")
                    .collect(Collectors.joining(", ", "[", "]"));
            String signature = entity + " findBy" + suffix + "(" + arguments + ");";
            methods.putIfAbsent(signature, "    /* {'by_fields': " + fieldList
                    + ", 'entity_graphs': False, 'entity_graph_collection': None} */\n"
                    + "    @Query(\"SELECT a FROM " + entity + " a WHERE " + where + "\")\n"
                    + "    " + signature + "\n");
        }
        return List.copyOf(methods.values());
    }
}
