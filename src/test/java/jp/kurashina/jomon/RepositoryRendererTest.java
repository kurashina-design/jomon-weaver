package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryRendererTest {
    private static final Path FIXTURE = Path.of("fixtures/repository");

    @Test
    void matchesPlainRepository() throws IOException {
        assertEquals(expected("Loan"), RepositoryGenerator.generate(input("Loan")));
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
        assertEquals(expected("Publisher"), RepositoryGenerator.generate(input("Publisher")));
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
