package jp.kurashina.jomon;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class RepositoryRenderer {
    private static final Map<String, String> IMPORT_RULES = Map.ofEntries(
            Map.entry("Collection<.*> ", "java.util.Collection"),
            Map.entry("List<.*> ", "java.util.List"),
            Map.entry("Optional<.*> ", "java.util.Optional"),
            Map.entry("Page<.*> ", "org.springframework.data.domain.Page"),
            Map.entry("Pageable pageable", "org.springframework.data.domain.Pageable"),
            Map.entry("Sort sort", "org.springframework.data.domain.Sort"),
            Map.entry("LocalDateTime", "java.time.LocalDateTime"),
            Map.entry("LocalDate", "java.time.LocalDate"),
            Map.entry("YearMonth", "java.time.YearMonth"),
            Map.entry("@EntityGraph", "org.springframework.data.jpa.repository.EntityGraph"),
            Map.entry("@Query", "org.springframework.data.jpa.repository.Query"));

    private RepositoryRenderer() {
    }

    static String render(String domainPackage, String entity, String idType, String insertion,
                         List<String> methods, List<String> entityImports) {
        if (!domainPackage.endsWith(".domain")) {
            throw new IllegalArgumentException("Expected a package ending in .domain: " + domainPackage);
        }
        String repositoryPackage = domainPackage.substring(0, domainPackage.length() - ".domain".length())
                + ".repository";
        var imports = new TreeSet<>(List.of(domainPackage + "." + entity,
                "org.springframework.data.jpa.repository.JpaRepository", "org.springframework.stereotype.Repository"));
        var javaImports = new TreeSet<String>();
        var lines = (insertion + "\n" + String.join("\n", methods)).lines()
                .filter(line -> !line.contains("/*")).toList();
        IMPORT_RULES.forEach((regex, qualifiedName) -> {
            Pattern pattern = Pattern.compile(regex);
            if (lines.stream().anyMatch(line -> pattern.matcher(line).find())) {
                (qualifiedName.startsWith("java.") ? javaImports : imports).add(qualifiedName);
            }
        });
        var signatures = methods.stream().flatMap(String::lines)
                .filter(line -> line.endsWith(");") && !line.stripLeading().startsWith("@")).toList();
        for (String imported : entityImports) {
            if (!imported.startsWith("java.") || imported.endsWith(".*")) {
                continue;
            }
            String type = imported.substring(imported.lastIndexOf('.') + 1);
            Pattern reference = Pattern.compile("(?<![\\w$.])" + Pattern.quote(type) + "(?=[<\\[>\\s])");
            if (signatures.stream().anyMatch(signature -> reference.matcher(signature).find())) {
                javaImports.add(imported);
            }
        }

        var output = new StringBuilder()
                .append("package ").append(repositoryPackage).append(";\n\n");
        imports.forEach(name -> output.append("import ").append(name).append(";\n"));
        if (!javaImports.isEmpty()) {
            output.append('\n');
            javaImports.forEach(name -> output.append("import ").append(name).append(";\n"));
        }
        output.append("\n\n@Repository\npublic interface ").append(entity)
                .append("Repository extends JpaRepository<").append(entity).append(", ")
                .append(idType).append("> {\n");
        if (!insertion.isEmpty()) {
            output.append('\n');
            for (String line : insertion.split("\\R", -1)) {
                output.append("    ").append(line).append('\n');
            }
            output.append(methods.isEmpty() ? "\n\n\n" : "\n");
        }
        if (!methods.isEmpty()) {
            output.append('\n');
            methods.forEach(method -> output.append(method).append('\n'));
        }
        return output.append("}\n").toString();
    }
}
