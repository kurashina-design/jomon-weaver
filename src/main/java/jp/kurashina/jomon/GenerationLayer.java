package jp.kurashina.jomon;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

enum GenerationLayer {
    REPOSITORY("repository"),
    SERVICE("service"),
    SERVICE_IMPL("serviceImpl"),
    RESPONSE("response");

    private final String name;

    GenerationLayer(String name) {
        this.name = name;
    }

    String option() {
        return name;
    }

    static EnumSet<GenerationLayer> parse(String[] values) {
        if (values == null || values.length == 0) {
            return EnumSet.allOf(GenerationLayer.class);
        }
        var selected = EnumSet.noneOf(GenerationLayer.class);
        for (String value : values) {
            for (String token : value.split(",", -1)) {
                String name = token.strip();
                selected.add(Arrays.stream(GenerationLayer.values()).filter(layer -> layer.name.equals(name))
                        .findFirst().orElseThrow(() -> invalid(name)));
            }
        }
        return selected;
    }

    private static IllegalArgumentException invalid(String name) {
        String names = Arrays.stream(values()).map(GenerationLayer::option).collect(Collectors.joining(", "));
        return new IllegalArgumentException("Invalid <layers> value '" + name + "'. Accepted layers: " + names + ".");
    }

    List<GenerationLayer> dependencies() {
        return switch (this) {
            case SERVICE -> List.of(RESPONSE);
            case SERVICE_IMPL -> List.of(REPOSITORY, SERVICE, RESPONSE);
            default -> List.of();
        };
    }

    static GenerationLayer ofOutput(Path relative) {
        if (relative.getParent() == null) return null;
        String directory = relative.getParent().getFileName().toString();
        return switch (directory) {
            case "repository" -> REPOSITORY;
            case "resource" -> RESPONSE;
            case "service" -> relative.getFileName().toString().endsWith("Impl.java") ? SERVICE_IMPL : SERVICE;
            default -> null;
        };
    }
}
