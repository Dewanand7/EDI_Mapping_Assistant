package com.example.edimapping;

public record AsosMappingRule(
        String targetPath,
        String xmlElement,
        String description,
        String format,
        boolean mandatory,
        String gexMapping,
        String testingComments
) {
    public String toCsvRow() {
        return csv(targetPath)
                + "," + csv(xmlElement)
                + "," + csv(description)
                + "," + csv(format)
                + "," + csv(mandatory ? "Y" : "N")
                + "," + csv(gexMapping)
                + "," + csv(testingComments);
    }

    private static String csv(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
