package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceImplGeneratorTest {
    @Test
    void matchesV2ServiceImplementations() throws IOException {
        Path fixture = Path.of("fixtures/repository");
        Path expected = fixture.resolve("expected-impl/library");
        var actual = new TreeSet<Path>();
        try (var files = Files.list(fixture.resolve("input/library"))) {
            for (var source : files.filter(file -> file.toString().endsWith(".java")).toList()) {
                var plan = RepositoryGenerator.plan(source, false, true, true, true);
                if (plan.isEmpty()) continue;
                var implementation = plan.orElseThrow().serviceImpl().orElseThrow();
                actual.add(implementation.relativePath());
                assertEquals(-1, mismatch(expected.resolve(implementation.relativePath()), implementation.source()),
                        implementation.relativePath().toString());
            }
        }
        try (var files = Files.walk(expected)) {
            assertEquals(new TreeSet<>(files.filter(Files::isRegularFile).map(expected::relativize).toList()), actual);
        }
    }

    @Test
    void marksMembershipListsAsReadOnlyOverrides(@TempDir Path directory) throws IOException {
        Path source = directory.resolve("Ticket.java");
        Files.writeString(source, """
                package example.desk.domain;

                import jakarta.persistence.Entity;
                import jakarta.persistence.Id;

                @Entity
                public class Ticket {
                    /* [REPOSITORY] {
                        "SERVICE_FIND_ALL_IN": [{"in_field": "status"}, {"not_in_field": "status", "sort": true}]
                    } [/REPOSITORY] */
                    @Id
                    private Long id;
                    private String status;
                }
                """);
        String implementation = RepositoryGenerator.plan(source, false, true, true, true).orElseThrow()
                .serviceImpl().orElseThrow().source();
        for (String method : new String[] {
                "public List<TicketResponse> findAllByStatusIn(Collection<String> statuses, List<String> fieldList) {",
                "public List<TicketResponse> findAllByStatusNotIn(Collection<String> statuses, List<String> fieldList, List<String> sortList) {"}) {
            assertTrue(implementation.contains("    @Override\n    @Transactional(readOnly = true)\n    " + method),
                    implementation);
        }
    }

    @Test
    void rejectsAFilterFieldNamedLikeTheSearchTerm(@TempDir Path directory) throws IOException {
        for (String instruction : new String[] {
                "\"SERVICE_FIND_ALL\": [{\"by_fields\": [\"query\"], \"searchable_fields\": [\"title\"]}]",
                "\"SERVICE_PAGINATION\": [{\"by_fields\": [\"query\"], \"searchable_fields\": [\"title\"]}]"}) {
            Path source = directory.resolve("Ticket.java");
            Files.writeString(source, """
                    package example.desk.domain;

                    import jakarta.persistence.Entity;
                    import jakarta.persistence.Id;

                    @Entity
                    public class Ticket {
                        /* [REPOSITORY] { %s } [/REPOSITORY] */
                        @Id
                        private Long id;
                        private String query;
                        private String title;
                    }
                    """.formatted(instruction));
            var error = org.junit.jupiter.api.Assertions.assertThrows(Exception.class,
                    () -> RepositoryGenerator.plan(source, false, true, true, true), instruction);
            String messages = "";
            for (Throwable cause = error; cause != null; cause = cause.getCause()) messages += cause.getMessage() + "\n";
            assertTrue(messages.contains("a filter field named \"query\""), messages);
        }
    }

    private int mismatch(Path reference, String actual) throws IOException {
        return java.util.Arrays.mismatch(Files.readAllBytes(reference),
                actual.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
