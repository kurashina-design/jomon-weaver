package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;

enum SingleResult {
    ENTITY, OPTIONAL;

    static SingleResult parse(String value) {
        return switch (value == null ? "entity" : value.strip()) {
            case "entity" -> ENTITY;
            case "optional" -> OPTIONAL;
            default -> throw new IllegalArgumentException("Invalid <singleResult> value '" + value
                    + "'. Accepted values: entity, optional.");
        };
    }

    record Decision(SingleResult result, boolean local) {
        String source() {
            return local ? "local" : "global";
        }
    }

    Decision resolve(JsonNode instruction) {
        var override = instruction.path("optional");
        return override.isBoolean() ? new Decision(override.booleanValue() ? OPTIONAL : ENTITY, true)
                : new Decision(this, false);
    }

    String repositoryType(String entity) {
        return this == OPTIONAL ? "Optional<" + entity + ">" : entity;
    }

    String unwrap(String expression) {
        return this == OPTIONAL ? expression + ".orElse(null)" : expression;
    }
}
