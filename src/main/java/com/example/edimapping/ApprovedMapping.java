package com.example.edimapping;

public record ApprovedMapping(
        String targetField,
        String targetPath,
        String sourceField,
        String sourcePath,
        String transformation,
        String required,
        String defaultValue,
        int confidence
) {
    public ApprovedMapping {
        if (targetField == null) targetField = targetPath;
        if (sourceField == null) sourceField = sourcePath;
        if (required == null) required = "N";
        if (transformation == null) transformation = "direct";
    }
}
