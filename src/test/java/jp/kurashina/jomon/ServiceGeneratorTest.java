package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServiceGeneratorTest {
    @Test
    void generatesExactlyTheV2ServiceFixtures() throws IOException {
        Path fixture = Path.of("fixtures/repository");
        Path expected = fixture.resolve("expected-service/library");
        Set<Path> actual = new TreeSet<>();
        try (var paths = Files.list(fixture.resolve("input/library"))) {
            for (Path source : paths.filter(path -> path.toString().endsWith(".java")).toList()) {
                var plan = RepositoryGenerator.plan(source, false, false, true);
                if (plan.isEmpty()) {
                    continue;
                }
                var service = plan.orElseThrow().service().orElseThrow();
                actual.add(service.relativePath());
                assertEquals(Files.readString(expected.resolve(service.relativePath())), service.source(),
                        service.relativePath().toString());
            }
        }
        try (var paths = Files.walk(expected)) {
            assertEquals(new TreeSet<>(paths.filter(Files::isRegularFile).map(expected::relativize).toList()), actual);
        }
    }
}
