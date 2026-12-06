package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/** Describes the selected generation plan without writing Java output. */
@Mojo(name = "explain")
public final class ExplainMojo extends GenerationMojo {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Parameter(property = "jomon.entity")
    private String entity;

    @Parameter(defaultValue = "${project.build.directory}/jomon/explain", readonly = true)
    private File reportDirectory;

    @Override
    public void execute() throws MojoExecutionException {
        try {
            var plan = plan(entity);
            Path configured = reportDirectory.toPath();
            if (Files.isSymbolicLink(configured)) {
                throw new IOException("Explanation directory is a symbolic link: " + configured);
            }
            Path directory = canonicalPath(configured);
            requireSeparate(plan.input(), directory, "Entity input and explanation directories must be separate");
            requireSeparate(plan.output(), directory, "Java output and explanation directories must be separate");
            for (String root : project.getCompileSourceRoots()) {
                if (directory.startsWith(canonicalPath(Path.of(root)))) {
                    throw new IllegalArgumentException("The explanation directory cannot be inside a Java source root: " + root);
                }
            }
            Path json = directory.resolve("explain.json");
            Path markdown = directory.resolve("explain.md");
            validateOutputPaths(directory, List.of(json, markdown));
            var report = report(plan);
            String text = markdown(report);
            Files.createDirectories(directory);
            Files.writeString(json, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(report) + "\n");
            Files.writeString(markdown, text);
            getLog().info("\n" + text);
            getLog().info("Wrote " + markdown + " and " + json);
        } catch (IOException | IllegalArgumentException | IllegalStateException | UnsupportedOperationException failure) {
            throw new MojoExecutionException("Jomon explanation failed: " + failure.getMessage(), failure);
        }
    }

    private static JsonNode report(Plan plan) throws IOException {
        var report = JSON.createObjectNode().put("schemaVersion", 1);
        var settings = report.putObject("settings");
        var layers = settings.putArray("layers");
        plan.layers().forEach(layer -> layers.add(layer.option()));
        settings.put("singleResult", plan.singleResult().name().toLowerCase(Locale.ROOT));
        settings.put("extendedQueries", plan.extendedQueries());
        var entities = report.putArray("entities");
        for (var entry : plan.entities()) {
            var repository = entry.repository();
            String source = entry.source().getFileName().toString();
            String name = source.substring(0, source.length() - ".java".length());
            var item = entities.addObject().put("entity", repository.domainPackage() + "." + name)
                    .put("source", source);
            Path sidecar = entry.source().resolveSibling(name + ".json");
            item.put("metadataSource", Files.exists(sidecar) ? sidecar.getFileName().toString() : source);
            var outputs = item.putArray("outputs");
            if (plan.layers().contains(GenerationLayer.REPOSITORY)) {
                addOutput(outputs, GenerationLayer.REPOSITORY, repository.relativePath(), repository.methods());
            }
            if (repository.service().isPresent()) {
                var service = repository.service().get();
                addOutput(outputs, GenerationLayer.SERVICE, service.relativePath(), service.methods());
            }
            if (repository.serviceImpl().isPresent()) {
                var implementation = repository.serviceImpl().get();
                addOutput(outputs, GenerationLayer.SERVICE_IMPL, implementation.relativePath(), implementation.methods());
            }
            if (repository.response().isPresent()) {
                var response = repository.response().get();
                addOutput(outputs, GenerationLayer.RESPONSE, response.relativePath(), response.methods());
            }
        }
        return report;
    }

    private static void addOutput(ArrayNode outputs, GenerationLayer layer, Path path,
                                  List<ExplainedMethod> methods) throws IOException {
        var output = outputs.addObject().put("layer", layer.option())
                .put("path", path.toString().replace(File.separatorChar, '/'));
        var list = output.putArray("methods");
        for (var method : methods) {
            var item = list.addObject().put("signature", method.declaration());
            item.put("metadataKey", method.metadataKey());
            if (method.singleResult() != null) {
                item.put("singleResultSource", method.singleResult().source());
            }
            item.set("options", method.options());
        }
    }

    private static String markdown(JsonNode report) {
        var text = new StringBuilder("# Jomon generation plan\n\n");
        text.append("Settings: `").append(report.path("settings")).append("`\n");
        for (var entity : report.path("entities")) {
            text.append("\n## ").append(entity.path("entity").asText()).append("\n\nMetadata: `")
                    .append(entity.path("metadataSource").asText()).append("`\n");
            for (var output : entity.path("outputs")) {
                text.append("\n### ").append(output.path("layer").asText()).append("\n\n`")
                        .append(output.path("path").asText()).append("`\n\n");
                for (var method : output.path("methods")) {
                    text.append("- `").append(method.path("signature").asText()).append("` — ")
                            .append(method.path("metadataKey").isNull() ? "built-in"
                                    : "`" + method.path("metadataKey").asText() + "`");
                    if (method.has("singleResultSource")) {
                        text.append(" (single result: `").append(method.path("singleResultSource").asText()).append("`)");
                    }
                    if (!method.path("options").isEmpty()) {
                        text.append("\n  - Options: `").append(method.path("options")).append("`");
                    }
                    text.append('\n');
                }
            }
        }
        return text.toString();
    }
}
