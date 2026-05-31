package com.example.edimapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PositionalFlatFileParser {
    public GexDocument parse(List<String> lines, AsosMapspec mapspec) {
        Map<String, List<GexRecord>> recordsByType = new LinkedHashMap<>();

        for (String line : lines) {
            String recordName = line.length() >= 8 ? line.substring(0, 8).trim() : line.trim();
            List<GexFieldDefinition> layout = mapspec.recordLayouts().get(recordName);
            if (layout != null) {
                recordsByType
                        .computeIfAbsent(recordName, key -> new ArrayList<>())
                        .add(parseRecord(line, recordName, layout));
            }
        }

        return new GexDocument(recordsByType);
    }

    private GexRecord parseRecord(String line, String recordName, List<GexFieldDefinition> layout) {
        Map<String, String> values = new LinkedHashMap<>();
        for (GexFieldDefinition field : layout) {
            values.put(field.fieldName(), read(line, field.startPosition(), field.length()));
        }
        return new GexRecord(recordName, values);
    }

    private String read(String line, int oneBasedStart, int length) {
        if (oneBasedStart <= 0 || length <= 0 || line.isEmpty()) {
            return "";
        }

        int start = oneBasedStart - 1;
        if (start >= line.length()) {
            return "";
        }

        int end = Math.min(start + length, line.length());
        return line.substring(start, end).trim();
    }
}
