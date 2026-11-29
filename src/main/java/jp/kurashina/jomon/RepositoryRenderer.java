package jp.kurashina.jomon;

import java.util.Map;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class RepositoryRenderer {
    private static final Map<String, String> JAVA_IMPORTS = Map.of(
            "Collection", "java.util.Collection",
            "List", "java.util.List",
            "LocalDate", "java.time.LocalDate",
            "LocalDateTime", "java.time.LocalDateTime",
            "Optional", "java.util.Optional",
            "Set", "java.util.Set",
            "UUID", "java.util.UUID");

    private RepositoryRenderer() {
    }

    static String render(String domainPackage, String entity, String idType, String insertion,
                         List<String> methods) {
        if (!domainPackage.endsWith(".domain")) {
            throw new IllegalArgumentException("Expected a package ending in .domain: " + domainPackage);
        }
        String repositoryPackage = domainPackage.substring(0, domainPackage.length() - ".domain".length())
                + ".repository";
        var javaImports = new TreeSet<String>();
        String bodyTypes = idType + "\n" + insertion + "\n" + String.join("\n", methods);
        JAVA_IMPORTS.forEach((simpleName, qualifiedName) -> {
            if (Pattern.compile("\\b" + simpleName + "\\b").matcher(bodyTypes).find()) {
                javaImports.add(qualifiedName);
            }
        });

        var output = new StringBuilder()
                .append("package ").append(repositoryPackage).append(";\n\n")
                .append("import ").append(domainPackage).append('.').append(entity).append(";\n");
        String methodBody = String.join("\n", methods);
        if (methodBody.contains("Page<")) {
            output.append("import org.springframework.data.domain.Page;\n")
                    .append("import org.springframework.data.domain.Pageable;\n");
        }
        if (methodBody.contains("Sort sort")) {
            output.append("import org.springframework.data.domain.Sort;\n");
        }
        if (methodBody.contains("@EntityGraph(")) {
            output.append("import org.springframework.data.jpa.repository.EntityGraph;\n");
        }
        output.append("import org.springframework.data.jpa.repository.JpaRepository;\n");
        if (methodBody.contains("@Query(")) {
            output.append("import org.springframework.data.jpa.repository.Query;\n");
        }
        output.append("import org.springframework.stereotype.Repository;\n");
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
