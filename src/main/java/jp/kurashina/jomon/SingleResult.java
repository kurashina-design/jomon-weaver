package jp.kurashina.jomon;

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

    String repositoryType(String entity, boolean alreadyOptional) {
        return this == OPTIONAL || alreadyOptional ? "Optional<" + entity + ">" : entity;
    }

    String unwrap(String expression) {
        return this == OPTIONAL ? expression + ".orElse(null)" : expression;
    }
}
