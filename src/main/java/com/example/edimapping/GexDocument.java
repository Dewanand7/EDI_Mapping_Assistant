package com.example.edimapping;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record GexDocument(Map<String, List<GexRecord>> recordsByType) {
    public GexDocument(List<GexRecord> soheadRecords, List<GexRecord> sopoRecords) {
        this(Map.of(
                "SOHEAD", soheadRecords,
                "SOPO", sopoRecords
        ));
    }

    public Optional<GexRecord> firstSohead() {
        return firstRecord("SOHEAD");
    }

    public Optional<GexRecord> firstSopo() {
        return firstRecord("SOPO");
    }

    public List<GexRecord> soheadRecords() {
        return records("SOHEAD");
    }

    public List<GexRecord> sopoRecords() {
        return records("SOPO");
    }

    public List<GexRecord> records(String recordName) {
        return recordsByType.getOrDefault(recordName, List.of());
    }

    public Optional<GexRecord> firstRecord(String recordName) {
        return records(recordName).stream().findFirst();
    }

    public String firstValue(String qualifiedName) {
        int separator = qualifiedName.indexOf('_');
        if (separator < 1) {
            return "";
        }
        String recordName = qualifiedName.substring(0, separator);
        return firstRecord(recordName)
                .map(record -> record.qualifiedValue(qualifiedName))
                .orElse("");
    }

    public GexDocument withRecordGroup(String recordName, List<GexRecord> groupedRecords) {
        Map<String, List<GexRecord>> scoped = new LinkedHashMap<>(recordsByType);
        scoped.put(recordName, groupedRecords);
        return new GexDocument(scoped);
    }
}
