package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResponseGeneratorTest {
    @Test
    void matchesV2ResponseFiles() throws IOException {
        Path fixture = Path.of("fixtures/repository");
        Path expected = fixture.resolve("expected-response/library");
        var actual = new TreeSet<Path>();
        try (var files = Files.list(fixture.resolve("input/library"))) {
            for (var source : files.filter(file -> file.toString().endsWith(".java")).toList()) {
                var plan = RepositoryGenerator.plan(source, false, false, true);
                if (plan.isEmpty()) continue;
                var response = plan.orElseThrow().response().orElseThrow();
                actual.add(response.relativePath());
                assertEquals(Files.readString(expected.resolve(response.relativePath())), response.source(),
                        response.relativePath().toString());
            }
        }
        try (var files = Files.walk(expected)) {
            assertEquals(new TreeSet<>(files.filter(Files::isRegularFile).map(expected::relativize).toList()), actual);
        }
    }
}
