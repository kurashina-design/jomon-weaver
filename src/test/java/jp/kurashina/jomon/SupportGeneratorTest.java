package jp.kurashina.jomon;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SupportGeneratorTest {
    @Test
    void emitsOnlyReachableHelpersOncePerPackage() throws Exception {
        Path root = Path.of("generated");
        var plan = new LinkedHashMap<Path, String>();
        plan.put(root.resolve("first.java"), "import example.library.support.ResponseFieldUtils;\n");
        plan.put(root.resolve("second.java"), "import example.library.support.ResponseFieldUtils;\n");
        plan.put(root.resolve("third.java"), "import example.archive.support.Pagination;\n");
        SupportGenerator.addToPlan(plan, root);
        assertEquals(Set.of(root.resolve("first.java"), root.resolve("second.java"), root.resolve("third.java"),
                root.resolve("example/library/support/ResponseFieldUtils.java"),
                root.resolve("example/library/support/ResponseField.java"),
                root.resolve("example/library/support/CollectionUtils.java"),
                root.resolve("example/archive/support/Pagination.java")), plan.keySet());
        assertTrue(plan.get(root.resolve("example/archive/support/Pagination.java"))
                .startsWith(GeneratedHeader.SUPPORT + "package example.archive.support;"));
    }
}
