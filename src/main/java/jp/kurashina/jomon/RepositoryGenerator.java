package jp.kurashina.jomon;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.Modifier;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

public final class RepositoryGenerator {
    private RepositoryGenerator() {
    }

    public static String generate(Path entitySource) throws IOException {
        return plan(entitySource).orElseThrow(() ->
                new IllegalArgumentException("Abstract class has no Repository: " + entitySource)).source();
    }

    record GeneratedRepository(Path relativePath, String source, List<String> warnings,
                               String domainPackage, long declarationLine, boolean sharedService, List<ExplainedMethod> methods,
                               Optional<ServiceGenerator.Output> service, Optional<ResponseGenerator.Output> response,
                               Optional<ServiceImplGenerator.Output> serviceImpl) {
    }

    private record ParsedClass(String packageName, ClassTree tree, List<String> imports, long declarationLine) {
    }

    static Optional<GeneratedRepository> plan(Path entitySource) throws IOException {
        return plan(entitySource, false);
    }

    static Optional<GeneratedRepository> plan(Path entitySource, boolean extendedQueries) throws IOException {
        return plan(entitySource, extendedQueries, false);
    }

    static Optional<GeneratedRepository> plan(Path entitySource, boolean extendedQueries,
                                              boolean services) throws IOException {
        return plan(entitySource, extendedQueries, services, false);
    }

    static Optional<GeneratedRepository> plan(Path entitySource, boolean extendedQueries,
                                              boolean services, boolean responses) throws IOException {
        return plan(entitySource, extendedQueries, services, responses, false);
    }

    static Optional<GeneratedRepository> plan(Path entitySource, boolean extendedQueries,
                                              boolean services, boolean responses, boolean serviceImpl) throws IOException {
        return plan(entitySource, extendedQueries, services, responses, serviceImpl, SingleResult.ENTITY);
    }

    static Optional<GeneratedRepository> plan(Path entitySource, boolean extendedQueries, boolean services,
                                               boolean responses, boolean serviceImpl, SingleResult singleResult) throws IOException {
        ParsedClass parsed = parseClass(entitySource);
        if (parsed.tree().getModifiers().getFlags().contains(Modifier.ABSTRACT)) {
            return Optional.empty();
        }
        return Optional.of(render(entitySource, parsed, extendedQueries, services, responses, serviceImpl, singleResult));
    }

