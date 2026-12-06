package jp.kurashina.jomon;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectSourcesTest {
    @Test
    void excludesPreviousGeneratedTypesEvenUnderAnAliasedProjectPath(@TempDir Path temporary) throws Exception {
        Path project = Files.createDirectory(temporary.resolve("project"));
        Path alias = Files.createSymbolicLink(temporary.resolve("alias"), project);
        Path output = alias.resolve("target/generated-sources/jomon");
        assertEquals(project.toRealPath().resolve("target/generated-sources/jomon"), GenerationMojo.canonicalPath(output));
        Path generated = Files.createDirectories(output.resolve("example/library/resource"))
                .resolve("BookResponse.java");
        Files.writeString(generated, "package example.library.resource; public class BookResponse {}");
        Path handwritten = Files.createDirectory(project.resolve("src"));
        Files.writeString(handwritten.resolve("AuthorResponse.java"),
                "package example.library.resource; public class AuthorResponse {}");
        var sources = new ProjectSources(List.of(project.toString()), output);
        assertFalse(sources.declares("example.library.resource.BookResponse"));
        assertTrue(sources.declares("example.library.resource.AuthorResponse"));
    }

    @Test
    void rejectsAnOutputUnderTheInputEvenWhenOnlyOnePathUsesASymlink(@TempDir Path temporary) throws Exception {
        Path input = Files.createDirectory(temporary.resolve("entities"));
        Path alias = Files.createSymbolicLink(temporary.resolve("linked-entities"), input);
        Path output = alias.resolve("missing/build");
        assertThrows(IllegalArgumentException.class, () -> GenerationMojo.requireSeparate(
                input.toRealPath(), GenerationMojo.canonicalPath(output), "Input and output directories must be separate"));
    }
}
