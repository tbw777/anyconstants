package org.anyconstants.generator;

enum FieldType {
    STRING("String"),
    CHAR("char"),
    BOOLEAN("boolean"),
    BYTE("byte"),
    SHORT("short"),
    INT("int"),
    LONG("long"),
    FLOAT("float"),
    DOUBLE("double");

    private final String javaName;

    FieldType(String javaName) {
        this.javaName = javaName;
    }

    String javaName() {
        return javaName;
    }

    boolean isInteger() {
        return this == BYTE || this == SHORT || this == INT || this == LONG;
    }

    static FieldType parse(String raw) {
        for (FieldType type : values()) {
            if (type.javaName.equals(raw)) {
                return type;
            }
        }
        throw new GeneratorException("Unsupported type '" + raw + "'.");
    }
}
