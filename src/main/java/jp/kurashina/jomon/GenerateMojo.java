package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/** Generates selected layers for a directory of entity sources. */
@Mojo(name = "generate")
public final class GenerateMojo extends GenerationMojo {
    /** Compare existing output against the input without writing files. */
    @Parameter(property = "jomon.check", defaultValue = "false")
    private boolean check;

    @Override
    public void execute() throws MojoExecutionException {
        try {
            var plan = plan(null);
            Path output = plan.output();
            validateOutputPaths(output, plan.files().keySet());
            if (check) {
                checkOutput(output, plan.files(), plan.layers());
                return;
            }
            for (var entry : plan.files().entrySet()) {
                Path destination = entry.getKey();
                Files.createDirectories(destination.getParent());
                if (!Files.exists(destination) || !Files.readString(destination).equals(entry.getValue())) {
                    Files.writeString(destination, entry.getValue());
                }
            }
            project.addCompileSourceRoot(output.toString());
            getLog().info("Generated " + plan.files().size() + " Java files in " + output);
        } catch (IOException | IllegalArgumentException | IllegalStateException | UnsupportedOperationException failure) {
            throw new MojoExecutionException("Jomon generation failed: " + failure.getMessage(), failure);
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
