package jp.kurashina.jomon;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.HashMap;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

public final class RepositoryGenerator {
    private RepositoryGenerator() {
    }

    public static String generate(Path entitySource) throws IOException {
        return plan(entitySource).source();
    }

    record GeneratedRepository(Path relativePath, String source) {
    }

    static GeneratedRepository plan(Path entitySource) throws IOException {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("Repository generation requires a JDK");
        }
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var files = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            var sources = files.getJavaFileObjectsFromPaths(java.util.List.of(entitySource));
            var parser = (JavacTask) compiler.getTask(null, files, diagnostics,
                    java.util.List.of("-proc:none"), null, sources);
            var unit = parser.parse().iterator().next();
            for (var diagnostic : diagnostics.getDiagnostics()) {
                if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                    throw new IllegalArgumentException(entitySource + ":" + diagnostic.getLineNumber()
                            + ": " + diagnostic.getMessage(Locale.ROOT));
                }
            }
            String fileName = entitySource.getFileName().toString();
            for (var declaration : unit.getTypeDecls()) {
                if (declaration instanceof ClassTree type
                        && fileName.equals(type.getSimpleName() + ".java")) {
                    return render(entitySource, unit.getPackageName() == null ? "" : unit.getPackageName().toString(), type);
                }
            }
            throw new IllegalArgumentException("No class matching file name: " + entitySource);
        }
    }

    private static GeneratedRepository render(Path path, String domainPackage, ClassTree entity) throws IOException {
        var fieldTypes = new HashMap<String, String>();
        var relations = new HashMap<String, String>();
        String idType = null;
        String idName = null;
        for (var member : entity.getMembers()) {
            if (member instanceof VariableTree field) {
                fieldTypes.put(field.getName().toString(), field.getType().toString());
                field.getModifiers().getAnnotations().stream()
                        .map(annotation -> annotation.getAnnotationType().toString())
                        .filter(annotation -> annotation.equals("ManyToOne") || annotation.equals("OneToOne"))
                        .findFirst().ifPresent(annotation -> relations.put(field.getName().toString(), annotation));
            }
            if (member instanceof VariableTree field && field.getModifiers().getAnnotations().stream()
                    .anyMatch(annotation -> {
                        String name = annotation.getAnnotationType().toString();
                        return name.equals("Id") || name.equals("jakarta.persistence.Id");
                    })) {
                if (idType != null) {
                    throw new UnsupportedOperationException("Multiple @Id fields: " + path);
                }
                idType = field.getType().toString();
                idName = field.getName().toString();
            }
        }
        if (idType == null) {
            throw new UnsupportedOperationException("Expected a directly declared @Id field: " + path);
        }
        String name = entity.getSimpleName().toString();
        Path insertionPath = path.resolveSibling(name + "Repository.txt");
        String insertion = Files.exists(insertionPath) ? Files.readString(insertionPath) : "";
        var methods = RepositoryQueries.parse(path, name, idName, fieldTypes, relations);
        String source = RepositoryRenderer.render(domainPackage, name, idType, insertion, methods);
        Path relativePath = Path.of(domainPackage.replace('.', '/')).resolveSibling("repository")
                .resolve(name + "Repository.java");
        return new GeneratedRepository(relativePath, source);
    }
}
