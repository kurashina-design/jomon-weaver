package jp.kurashina.jomon;

import com.sun.source.tree.ClassTree;
import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

final class ProjectSources {
    private final Map<String, List<Path>> files = new HashMap<>();

    ProjectSources(List<String> roots, Path output) throws IOException {
        Path generated = GenerationMojo.canonicalPath(output);
        for (String root : roots) {
            Path directory = Path.of(root);
            if (!Files.isDirectory(directory)) continue;
            try (var paths = Files.walk(directory.toRealPath())) {
                for (Path path : paths.filter(Files::isRegularFile)
                        .filter(path -> !path.startsWith(generated))
                        .filter(path -> path.getFileName().toString().endsWith(".java")).sorted().toList()) {
                    Path real = path.toRealPath();
                    if (!real.startsWith(generated)) {
                        files.computeIfAbsent(path.getFileName().toString(), ignored -> new ArrayList<>()).add(real);
                    }
                }
            }
        }
    }

    boolean declares(String qualifiedName) throws IOException {
        int split = qualifiedName.lastIndexOf('.');
        String packageName = qualifiedName.substring(0, split);
        String typeName = qualifiedName.substring(split + 1);
        var candidates = files.getOrDefault(typeName + ".java", List.of());
        for (Path source : candidates) {
            if (declares(source, packageName, typeName)) return true;
        }
        return false;
    }

    private static boolean declares(Path source, String packageName, String typeName) throws IOException {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            var parser = (JavacTask) compiler.getTask(null, manager, diagnostics, List.of("-proc:none"),
                    null, manager.getJavaFileObjectsFromPaths(List.of(source)));
            var unit = parser.parse().iterator().next();
            return unit.getPackageName() != null && packageName.equals(unit.getPackageName().toString())
                    && diagnostics.getDiagnostics().stream().noneMatch(d -> d.getKind() == Diagnostic.Kind.ERROR)
                    && unit.getTypeDecls().stream().anyMatch(declaration -> declaration instanceof ClassTree type
                            && type.getSimpleName().contentEquals(typeName));
        }
    }
}
