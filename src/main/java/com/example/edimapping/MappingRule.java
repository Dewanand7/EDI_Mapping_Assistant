package com.example.edimapping;

public record MappingRule(
        String sourceElement,
        String targetPath,
        String transformation,
        boolean required,
        String defaultValue
) {
}
