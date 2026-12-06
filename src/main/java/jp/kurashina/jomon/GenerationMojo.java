package jp.kurashina.jomon;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

public abstract class GenerationMojo extends AbstractMojo {
    /** Directory containing entity Java files and optional Repository insertions. */
    @Parameter(property = "jomon.entities", required = true)
    private File entityDirectory;

    /** Dedicated output directory for generated sources. */
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jomon", readonly = true)
    private File outputDirectory;

    /** Generate opt-in derived Repository queries. */
    @Parameter(property = "jomon.extendedQueries", defaultValue = "false")
    private boolean extendedQueries;

    /** Layers to generate. Omitting this parameter selects all layers. */
    @Parameter(property = "jomon.layers")
    private String[] layers;

    /** Repository return type for single-result queries. */
    @Parameter(property = "jomon.singleResult", defaultValue = "entity")
    private String singleResult;

    @Parameter(defaultValue = "${session}", readonly = true, required = true)
    private MavenSession session;

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    MavenProject project;


    record EntityPlan(Path source, RepositoryGenerator.GeneratedRepository repository) {}

    record Plan(Path input, Path output, Set<GenerationLayer> layers, SingleResult singleResult,
                boolean extendedQueries, List<EntityPlan> entities, LinkedHashMap<Path, String> files) {}

    final Plan plan(String entityFilter) throws IOException {
        if (entityDirectory == null || outputDirectory == null) {
            throw new IllegalArgumentException("Configure jomon.entities and run the goal in a Maven project");
        }
        Path input = entityDirectory.toPath().toRealPath();
        Path configuredOutput = outputDirectory.toPath().toAbsolutePath();
        Path output = canonicalPath(configuredOutput);
        requireSeparate(input, output, "Input and output directories must be separate");
        if (Files.isSymbolicLink(configuredOutput)) {
            throw new IOException("Output directory is a symbolic link: " + configuredOutput);
        }

        var properties = session.getUserProperties();
        String override = properties.getProperty("jomon.layers");
        var selected = GenerationLayer.parse(override == null ? layers : new String[]{override});
        var result = SingleResult.parse(properties.getProperty("jomon.singleResult", singleResult));
        boolean needsHandwrittenSources = selected.stream()
                .flatMap(layer -> layer.dependencies().stream()).anyMatch(layer -> !selected.contains(layer));
        var projectSources = needsHandwrittenSources ? new ProjectSources(project.getCompileSourceRoots(), output) : null;
        var planned = new LinkedHashMap<Path, String>();
        var entities = new ArrayList<EntityPlan>();
        try (var entries = Files.list(input)) {
            for (Path source : entries.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java"))
                    .filter(path -> entityFilter == null || path.getFileName().toString().equals(entityFilter + ".java"))
                    .sorted().toList()) {
                var plan = RepositoryGenerator.plan(source, extendedQueries, selected.contains(GenerationLayer.SERVICE),
                        selected.contains(GenerationLayer.RESPONSE), selected.contains(GenerationLayer.SERVICE_IMPL), result);
                if (plan.isEmpty()) continue;
                var repository = plan.get();
                repository.warnings().forEach(warning -> getLog().warn(warning));
                if (projectSources != null) validateDependencies(source, repository, selected, projectSources);
                entities.add(new EntityPlan(source, repository));
                if (selected.contains(GenerationLayer.REPOSITORY)) {
                    addOutput(planned, output.resolve(repository.relativePath()), repository.source());
                }
                repository.service().ifPresent(service ->
                        addOutput(planned, output.resolve(service.relativePath()), service.source()));
                repository.response().ifPresent(response ->
                        addOutput(planned, output.resolve(response.relativePath()), response.source()));
                repository.serviceImpl().ifPresent(implementation ->
                        addOutput(planned, output.resolve(implementation.relativePath()), implementation.source()));
            }
        }
        if (planned.isEmpty()) {
            throw new IllegalArgumentException(entityFilter == null ? "No Java entity sources in " + input
                    : "No generated Entity named '" + entityFilter + "' in " + input);
        }
        SupportGenerator.addToPlan(planned, output);
        return new Plan(input, output, selected, result, extendedQueries, List.copyOf(entities), planned);
    }

    private static void addOutput(LinkedHashMap<Path, String> planned, Path path, String source) {
        if (planned.putIfAbsent(path, source) != null) {
            throw new IllegalArgumentException("Duplicate generated output: " + path);
        }
    }

    static Path canonicalPath(Path path) throws IOException {
        // A clean build may have none of the output directories yet.
        Path absolute = path.toAbsolutePath();
        Path ancestor = absolute;
        while (!Files.exists(ancestor, LinkOption.NOFOLLOW_LINKS)) ancestor = ancestor.getParent();
        return ancestor.toRealPath().resolve(ancestor.relativize(absolute)).normalize();
    }

    static void requireSeparate(Path first, Path second, String message) {
        if (first.startsWith(second) || second.startsWith(first)) {
            throw new IllegalArgumentException(message);
        }
    }

    private static void validateDependencies(Path source, RepositoryGenerator.GeneratedRepository repository,
                                             Set<GenerationLayer> selected, ProjectSources projectSources) throws IOException {
        String filename = source.getFileName().toString();
        String entity = filename.substring(0, filename.length() - ".java".length());
        String domain = repository.domainPackage();
        for (GenerationLayer layer : selected) {
            for (GenerationLayer dependency : layer.dependencies()) {
                if (selected.contains(dependency)) continue;
                String type = switch (dependency) {
                    case REPOSITORY -> domain.replace("domain", "repository") + "." + entity + "Repository";
                    case SERVICE -> domain.replace("domain", "service") + "." + entity
                            + (repository.sharedService() ? "SharedService" : "Service");
                    case RESPONSE -> (layer == GenerationLayer.SERVICE
                            ? domain.substring(0, domain.length() - ".domain".length()) + ".resource"
                            : domain.replace("domain", "resource")) + "." + entity + "Response";
                    default -> throw new IllegalStateException("Unexpected dependency " + dependency);
                };
                if (!projectSources.declares(type)) {
                    throw new IllegalArgumentException(source + ":" + repository.declarationLine()
                            + ": Entity '" + entity + "' layer '" + layer.option() + "' requires '" + type
                            + "'. Add '" + dependency.option() + "' to <layers> or provide a hand-written '"
                            + type + "' in the project sources.");
                }
            }
        }
    }

    static void validateOutputPaths(Path output, Iterable<Path> destinations) throws IOException {
        for (Path ancestor = output; ancestor != null; ancestor = ancestor.getParent()) {
            if (Files.exists(ancestor, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isDirectory(ancestor, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Output directory or ancestor is not a real directory: " + ancestor);
            }
        }
        for (Path destination : destinations) {
            if (Files.exists(destination, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isRegularFile(destination, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Output file is not a regular file: " + destination);
            }
            for (Path parent = destination.getParent(); !parent.equals(output); parent = parent.getParent()) {
                if (Files.exists(parent, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Output path is not a real directory: " + parent);
                }
            }
        }
    }

}
