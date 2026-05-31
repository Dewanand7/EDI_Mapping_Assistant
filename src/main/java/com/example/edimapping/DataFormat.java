package com.example.edimapping;

public enum DataFormat {
    XML,
    JSON,
    EDI,
    CSV,
    DFF,
    PFF,
    UNKNOWN;

    public static DataFormat from(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }

        return switch (value.trim().toUpperCase()) {
            case "XML" -> XML;
            case "JSON" -> JSON;
            case "EDI", "X12", "EDIFACT" -> EDI;
            case "CSV" -> CSV;
            case "DFF", "DELIMITED", "DELIMITED_FLAT_FILE" -> DFF;
            case "PFF", "POSITIONAL", "FIXED", "FIXED_WIDTH", "POSITIONAL_FLAT_FILE" -> PFF;
            default -> UNKNOWN;
        };
    }
}
