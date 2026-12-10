package jp.kurashina.jomon;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityInputTest {
    @TempDir Path directory;

    @Test
    void rejectsDefaultAndExplicitEagerAssociations() throws Exception {
        for (String annotation : List.of("ManyToOne", "OneToOne",
                "ManyToOne(fetch = FetchType.EAGER)", "OneToOne(fetch = EAGER)",
                "OneToMany(fetch = jakarta.persistence.FetchType.EAGER)", "ManyToMany(fetch = FetchType.EAGER)")) {
            Path source = entity("@"+ annotation + " private Book related;");
            var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
            assertTrue(error.getMessage().startsWith(source + ":5: "), error::getMessage);
            assertTrue(error.getMessage().contains("'related'"), error::getMessage);
            assertTrue(error.getMessage().contains("fetch = FetchType.LAZY"), error::getMessage);
        }
    }

    @Test
    void acceptsExplicitLazyAndDefaultToMany() throws Exception {
        for (String annotation : List.of("ManyToOne(fetch = FetchType.LAZY)", "OneToOne(fetch = LAZY)",
                "OneToMany", "ManyToMany")) {
            assertTrue(RepositoryGenerator.plan(entity("@" + annotation + " private Book related;")).isPresent());
        }
    }

    @Test
    void diagnosesAnEagerAssociationOnAnInheritedGetterAtItsDeclaration() throws Exception {
        Path parent = directory.resolve("Base.java");
        Files.writeString(parent, """
                package example.library.domain;
                abstract class Base {
                    @jakarta.persistence.OneToOne Book getRelated() { return null; }
                }
                """);
        Path source = entity("");
        Files.writeString(source, Files.readString(source).replace("class Book {", "class Book extends Base {"));
        var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
        assertTrue(error.getMessage().startsWith(parent + ":3: "), error::getMessage);
        assertTrue(error.getMessage().contains("'related'"), error::getMessage);
    }

    @Test
    void sidecarAndCommentProduceIdenticalFourLayerOutput() throws Exception {
        Path fixture = Path.of("fixtures/repository/input/library");
        Path original = fixture.resolve("Book.java");
        Path copy = directory.resolve("Book.java");
        Files.writeString(copy, Files.readString(original).replace("    private String title;",
                "    /* [REPOSITORY] " + Files.readString(fixture.resolve("Book.json"))
                        + " [/REPOSITORY] */\n    private String title;"));
        var sidecar = RepositoryGenerator.plan(original, false, true, true, true).orElseThrow();
        var comment = RepositoryGenerator.plan(copy, false, true, true, true).orElseThrow();
        assertEquals(body(sidecar.source()), body(comment.source()));
        assertEquals(body(sidecar.service().orElseThrow().source()), body(comment.service().orElseThrow().source()));
        assertEquals(body(sidecar.serviceImpl().orElseThrow().source()), body(comment.serviceImpl().orElseThrow().source()));
        assertEquals(body(sidecar.response().orElseThrow().source()), body(comment.response().orElseThrow().source()));
        assertTrue(sidecar.source().contains("// Source: Book.java, Book.json\n"));
        assertTrue(comment.source().contains("// Source: Book.java (metadata comment)\n"));
    }

    @Test
    void diagnosesBothSourcesWhenMetadataIsDefinedTwice() throws Exception {
        Path source = entity("/* [REPOSITORY] {} [/REPOSITORY] */");
        Path json = directory.resolve("Book.json");
        Files.writeString(json, "{}");
        var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
        assertTrue(error.getMessage().contains(source + ":5:"), error::getMessage);
        assertTrue(error.getMessage().contains(json + ":1"), error::getMessage);
    }

    @Test
    void reportsStrictMetadataErrorsAtTheJsonLine() throws Exception {
        Path source = entity("");
        Path json = directory.resolve("Book.json");
        for (String content : List.of("{\n\"FIND_BY\": [],\n\"FIND_BY\": []\n}",
                "{\n\"SERVICE_FIND_ALL\": [{\"by_fields\": [\n\"missing\"]}]\n}",
                "{\n\"SERVICE_FIND_ALL\": [{\n\"ordered\": true}]\n}",
                "{\n\n\"UNSUPPORTED\": true\n}",
                "{\n\n\"SERVICE_FIND_BY\": [!]}")) {
            Files.writeString(json, content);
            var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
            assertTrue(error.getMessage().startsWith(json + ":3: "), error::getMessage);
        }
    }

    @Test
    void reportsOptionalOnListAndPaginationAtTheKeyLine() throws Exception {
        Path source = entity("");
        Path json = directory.resolve("Book.json");
        for (String key : List.of("FIND_ALL", "SERVICE_PAGINATION")) {
            Files.writeString(json, """
                    {
                        "%s": [{
                            "optional": true
                        }]
                    }
                    """.formatted(key));
            var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
            assertTrue(error.getMessage().startsWith(json + ":3: /" + key + "/0/optional: "), error::getMessage);
            assertTrue(error.getMessage().contains("remove 'optional'"), error::getMessage);
        }
    }

    @Test
    void reportsNonBooleanOptionalInTheEntityComment() throws Exception {
        Path source = entity("""
                /* [REPOSITORY] {
                    "SERVICE_FIND_BY": [{
                        "by_fields": ["id"],
                        "optional": "false"
                    }]
                } [/REPOSITORY] */
                """);
        var error = assertThrows(IllegalArgumentException.class, () -> RepositoryGenerator.plan(source));
        assertTrue(error.getMessage().startsWith(source + ":8: /SERVICE_FIND_BY/0/optional: "), error::getMessage);
        assertTrue(error.getMessage().contains("Use a JSON boolean or remove the key"), error::getMessage);
    }

    private static String body(String source) {
        return source.substring(source.indexOf("package "));
    }

    private Path entity(String member) throws Exception {
        Path source = directory.resolve("Book.java");
        Files.writeString(source, """
                package example.library.domain;
                import jakarta.persistence.*;
                class Book {
                    @Id private Long id;
                    %s
                }
                """.formatted(member));
        return source;
    }
}
