package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    private int mismatch(Path reference, String actual) throws IOException {
        return java.util.Arrays.mismatch(Files.readAllBytes(reference),
                actual.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
