package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryRendererTest {
    private static final Path FIXTURE = Path.of("fixtures/repository");

    @Test
    void matchesPlainRepository() throws IOException {
        var loan = RepositoryGenerator.plan(input("Loan")).orElseThrow();
        assertEquals(expected("Loan"), loan.source());
        assertEquals(7, loan.warnings().size());
        assertTrue(loan.warnings().getFirst().contains("FETCH_PAGE is ignored"));
    }

    @Test
    void matchesV2ExtendedQueriesWhenEnabled() throws IOException {
        var loan = RepositoryGenerator.plan(input("Loan"), true).orElseThrow();
        assertEquals(Files.readString(FIXTURE.resolve("expected-extended/LoanRepository.java")), loan.source());
        assertEquals(1, loan.warnings().size());
    }

    @Test
    void legacyMetadataErrorsPointToTheSourceAndExplainTheFix(@TempDir Path directory) throws IOException {
        Path source = directory.resolve("Archive.java");
        String template = """
                package example.library.domain;
                class Archive {
                    @jakarta.persistence.Id private Long id;
                    private String name;
                    /* [REPOSITORY] {
                %s
                    } [/REPOSITORY] */
                }
                """;
        String duplicate = "\"FIND_BY\": [],\n\"FIND_BY\": [{\"by_fields\":[\"name\"]}]";
        String missing = "\"SERVICE_FIND_ALL\": [{\"by_fields\":[\"name\",\n\"missing\"]}]";
        String ordered = "\"FIND_ALL_IN\": [{\"in_field\":\"id\",\n\"ordered\":true}]";
        assertMetadataError(source, template.formatted(duplicate), "duplicate key \"FIND_BY\"", "keep one key");
        assertMetadataError(source, template.formatted("\"FIND_BY\": [],\n}"), "invalid JSON", "double-quote");
        assertMetadataError(source, template.formatted(missing), "SERVICE_FIND_ALL/0/by_fields/1", "declared Entity field");
        assertMetadataError(source, template.formatted(ordered), "FIND_ALL_IN/0/ordered", "remove the legacy");
        for (String key : List.of("SERVICE_FIND_BY", "SERVICE_FIND_ALL")) {
            assertMetadataError(source, template.formatted("\"" + key + "\": [{\"by_fields\":[\"name\"],\n\"entity_graphs\":true}]"),
                    key + "/0/entity_graphs", "use " + key.substring("SERVICE_".length()) + " in the Repository");
        }
        assertMetadataError(source, template.formatted("\"SERVICE_FIND_ALL_IN\": [{\"in_field\":\"name\",\n\"entity_graphs\":[]}]"),
                "SERVICE_FIND_ALL_IN/0/entity_graphs", "use FIND_ALL_IN in the Repository");
    }

    private void assertMetadataError(Path source, String content, String key, String fix) throws IOException {
        Files.writeString(source, content);
        var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
        assertTrue(error.getMessage().startsWith(source + ":7: "), error::getMessage);
        assertTrue(error.getMessage().contains(key), error::getMessage);
        assertTrue(error.getMessage().contains(fix), error::getMessage);
        assertFalse(error.getMessage().contains("DeserializationFeature"), error::getMessage);
        assertNull(error.getCause(), error::getMessage);
    }

    @Test
    void validatesExtendedFieldReferencesOnlyWhenEnabled(@TempDir Path directory) throws IOException {
        Path source = directory.resolve("Archive.java");
        Files.writeString(source, """
                package example.library.domain;
                class Archive {
                    @jakarta.persistence.Id private Long id;
                    /* [REPOSITORY] {"COUNT_BY": [{"by_fields": ["missing"]}]} [/REPOSITORY] */
                }
                """);
        var ordinary = RepositoryGenerator.plan(source).orElseThrow();
        assertTrue(ordinary.warnings().getFirst().contains("COUNT_BY requires"));
        var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source, true));
        assertTrue(error.getMessage().contains("missing"), error::getMessage);
    }

    @Test
    void matchesNestedCollectionPathsAndPerQueryGraphSelection() throws IOException {
        assertEquals(expected("Author"), RepositoryGenerator.generate(input("Author")));
    }

    @Test
    void matchesRepositoryWithManualDeclaration() throws IOException {
        assertEquals(expected("LibraryBranch"),
                RepositoryGenerator.generate(input("LibraryBranch")));
    }

    @Test
    void matchesRepositoryWithFindByQueries() throws IOException {
        var publisher = RepositoryGenerator.plan(input("Publisher")).orElseThrow();
        assertEquals(expected("Publisher"), publisher.source());
        assertEquals(1, publisher.warnings().size());
        assertTrue(publisher.warnings().getFirst().contains("SERVICE_FIND_BY.is_nulls is ignored"));
    }

    @Test
    void matchesRepositoryWithEntityGraphAndSearchablePagination() throws IOException {
        assertEquals(expected("Book"), RepositoryGenerator.generate(input("Book")));
    }

    @Test
    void matchesPaginationWithoutEntityGraphAndPreservesSearchFieldOrder() throws IOException {
        assertEquals(expected("Zine"), RepositoryGenerator.generate(input("Zine")));
    }

    private Path input(String entity) {
        return FIXTURE.resolve("input/library/" + entity + ".java");
    }

    @Test
    void inheritsIdAndQueryFieldAcrossTwoSuperclasses() throws IOException {
        assertEquals(expected("CollectionShelf"), RepositoryGenerator.generate(input("CollectionShelf")));
        assertEquals(java.util.Optional.empty(), RepositoryGenerator.plan(input("AbstractRecord")));
    }

    @Test
    void reportsTheSourceLineOfInvalidMetadata(@TempDir Path directory) throws IOException {
        Path source = directory.resolve("Archive.java");
        Files.writeString(source, """
                package example.library.domain;
                import jakarta.persistence.Id;
                class Archive {
                    @Id private Long id;
                    /* [REPOSITORY]
                {
                    "SERVICE_FIND_BY": bad
                }
                    [/REPOSITORY] */
                }
                """);
        var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.generate(source));
        assertTrue(error.getMessage().startsWith(source + ":7: "), error::getMessage);
    }

    private String expected(String entity) throws IOException {
        return Files.readString(FIXTURE.resolve(
                "expected/library/example/library/repository/" + entity + "Repository.java"));
    }
}
