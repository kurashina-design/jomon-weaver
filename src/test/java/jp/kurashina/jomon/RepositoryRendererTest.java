package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RepositoryRendererTest {
    private static final Path FIXTURE = Path.of("fixtures/repository");

    @Test
    void matchesPlainRepository() throws IOException {
        assertEquals(expected("Author"),
                RepositoryGenerator.generate(input("Author")));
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
    void rejectsUnimplementedMetadata() {
        assertThrows(UnsupportedOperationException.class, () -> RepositoryGenerator.generate(input("Book")));
    }

    private Path input(String entity) {
        return FIXTURE.resolve("input/library/" + entity + ".java");
    }

    private String expected(String entity) throws IOException {
        return Files.readString(FIXTURE.resolve(
                "expected/library/example/library/repository/" + entity + "Repository.java"));
    }
}
