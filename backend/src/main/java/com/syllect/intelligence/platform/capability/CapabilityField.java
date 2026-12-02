package com.syllect.intelligence.platform.capability;

public record CapabilityField(
        String name,
        FieldType type,
        boolean required,
        String description) {

    public enum FieldType {
        STRING,
        INTEGER,
        BOOLEAN,
        OBJECT,
        ARRAY
    }
}
