package jp.kurashina.jomon;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/** Generates Repository interfaces for a directory of entity sources. */
@Mojo(name = "generate")
public final class GenerateMojo extends AbstractMojo {
    /** Directory containing entity Java files and optional Repository insertions. */
    @Parameter(property = "jomon.entities", required = true)
    private File entityDirectory;

    /** Dedicated output directory for generated repositories. */
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jomon", readonly = true)
    private File outputDirectory;

    /** Compare existing output against the input without writing files. */
    @Parameter(property = "jomon.check", defaultValue = "false")
    private boolean check;

    /** Generate opt-in derived Repository queries. */
    @Parameter(property = "jomon.extendedQueries", defaultValue = "false")
    private boolean extendedQueries;

    /** Also generate Service interfaces. */
    @Parameter(property = "jomon.services", defaultValue = "false")
    private boolean services;

    /** Also generate Response classes. */
    @Parameter(property = "jomon.responses", defaultValue = "false")
    private boolean responses;

    /** Also generate Service implementation classes. */
    @Parameter(property = "jomon.serviceImpl", defaultValue = "false")
    private boolean serviceImpl;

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
            generate(input, output);
        } catch (IOException | IllegalArgumentException | IllegalStateException | UnsupportedOperationException failure) {
            throw new MojoExecutionException("Repository generation failed: " + failure.getMessage(), failure);
        }
    }

    private void generate(Path input, Path output) throws IOException {
        input = input.toRealPath();
        if (input.startsWith(output) || output.startsWith(input)) {
            throw new IllegalArgumentException("Input and output directories must be separate");
        }
        var planned = new LinkedHashMap<Path, String>();
        try (var entries = Files.list(input)) {
            for (Path source : entries.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java")).sorted().toList()) {
                var plan = RepositoryGenerator.plan(source, extendedQueries, services, responses, serviceImpl);
                if (plan.isEmpty()) {
                    continue;
                }
                var repository = plan.get();
                repository.warnings().forEach(warning -> getLog().warn(warning));
                Path destination = output.resolve(repository.relativePath());
                if (planned.putIfAbsent(destination, repository.source()) != null) {
                    throw new IllegalArgumentException("Duplicate repository output: " + destination);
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
            checkOutput(output, planned);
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

    private void checkOutput(Path output, LinkedHashMap<Path, String> planned) throws IOException {
        var differences = new java.util.ArrayList<String>();
        for (var entry : planned.entrySet()) {
            Path path = entry.getKey();
            if (!Files.exists(path)) {
                differences.add("missing: " + output.relativize(path));
            } else if (!Files.readString(path).equals(entry.getValue())) {
                differences.add("changed: " + output.relativize(path));
            }
        }
        if (Files.isDirectory(output)) {
            try (var paths = Files.walk(output)) {
                paths.filter(path -> path.getFileName().toString().endsWith(".java"))
                        .filter(path -> !planned.containsKey(path)).sorted()
                        .forEach(path -> differences.add("unexpected: " + output.relativize(path)));
            }
        }
        if (!differences.isEmpty()) {
            throw new IllegalArgumentException("Generated Java files differ:\n" + String.join("\n", differences));
        }
        getLog().info("Verified " + planned.size() + " Java files in " + output);
    }
}
