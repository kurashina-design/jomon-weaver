package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetadataSchemaTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern COMMENT = Pattern.compile(
            "/\\*\\s*\\[REPOSITORY]\\s*(.*?)\\s*\\[/REPOSITORY]\\s*\\*/", Pattern.DOTALL);
    private static final String SCHEMA_HINT =
            "\"$schema\": \"https://jomon-weaver.kurashina.jp/schema/jomon-metadata.schema.json\", ";
    private static final Path LIBRARY = Path.of("fixtures/repository/input/library");

    private static JsonSchema schema() throws Exception {
        var definition = JSON.readTree(Path.of("schema/jomon-metadata.schema.json").toFile());
        return JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(definition);
    }

    @Test
    void validatesEveryFixtureMetadataObject() throws Exception {
        var schema = schema();
        int comments = 0;
        int sidecars = 0;
        try (var files = Files.walk(Path.of("fixtures"))) {
            for (Path source : files.filter(Files::isRegularFile)
                    .filter(path -> !path.toString().contains("/target/"))
                    .filter(path -> path.toString().endsWith(".java") || path.toString().endsWith(".json"))
                    .toList()) {
                String content = Files.readString(source);
                if (source.toString().endsWith(".json")) {
                    String java = source.getFileName().toString().replaceFirst("\\.json$", ".java");
                    if (Files.isRegularFile(source.resolveSibling(java))) {
                        assertValid(schema, content, source);
                        sidecars++;
                    }
                } else {
                    var matcher = COMMENT.matcher(content);
                    while (matcher.find()) {
                        assertValid(schema, matcher.group(1), source);
                        comments++;
                    }
                }
            }
        }
        assertTrue(comments > 0 && sidecars > 0);
    }

    @Test
    void rejectsRepresentativeParserErrors(@TempDir Path directory) throws Exception {
        var schema = schema();
        Path source = directory.resolve("Book.java");
        Files.copy(LIBRARY.resolve("Book.java"), source);
        for (String invalid : List.of(
                """
                {"UNKNOWN": true}
                """,
                """
                {"FIND_ALL": [{"ordered": true}]}
                """,
                """
                {"SERVICE_PAGINATION": [{"by_fields": "title"}]}
                """,
                """
                {"FIND_BY": [{"by_fields": ["title"], "optional": "false"}]}
                """,
                """
                {"FIND_ALL": [{"optional": true}]}
                """,
                """
                {"RESPONSE": {"optional": true}}
                """,
                """
                {"$schema": 123}
                """,
                """
                {"SERVICE_FIND_BY": [{"by_fields": ["title"], "entity_graphs": false}]}
                """,
                """
                {"SERVICE_FIND_ALL": [{"by_fields": ["authorId"], "entity_graphs": ["author"]}]}
                """,
                """
                {"SERVICE_FIND_ALL_IN": [{"in_field": "authorId", "entity_graphs": true}]}
                """)) {
            assertFalse(schema.validate(JSON.readTree(invalid)).isEmpty(), invalid);
            Files.writeString(directory.resolve("Book.json"), invalid);
            assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source), invalid);
        }
    }

    @Test
    void schemaHintDoesNotChangeAnyLayer(@TempDir Path directory) throws Exception {
        var schema = schema();
        Path book = directory.resolve("Book.java");
        Path sidecar = directory.resolve("Book.json");
        Files.copy(LIBRARY.resolve("Book.java"), book);
        String metadata = Files.readString(LIBRARY.resolve("Book.json"));
        Files.writeString(sidecar, metadata);
        var withoutHint = RepositoryGenerator.plan(book, false, true, true, true);
        String hinted = "{" + SCHEMA_HINT + metadata.substring(1);
        assertValid(schema, hinted, sidecar);
        Files.writeString(sidecar, hinted);
        assertEquals(withoutHint, RepositoryGenerator.plan(book, false, true, true, true));

        Path loan = directory.resolve("Loan.java");
        String entity = Files.readString(LIBRARY.resolve("Loan.java"));
        Files.writeString(loan, entity);
        withoutHint = RepositoryGenerator.plan(loan, true, true, true, true);
        Files.writeString(loan, entity.replace("[REPOSITORY] {", "[REPOSITORY] {" + SCHEMA_HINT));
        assertEquals(withoutHint, RepositoryGenerator.plan(loan, true, true, true, true));
    }

    @Test
    void identifiesOnlyTheInsertionUsedByEachLayer(@TempDir Path directory) throws Exception {
        Path source = directory.resolve("LibraryBranch.java");
        Files.copy(LIBRARY.resolve("LibraryBranch.java"), source);
        for (String layer : List.of("Repository", "Service", "ServiceImpl", "Response")) {
            Path file = directory.resolve("LibraryBranch" + layer + ".txt");
            Files.writeString(file, "// manual " + layer);
        }
        var plan = RepositoryGenerator.plan(source, false, true, true, true).orElseThrow();
        assertHeader(plan.source(), "LibraryBranch.java, LibraryBranchRepository.txt");
        assertHeader(plan.service().orElseThrow().source(), "LibraryBranch.java, LibraryBranchService.txt");
        assertHeader(plan.serviceImpl().orElseThrow().source(), "LibraryBranch.java, LibraryBranchServiceImpl.txt");
        assertHeader(plan.response().orElseThrow().source(), "LibraryBranch.java, LibraryBranchResponse.txt");
        var inherited = RepositoryGenerator.plan(LIBRARY.resolve("CollectionShelf.java")).orElseThrow();
        assertHeader(inherited.source(), "CollectionShelf.java (metadata comment), AbstractNamedRecord.java, AbstractRecord.java");
    }

    private static void assertHeader(String output, String inputs) {
        assertTrue(output.startsWith("// Generated by Jomon Weaver. Do not edit this file.\n"
                + "// Source: " + inputs + "\n"
                + "// To change it, edit the inputs above and run mvn generate-sources.\n"
                + "// This code may be used, modified, and distributed under terms of your choice,\n"
                + "// subject to the Jomon Weaver Generated Code Exception. This notice may be removed.\n\npackage "), output);
    }

    private static void assertValid(JsonSchema schema, String source, Path path) throws Exception {
        var errors = schema.validate(JSON.readTree(source));
        assertTrue(errors.isEmpty(), () -> path + ": " + errors);
    }
}
