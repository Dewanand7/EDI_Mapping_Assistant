package com.example.edimapping;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TransformationEngine {
    private static final DateTimeFormatter X12_DATE = DateTimeFormatter.ofPattern("MMddyyyy");
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter ISO_DATETIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final Pattern DATE_PATTERN_MMDDYYYY = Pattern.compile("^\\d{8}$");
    private static final Pattern DATE_PATTERN_YYYYMMDD = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern CONCATENATION_PATTERN = Pattern.compile("concat\\((.+)\\)");
    private static final Pattern HARDCODED_PATTERN = Pattern.compile("hardcode\\s+\"(.+)\"");
    private static final Pattern CONDITIONAL_PATTERN = Pattern.compile("if\\s+(.+?)\\s+then\\s+(.+?)(?:\\s+else\\s+(.+))?");

    /**
     * Transform data from one format to another based on mappings
     */
    public Object transform(Object sourceData, List<ApprovedMapping> mappings, String targetFormat) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, String> valueMap = extractValues(sourceData);
        
        for (ApprovedMapping mapping : mappings) {
            String sourceValue = valueMap.get(mapping.sourcePath());
            Object transformedValue = applyTransformation(sourceValue, mapping);
            setNestedValue(result, mapping.targetField(), transformedValue);
        }
        
        return result;
    }

    /**
     * Transform X12 EDI document (legacy support)
     */
    public Map<String, Object> transform(X12Document document, List<MappingRule> rules) {
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> invoice = new LinkedHashMap<>();
        root.put("invoice", invoice);

        for (MappingRule rule : rules) {
            if (rule.targetPath().contains("[]")) {
                continue;
            }

            Object value = applyRule(document.firstValue(rule.sourceElement()).orElse(""), rule);
            put(invoice, rule.targetPath().replace("invoice.", ""), value);
        }

        List<Map<String, Object>> lines = buildLines(document, rules);
        invoice.put("lines", lines);

        return root;
    }

    /**
     * Extract values from source data (supports Map, List, String)
     */
    private Map<String, String> extractValues(Object sourceData) {
        Map<String, String> values = new HashMap<>();
        
        if (sourceData instanceof Map) {
            flattenMap((Map<?, ?>) sourceData, "", values);
        } else if (sourceData instanceof List) {
            List<?> list = (List<?>) sourceData;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) instanceof Map) {
                    flattenMap((Map<?, ?>) list.get(i), "[" + i + "]", values);
                }
            }
        }
        
        return values;
    }

    private void flattenMap(Map<?, ?> map, String prefix, Map<String, String> values) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = prefix.isEmpty() ? entry.getKey().toString() : prefix + "." + entry.getKey();
            Object value = entry.getValue();
            
            if (value instanceof Map) {
                flattenMap((Map<?, ?>) value, key, values);
            } else if (value instanceof List) {
                // Handle lists if needed
            } else {
                values.put(key, value != null ? value.toString() : "");
            }
        }
    }

    /**
     * Apply transformation based on mapping rule
     */
    private Object applyTransformation(String sourceValue, ApprovedMapping mapping) {
        String transformation = mapping.transformation();
        String value = sourceValue == null || sourceValue.isBlank() ? mapping.defaultValue() : sourceValue;
        
        if (transformation == null || transformation.isBlank()) {
            return value;
        }

        // Hardcoded value
        Matcher hardcodeMatcher = HARDCODED_PATTERN.matcher(transformation);
        if (hardcodeMatcher.find()) {
            return hardcodeMatcher.group(1);
        }

        // Direct mapping
        if (transformation.equalsIgnoreCase("direct") || transformation.equalsIgnoreCase("direct field mapping")) {
            return value;
        }

        // Concatenation
        Matcher concatMatcher = CONCATENATION_PATTERN.matcher(transformation);
        if (concatMatcher.find()) {
            return concatMatcher.group(1).replace("{value}", value);
        }

        // Date formatting
        if (transformation.contains("mmddyyyy") || transformation.contains("MMDDYYYY")) {
            return formatDate(value, "MMDDYYYY", transformation);
        }
        if (transformation.contains("yyyymmdd") || transformation.contains("YYYYMMDD")) {
            return formatDate(value, "YYYYMMDD", transformation);
        }
        if (transformation.toLowerCase().contains("iso_date")) {
            return formatDate(value, "ISO", transformation);
        }
        if (transformation.toLowerCase().contains("utc") || transformation.toLowerCase().contains("timestamp")) {
            return formatUtcTimestamp(value);
        }

        // Numeric conversion
        if (transformation.toLowerCase().contains("numeric") || transformation.toLowerCase().contains("number")) {
            try {
                if (transformation.toLowerCase().contains("decimal")) {
                    return new BigDecimal(value);
                }
                return Long.parseLong(value);
            } catch (Exception e) {
                return value;
            }
        }

        // Text normalization
        if (transformation.toLowerCase().contains("uppercase")) {
            return value != null ? value.toUpperCase() : value;
        }
        if (transformation.toLowerCase().contains("lowercase")) {
            return value != null ? value.toLowerCase() : value;
        }
        if (transformation.toLowerCase().contains("trim")) {
            return value != null ? value.trim() : value;
        }

        // Conditional logic
        Matcher conditionalMatcher = CONDITIONAL_PATTERN.matcher(transformation);
        if (conditionalMatcher.find()) {
            return evaluateConditional(value, conditionalMatcher);
        }

        // Default: return original value
        return value;
    }

    /**
     * Format date from one pattern to another
     */
    private String formatDate(String value, String sourceFormat, String transformation) {
        if (value == null || value.isBlank()) return value;

        try {
            LocalDate date = null;

            if ("MMDDYYYY".equals(sourceFormat)) {
                date = LocalDate.parse(value, X12_DATE);
            } else if ("YYYYMMDD".equals(sourceFormat)) {
                date = LocalDate.parse(value, DateTimeFormatter.ofPattern("yyyyMMdd"));
            } else if ("ISO".equals(sourceFormat)) {
                date = LocalDate.parse(value, ISO_DATE);
            }

            if (date != null) {
                if (transformation.toLowerCase().contains("mmddyyyy")) {
                    return date.format(X12_DATE);
                } else if (transformation.toLowerCase().contains("yyyymmdd")) {
                    return date.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
                } else if (transformation.toLowerCase().contains("iso") || transformation.toLowerCase().contains("yyyy-mm-dd")) {
                    return date.format(ISO_DATE);
                }
                return date.toString();
            }
        } catch (Exception e) {
            // Return original value on parse error
        }
        return value;
    }

    /**
     * Format as UTC timestamp
     */
    private String formatUtcTimestamp(String value) {
        if (value == null || value.isBlank()) return value;

        try {
            LocalDateTime dateTime;
            if (value.length() == 8 && value.matches("\\d{8}")) {
                LocalDate date = LocalDate.parse(value, DateTimeFormatter.ofPattern("MMddyyyy"));
                dateTime = date.atStartOfDay();
            } else if (value.length() == 10 && value.contains("-")) {
                LocalDate date = LocalDate.parse(value, ISO_DATE);
                dateTime = date.atStartOfDay();
            } else {
                dateTime = LocalDateTime.parse(value, ISO_DATETIME);
            }

            Instant instant = dateTime.atZone(UTC).toInstant();
            return instant.toString();
        } catch (Exception e) {
            return value;
        }
    }

    /**
     * Evaluate conditional logic
     */
    private Object evaluateConditional(String value, Matcher matcher) {
        // Simple conditional evaluation - can be extended
        String condition = matcher.group(1);
        String thenValue = matcher.group(2);
        String elseValue = matcher.group(3);

        // Evaluate condition (simplified)
        boolean conditionMet = evaluateCondition(value, condition);
        return conditionMet ? thenValue : (elseValue != null ? elseValue : value);
    }

    private boolean evaluateCondition(String value, String condition) {
        // Simple condition evaluation
        if (condition.contains("!=null")) return value != null && !value.isBlank();
        if (condition.contains("==null")) return value == null || value.isBlank();
        if (condition.contains(">=")) {
            String[] parts = condition.split(">=");
            try {
                return Double.parseDouble(value) >= Double.parseDouble(parts[1].trim());
            } catch (Exception e) {
                return false;
            }
        }
        return true;
    }

    /**
     * Set nested value in map using dot notation
     */
    private void setNestedValue(Map<String, Object> map, String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> current = map;

        for (int i = 0; i < parts.length - 1; i++) {
            String part = parts[i];
            current.putIfAbsent(part, new LinkedHashMap<>());
            Object nested = current.get(part);
            if (nested instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) nested;
                current = nestedMap;
            }
        }

        current.put(parts[parts.length - 1], value);
    }

    private List<Map<String, Object>> buildLines(X12Document document, List<MappingRule> rules) {
        List<MappingRule> lineRules = rules.stream()
                .filter(rule -> rule.targetPath().startsWith("invoice.lines[]"))
                .toList();
        List<Map<String, Object>> lines = new ArrayList<>();

        for (X12Segment segment : document.segments("IT1")) {
            Map<String, Object> line = new LinkedHashMap<>();
            for (MappingRule rule : lineRules) {
                X12ElementRef ref = X12ElementRef.parse(rule.sourceElement());
                String rawValue = segment.element(ref.position());
                Object value = applyRule(rawValue, rule);
                String fieldName = rule.targetPath().substring("invoice.lines[].".length());
                line.put(fieldName, value);
            }
            lines.add(line);
        }

        return lines;
    }

    private Object applyRule(String rawValue, MappingRule rule) {
        String value = rawValue == null || rawValue.isBlank() ? rule.defaultValue() : rawValue;

        if (rule.required() && (value == null || value.isBlank())) {
            throw new IllegalArgumentException("Missing required EDI element " + rule.sourceElement());
        }

        return switch (rule.transformation()) {
            case "mmddyyyy_to_iso_date" -> LocalDate.parse(value, X12_DATE).toString();
            case "number" -> Integer.parseInt(value);
            case "decimal" -> new BigDecimal(value);
            default -> value;
        };
    }

    private void put(Map<String, Object> target, String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> current = target;

        for (int i = 0; i < parts.length - 1; i++) {
            String part = parts[i];
            Object nested = current.computeIfAbsent(part, key -> new LinkedHashMap<String, Object>());
            if (!(nested instanceof Map<?, ?> nestedMap)) {
                throw new IllegalArgumentException("Target path collision at " + part);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> castNested = (Map<String, Object>) nestedMap;
            current = castNested;
        }

        current.put(parts[parts.length - 1], value);
    }
}
