package com.example.edimapping;

import java.util.Comparator;
import java.util.List;

public final class SmooksFixedLengthConfigGenerator {
    public String generate(String recordName, List<GexFieldDefinition> fields) {
        String fieldDefinition = toFieldDefinition(fields);
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <smooks-resource-list xmlns="https://www.smooks.org/xsd/smooks-2.0.xsd"
                                      xmlns:fl="https://www.smooks.org/xsd/smooks/fixed-length-1.4.xsd">
                    <fl:reader fields="%s" rootElementName="%sRecords" recordElementName="%s"/>
                </smooks-resource-list>
                """.formatted(escapeXml(fieldDefinition), recordName.toLowerCase(), recordName);
    }

    private String toFieldDefinition(List<GexFieldDefinition> fields) {
        StringBuilder builder = new StringBuilder();
        int cursor = 1;

        List<GexFieldDefinition> sortedFields = fields.stream()
                .filter(field -> field.length() > 0 && field.startPosition() > 0)
                .sorted(Comparator.comparingInt(GexFieldDefinition::startPosition))
                .toList();

        for (GexFieldDefinition field : sortedFields) {
            int gap = field.startPosition() - cursor;
            if (gap > 0) {
                append(builder, "$ignore$[" + gap + "]");
            }

            append(builder, field.fieldName() + "[" + field.length() + "]?trim");
            cursor = field.startPosition() + field.length();
        }

        return builder.toString();
    }

    private void append(StringBuilder builder, String value) {
        if (!builder.isEmpty()) {
            builder.append(",");
        }
        builder.append(value);
    }

    private String escapeXml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
