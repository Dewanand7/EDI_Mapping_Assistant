package com.example.edimapping;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TargetOutputGenerator {
    public String generate(DataFormat targetFormat, List<ApprovedMapping> mappings, Map<String, String> resolvedValues) {
        Map<String, String> targetValues = new LinkedHashMap<>();
        for (ApprovedMapping mapping : mappings) {
            String value = resolvedValues.getOrDefault(mapping.targetPath(), mapping.defaultValue());
            if ((value == null || value.isBlank()) && mapping.required()) {
                throw new IllegalArgumentException("Missing required mapping target: " + mapping.targetPath());
            }
            targetValues.put(mapping.targetPath(), value == null ? "" : value);
        }

        return switch (targetFormat) {
            case XML -> toXml(targetValues);
            case JSON -> JsonWriter.toJson(nestedMap(targetValues));
            case EDI -> toEdi(targetValues);
            case CSV -> toCsv(targetValues);
            case DFF -> toDelimitedFlatFile(targetValues);
            case PFF -> toPositionalFlatFile(targetValues);
            case UNKNOWN -> JsonWriter.toJson(nestedMap(targetValues));
        };
    }

    private String toXml(Map<String, String> values) {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<Output>\n  <Record>\n");
        values.forEach((path, value) -> {
            String element = leafName(path);
            xml.append("    <").append(element);
            if (value.isBlank()) {
                xml.append("/>\n");
            } else {
                xml.append(">")
                        .append(escapeXml(value))
                        .append("</")
                        .append(element)
                        .append(">\n");
            }
        });
        xml.append("  </Record>\n</Output>\n");
        return xml.toString();
    }

    private Map<String, Object> nestedMap(Map<String, String> values) {
        Map<String, Object> root = new LinkedHashMap<>();
        values.forEach((path, value) -> {
            String[] parts = path.replace("[].", ".").split("\\.");
            Map<String, Object> current = root;
            for (int i = 0; i < parts.length - 1; i++) {
                Object nested = current.computeIfAbsent(parts[i], key -> new LinkedHashMap<String, Object>());
                @SuppressWarnings("unchecked")
                Map<String, Object> castNested = (Map<String, Object>) nested;
                current = castNested;
            }
            current.put(parts[parts.length - 1], value);
        });
        return root;
    }

    private String toEdi(Map<String, String> values) {
        return "MAP*" + String.join("*", values.values().stream().map(this::ediSafe).toList()) + "~";
    }

    private String toCsv(Map<String, String> values) {
        String headers = String.join(",", values.keySet().stream().map(this::csv).toList());
        String row = String.join(",", values.values().stream().map(this::csv).toList());
        return headers + "\n" + row + "\n";
    }

    private String toDelimitedFlatFile(Map<String, String> values) {
        StringBuilder output = new StringBuilder();
        values.forEach((path, value) -> output.append(path).append("|").append(value).append("\n"));
        return output.toString();
    }

    private String toPositionalFlatFile(Map<String, String> values) {
        StringBuilder output = new StringBuilder();
        values.values().forEach(value -> output.append(value == null ? "          " : value).append("          "));
        return output.toString().stripTrailing() + "\n";
    }

    private String leafName(String path) {
        String[] parts = path.split("[.@\\[\\]]+");
        return parts.length == 0 ? "field" : parts[parts.length - 1].replaceAll("[^A-Za-z0-9_-]", "");
    }

    private String escapeXml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String ediSafe(String value) {
        return value == null ? "" : value.replace("*", " ").replace("~", " ");
    }

    private String csv(String value) {
        return "\"" + (value == null ? "" : value.replace("\"", "\"\"")) + "\"";
    }
}
