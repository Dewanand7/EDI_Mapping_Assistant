package com.example.edimapping;

public record GexFieldDefinition(
        String recordName,
        String description,
        String fieldName,
        int length,
        String fieldType,
        String decimals,
        int recordPosition,
        int startPosition
) {
    public String qualifiedName() {
        return recordName + "_" + fieldName;
    }
}
