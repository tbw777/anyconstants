package org.anyconstants.generator;

final class FieldSpec {
    final String name;
    final FieldType type;
    final String initializer;

    FieldSpec(String name, FieldType type, String initializer) {
        this.name = name;
        this.type = type;
        this.initializer = initializer;
    }
}