    private static ParsedClass parseClass(Path entitySource) throws IOException {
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
                    var positions = Trees.instance(parser).getSourcePositions();
                    for (var member : type.getMembers()) {
                        String name;
                        ModifiersTree modifiers;
                        if (member instanceof VariableTree field) {
                            name = field.getName().toString();
                            modifiers = field.getModifiers();
                        } else if (member instanceof MethodTree method) {
                            String getter = method.getName().toString();
                            if (!method.getParameters().isEmpty() || !getter.startsWith("get") || getter.length() <= 3) {
                                continue;
                            }
                            name = java.beans.Introspector.decapitalize(getter.substring(3));
                            modifiers = method.getModifiers();
                        } else {
                            continue;
                        }
                        if (hasEagerAssociation(modifiers)) {
                            long line = unit.getLineMap().getLineNumber(positions.getStartPosition(unit, member));
                            throw new IllegalArgumentException(entitySource + ":" + line + ": field '"
                                    + name + "' uses EAGER fetching. Write fetch = FetchType.LAZY.");
                        }
                    }
                    String packageName = unit.getPackageName() == null ? "" : unit.getPackageName().toString();
                    var imports = unit.getImports().stream().filter(entry -> !entry.isStatic())
                            .map(entry -> entry.getQualifiedIdentifier().toString()).toList();
                    long line = unit.getLineMap().getLineNumber(positions.getStartPosition(unit, type));
                    return new ParsedClass(packageName, type, imports, line);
                }
            }
            throw new IllegalArgumentException("No class matching file name: " + entitySource);
        }
    }

    private static boolean hasEagerAssociation(ModifiersTree modifiers) {
        for (var annotation : modifiers.getAnnotations()) {
            String name = annotation.getAnnotationType().toString();
            if (name.startsWith("jakarta.persistence.") || name.startsWith("javax.persistence.")) {
                name = name.substring(name.lastIndexOf('.') + 1);
            }
            boolean toOne = name.equals("ManyToOne") || name.equals("OneToOne");
            if (!toOne && !name.equals("ManyToMany") && !name.equals("OneToMany")) continue;
            var fetch = annotation.getArguments().stream().filter(argument -> argument instanceof AssignmentTree assignment
                    && assignment.getVariable().toString().equals("fetch")).map(AssignmentTree.class::cast).findFirst();
            if (fetch.isEmpty()) {
                if (toOne) return true;
                continue;
            }
            var value = fetch.orElseThrow().getExpression();
            if ((value instanceof MemberSelectTree member ? member.getIdentifier().toString() : value.toString())
                    .equals("EAGER")) return true;
        }
        return false;
    }

    private static GeneratedRepository render(Path path, ParsedClass parsed, boolean extendedQueries,
                                               boolean services, boolean responses, boolean serviceImpl, SingleResult singleResult) throws IOException {
        String domainPackage = parsed.packageName();
        ClassTree entity = parsed.tree();
        var fieldTypes = new LinkedHashMap<String, String>();
        var relations = new HashMap<String, String>();
        String idType = null;
        String idName = null;
        var inheritedSources = new java.util.LinkedHashSet<Path>();
        for (var entry : inheritedFields(path, parsed, true, inheritedSources).entrySet()) {
            String fieldName = entry.getKey();
            var field = entry.getValue();
            fieldTypes.put(fieldName, field.getType().toString());
            var annotations = field.getModifiers().getAnnotations().stream()
                    .map(annotation -> annotation.getAnnotationType().toString())
                    .map(name -> name.startsWith("jakarta.persistence.")
                            ? name.substring("jakarta.persistence.".length()) : name)
                    .toList();
            annotations.stream().filter(name -> java.util.Set.of("ManyToOne", "OneToOne", "OneToMany", "ManyToMany")
                            .contains(name))
                    .findFirst().ifPresent(annotation -> relations.put(fieldName, annotation));
            if (annotations.contains("Id")) {
                if (idType != null) {
                    throw new UnsupportedOperationException("Multiple @Id fields: " + path);
                }
                idType = field.getType().toString();
                idName = fieldName;
            }
        }
        if (idType == null) {
            throw new UnsupportedOperationException("Expected one @Id field in the class hierarchy: " + path);
        }
        String name = entity.getSimpleName().toString();
        Path insertionPath = path.resolveSibling(name + "Repository.txt");
        String insertion = Files.exists(insertionPath) ? Files.readString(insertionPath) : "";
        var queries = RepositoryQueries.parse(path, name, idName, fieldTypes, relations, extendedQueries, singleResult);
        var header = new GeneratedHeader(path, queries.metadataSource(), inheritedSources);
        String source = header.forOutput(insertionPath) + RepositoryRenderer.render(domainPackage, name, idType, insertion, queries.methods().stream().map(RepositoryQueries.QueryMethod::source).toList(),
                parsed.imports());
        Path relativePath = Path.of(domainPackage.replace('.', '/')).resolveSibling("repository")
                .resolve(name + "Repository.java");
        var service = services ? Optional.of(ServiceGenerator.generate(path, domainPackage, name, idName,
                fieldTypes, relations, parsed.imports(), queries.metadata())) : Optional.<ServiceGenerator.Output>empty();
        service = service.map(output -> new ServiceGenerator.Output(output.relativePath(),
                header.forOutput(path.resolveSibling(name + "Service.txt")) + output.source(), output.methods()));
        Optional<ResponseGenerator.Output> response = Optional.empty();
        if (responses) {
            var orderedTypes = new LinkedHashMap<String, String>();
            inheritedFields(path, parsed, false, inheritedSources).forEach((fieldName, field) -> {
                var modifiers = field.getModifiers();
                if (!modifiers.getFlags().contains(Modifier.STATIC) && modifiers.getAnnotations().stream()
                        .noneMatch(annotation -> annotation.getAnnotationType().toString().endsWith("Transient"))) {
                    orderedTypes.put(fieldName, field.getType().toString());
                }
            });
            var output = ResponseGenerator.generate(path, domainPackage, name, orderedTypes, relations, queries.metadata());
            response = Optional.of(new ResponseGenerator.Output(output.relativePath(),
                    header.forOutput(path.resolveSibling(name + "Response.txt")) + output.source(), output.methods()));
        }
        var implementation = serviceImpl ? Optional.of(ServiceImplGenerator.generate(path, domainPackage, name, idName,
                fieldTypes, relations, parsed.imports(), queries.metadata(), singleResult, queries.methods())) : Optional.<ServiceImplGenerator.Output>empty();
        implementation = implementation.map(output -> new ServiceImplGenerator.Output(output.relativePath(),
                header.forOutput(path.resolveSibling(name + "ServiceImpl.txt")) + output.source(), output.methods()));
        return new GeneratedRepository(relativePath, source, queries.warnings(), domainPackage,
                parsed.declarationLine(), ServiceGenerator.truth(queries.metadata().path("SHARED_SERVICE")),
                queries.methods().stream().map(RepositoryQueries.QueryMethod::explanation).toList(), service, response, implementation);
    }

    private static Map<String, VariableTree> inheritedFields(Path path, ParsedClass entity, boolean sortFields,
                                                            java.util.Set<Path> inheritedSources) throws IOException {
        var fields = new LinkedHashMap<String, VariableTree>();
        var visited = new HashSet<String>();
        for (ParsedClass current = entity; current != null; ) {
            ClassTree type = current.tree();
            if (!visited.add(type.getSimpleName().toString())) {
                throw new IllegalArgumentException("Cyclic class hierarchy: " + path);
            }
            var members = type.getMembers().stream().filter(VariableTree.class::isInstance)
                    .map(VariableTree.class::cast);
            if (sortFields) {
                members = members.sorted(Comparator.comparing(field -> field.getName().toString()));
            }
            members.forEach(field -> fields.putIfAbsent(field.getName().toString(), field));
            if (type.getExtendsClause() == null) {
                break;
            }
            String parentName = type.getExtendsClause().toString();
            if (!javax.lang.model.SourceVersion.isIdentifier(parentName)) {
                throw new UnsupportedOperationException("Expected a simple superclass name: " + path);
            }
            Path parentSource = path.resolveSibling(parentName + ".java");
            if (!Files.isRegularFile(parentSource)) {
                throw new UnsupportedOperationException("Superclass source must be beside the entity: " + parentSource);
            }
            current = parseClass(parentSource);
            inheritedSources.add(parentSource);
            if (!entity.packageName().equals(current.packageName())) {
                throw new UnsupportedOperationException("Superclass package must match the entity: " + parentSource);
            }
        }
        return fields;
    }
}
