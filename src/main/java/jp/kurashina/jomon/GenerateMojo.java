package jp.kurashina.jomon;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/** Generates selected layers for a directory of entity sources. */
@Mojo(name = "generate")
public final class GenerateMojo extends AbstractMojo {
    /** Directory containing entity Java files and optional Repository insertions. */
    @Parameter(property = "jomon.entities", required = true)
    private File entityDirectory;

    /** Dedicated output directory for generated sources. */
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jomon", readonly = true)
    private File outputDirectory;

    /** Compare existing output against the input without writing files. */
    @Parameter(property = "jomon.check", defaultValue = "false")
    private boolean check;

    /** Generate opt-in derived Repository queries. */
    @Parameter(property = "jomon.extendedQueries", defaultValue = "false")
    private boolean extendedQueries;

    /** Layers to generate. Omitting this parameter selects all layers. */
    @Parameter(property = "jomon.layers")
    private String[] layers;

    @Parameter(defaultValue = "${session}", readonly = true, required = true)
    private MavenSession session;

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    @Override
    public void execute() throws MojoExecutionException {
        if (entityDirectory == null || outputDirectory == null) {
            throw new MojoExecutionException("Configure jomon.entities and run the goal in a Maven project");
        }
        Path input = entityDirectory.toPath().toAbsolutePath().normalize();
        Path output = outputDirectory.toPath().toAbsolutePath().normalize();
        try {
            String override = session.getUserProperties().getProperty("jomon.layers");
            generate(input, output, GenerationLayer.parse(override == null ? layers : new String[]{override}));
        } catch (IOException | IllegalArgumentException | IllegalStateException | UnsupportedOperationException failure) {
            throw new MojoExecutionException("Jomon generation failed: " + failure.getMessage(), failure);
        }
    }

    private void generate(Path input, Path output, Set<GenerationLayer> selected) throws IOException {
        input = input.toRealPath();
        if (input.startsWith(output) || output.startsWith(input)) {
            throw new IllegalArgumentException("Input and output directories must be separate");
        }
        boolean needsHandwrittenSources = selected.stream()
                .flatMap(layer -> layer.dependencies().stream()).anyMatch(layer -> !selected.contains(layer));
        var projectSources = needsHandwrittenSources ? new ProjectSources(project.getCompileSourceRoots(), output) : null;
        var planned = new LinkedHashMap<Path, String>();
        try (var entries = Files.list(input)) {
            for (Path source : entries.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java")).sorted().toList()) {
                var plan = RepositoryGenerator.plan(source, extendedQueries, selected.contains(GenerationLayer.SERVICE),
                        selected.contains(GenerationLayer.RESPONSE), selected.contains(GenerationLayer.SERVICE_IMPL));
                if (plan.isEmpty()) {
                    continue;
                }
                var repository = plan.get();
                repository.warnings().forEach(warning -> getLog().warn(warning));
                if (projectSources != null) {
                    validateDependencies(source, repository, selected, projectSources);
                }
                if (selected.contains(GenerationLayer.REPOSITORY)) {
                    Path destination = output.resolve(repository.relativePath());
                    if (planned.putIfAbsent(destination, repository.source()) != null) {
                        throw new IllegalArgumentException("Duplicate repository output: " + destination);
                    }
                }
                if (repository.service().isPresent()) {
                    var service = repository.service().orElseThrow();
                    if (planned.putIfAbsent(output.resolve(service.relativePath()), service.source()) != null) {
                        throw new IllegalArgumentException("Duplicate service output: " + service.relativePath());
                    }
                }
                if (repository.response().isPresent()) {
                    var response = repository.response().orElseThrow();
                    if (planned.putIfAbsent(output.resolve(response.relativePath()), response.source()) != null) {
                        throw new IllegalArgumentException("Duplicate response output: " + response.relativePath());
                    }
                }
                if (repository.serviceImpl().isPresent()) {
                    var implementation = repository.serviceImpl().orElseThrow();
                    if (planned.putIfAbsent(output.resolve(implementation.relativePath()), implementation.source()) != null) {
                        throw new IllegalArgumentException("Duplicate Service implementation: " + implementation.relativePath());
                    }
                }
            }
        }
        if (planned.isEmpty()) {
            throw new IllegalArgumentException("No Java entity sources in " + input);
        }
        SupportGenerator.addToPlan(planned, output);
        validateOutputPaths(output, planned.keySet());
        if (check) {
            checkOutput(output, planned, selected);
            return;
        }
        for (var entry : planned.entrySet()) {
            Path destination = entry.getKey();
            Files.createDirectories(destination.getParent());
            if (!Files.exists(destination) || !Files.readString(destination).equals(entry.getValue())) {
                Files.writeString(destination, entry.getValue());
            }
        }
        project.addCompileSourceRoot(output.toString());
        getLog().info("Generated " + planned.size() + " Java files in " + output);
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

    private static void validateOutputPaths(Path output, Iterable<Path> destinations) throws IOException {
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

    private void checkOutput(Path output, LinkedHashMap<Path, String> planned, Set<GenerationLayer> selected) throws IOException {
        var differences = new ArrayList<String>();
        for (var entry : planned.entrySet()) {
            Path path = entry.getKey();
            if (!Files.exists(path)) {
                differences.add("missing: " + output.relativize(path));
            } else if (!Files.readString(path).equals(entry.getValue())) {
                differences.add("changed: " + output.relativize(path));
            }
        }
        var supportDirectories = planned.keySet().stream().map(Path::getParent)
                .filter(path -> path.getFileName().toString().equals("support")).collect(Collectors.toSet());
        if (Files.isDirectory(output)) {
            try (var paths = Files.walk(output)) {
                paths.filter(path -> path.getFileName().toString().endsWith(".java"))
                        .filter(path -> !planned.containsKey(path))
                        .filter(path -> isCheckedOutput(output.relativize(path), selected,
                                supportDirectories.contains(path.getParent())))
                        .sorted()
                        .forEach(path -> differences.add("unexpected: " + output.relativize(path)));
            }
        }
        if (!differences.isEmpty()) {
            throw new IllegalArgumentException("Generated Java files differ:\n" + String.join("\n", differences));
        }
        getLog().info("Verified " + planned.size() + " Java files in " + output);
    }

    private static boolean isCheckedOutput(Path relative, Set<GenerationLayer> selected, boolean hasPlannedSupport) {
        if (selected.size() == GenerationLayer.values().length) return true;
        GenerationLayer layer = GenerationLayer.ofOutput(relative);
        if (layer != null) return selected.contains(layer);
        if (relative.getParent() != null && relative.getParent().getFileName().toString().equals("support")) {
            String file = relative.getFileName().toString();
            String name = file.substring(0, file.length() - ".java".length());
            return hasPlannedSupport && !SupportGenerator.hasTemplate(name);
        }
        return false;
    }
}
