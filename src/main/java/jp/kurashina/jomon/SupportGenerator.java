package jp.kurashina.jomon;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class SupportGenerator {
    private static final Map<String, List<String>> DEPENDENCIES = Map.of(
            "AbstractEntityResponse", List.of("AbstractAuditResponse", "JomonQueryFieldsMvcConfiguration"),
            "JomonQueryFieldsMvcConfiguration", List.of("QueryFieldsArgumentResolver"),
            "QueryFieldsArgumentResolver", List.of("QueryFields"),
            "Pagination", List.of("CurrentNumberOfElementsMap"),
            "PaginationHelper", List.of("Pagination", "ResponseFieldUtils", "StringUtils"),
            "ResponseFieldUtils", List.of("ResponseField", "CollectionUtils"),
            "ResponseField", List.of("CollectionUtils"),
            "SortUtils", List.of("CollectionUtils"));
    private static final Pattern IMPORT = Pattern.compile(
            "^import ([\\w$.]+\\.support)\\.(\\w+);$", Pattern.MULTILINE);

    private SupportGenerator() {}

    static String packageFor(String domainPackage) {
        return domainPackage.substring(0, domainPackage.length() - ".domain".length()) + ".support";
    }

    static void addToPlan(Map<Path, String> planned, Path outputRoot) throws IOException {
        for (String source : List.copyOf(planned.values())) {
            var imports = IMPORT.matcher(source);
            while (imports.find()) {
                emit(planned, outputRoot, imports.group(1), imports.group(2));
            }
        }
    }

    static boolean hasTemplate(String name) {
        return SupportGenerator.class.getResource("/jomon-support/" + name + ".java.template") != null;
    }

    private static void emit(Map<Path, String> planned, Path root, String pkg, String name) throws IOException {
        Path target = root.resolve(Path.of(pkg.replace('.', '/'), name + ".java"));
        if (planned.containsKey(target)) return;
        try (var template = SupportGenerator.class.getResourceAsStream("/jomon-support/" + name + ".java.template")) {
            if (template == null) return;
            planned.put(target, GeneratedHeader.SUPPORT + new String(template.readAllBytes(), StandardCharsets.UTF_8).replace("@PACKAGE@", pkg));
        }
        for (String dependency : DEPENDENCIES.getOrDefault(name, List.of())) {
            emit(planned, root, pkg, dependency);
        }
    }
}
