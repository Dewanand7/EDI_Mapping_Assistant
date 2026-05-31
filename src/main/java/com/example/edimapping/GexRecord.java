package com.example.edimapping;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class GexRecord {
    private final String recordName;
    private final Map<String, String> fields;

    public GexRecord(String recordName, Map<String, String> fields) {
        this.recordName = recordName;
        this.fields = new LinkedHashMap<>(fields);
    }

    public String recordName() {
        return recordName;
    }

    public String value(String fieldName) {
        return fields.getOrDefault(fieldName, "");
    }

    public String qualifiedValue(String qualifiedName) {
        String prefix = recordName + "_";
        if (!qualifiedName.startsWith(prefix)) {
            return "";
        }
        return value(qualifiedName.substring(prefix.length()));
    }

    public Map<String, String> fields() {
        return Collections.unmodifiableMap(fields);
    }
}
