package com.example.edimapping;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class JsonWriter {
    private JsonWriter() {
    }

    public static String toJson(Object value) {
        StringBuilder builder = new StringBuilder();
        writeValue(value, builder, 0);
        return builder.toString();
    }

    private static void writeValue(Object value, StringBuilder builder, int indent) {
        if (value instanceof Map<?, ?> map) {
            writeMap(map, builder, indent);
        } else if (value instanceof List<?> list) {
            writeList(list, builder, indent);
        } else if (value instanceof Number || value instanceof BigDecimal) {
            builder.append(value);
        } else if (value == null) {
            builder.append("null");
        } else {
            builder.append('"').append(escape(String.valueOf(value))).append('"');
        }
    }

    private static void writeMap(Map<?, ?> map, StringBuilder builder, int indent) {
        builder.append("{");
        if (!map.isEmpty()) {
            builder.append("\n");
        }

        int index = 0;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            indent(builder, indent + 2);
            builder.append('"').append(escape(String.valueOf(entry.getKey()))).append("\": ");
            writeValue(entry.getValue(), builder, indent + 2);
            if (++index < map.size()) {
                builder.append(",");
            }
            builder.append("\n");
        }

        if (!map.isEmpty()) {
            indent(builder, indent);
        }
        builder.append("}");
    }

    private static void writeList(List<?> list, StringBuilder builder, int indent) {
        builder.append("[");
        if (!list.isEmpty()) {
            builder.append("\n");
        }

        for (int i = 0; i < list.size(); i++) {
            indent(builder, indent + 2);
            writeValue(list.get(i), builder, indent + 2);
            if (i + 1 < list.size()) {
                builder.append(",");
            }
            builder.append("\n");
        }

        if (!list.isEmpty()) {
            indent(builder, indent);
        }
        builder.append("]");
    }

    private static void indent(StringBuilder builder, int spaces) {
        builder.append(" ".repeat(spaces));
    }

    private static String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
