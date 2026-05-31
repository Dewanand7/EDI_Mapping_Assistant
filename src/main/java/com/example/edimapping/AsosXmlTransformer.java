package com.example.edimapping;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AsosXmlTransformer {
    private static final Pattern HARDCODE = Pattern.compile("(?i)hardcode\\s+\"([^\"]*)\"");
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]*)\"");
    private static final Pattern FIELD_REF = Pattern.compile("\\b([A-Z][A-Z0-9]*)_([A-Z0-9]+)\\b");
    private static final Pattern GROUP_BY = Pattern.compile("(?i)new\\s+<Shipment>\\s+group.*?new\\s+value\\s+for\\s+([A-Z][A-Z0-9]*_[A-Z0-9]+)");
    private static final Pattern IF_EQUALS_THEN = Pattern.compile("(?i)if\\s+([A-Z][A-Z0-9]*_[A-Z0-9]+)\\s*=\\s*\"([^\"]+)\"\\s+then\\s+\"([^\"]+)\"");
    private static final Pattern ELSE_IF_EQUALS_THEN = Pattern.compile("(?i)else\\s+if\\s+([A-Z][A-Z0-9]*_[A-Z0-9]+)\\s*=\\s*\"([^\"]+)\"\\s+then\\s+\"([^\"]+)\"");
    private static final Pattern IN_TRIGGER = Pattern.compile("\"([^\"]+)\"");
    private static final String ASOS_NAMESPACE = "http://xmlns.oracle.com/pcbpel/adapter/file/BDL.Customer.ASOS/BDL.Customer.ASOS/OUT_FILE_ASOS_BOOKINGCONF";
    private final String statusAchievedDateTimeUtc;

    public AsosXmlTransformer() {
        this(OffsetDateTime.now(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")));
    }

    public AsosXmlTransformer(String statusAchievedDateTimeUtc) {
        this.statusAchievedDateTimeUtc = statusAchievedDateTimeUtc;
    }

    public String transform(GexDocument document, List<AsosMappingRule> rules) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        xml.append("<Shipments")
                .append(" xmlns:jca=\"http://xmlns.oracle.com/pcbpel/wsdl/jca/\"")
                .append(" xmlns:wsdl=\"http://schemas.xmlsoap.org/wsdl/\"")
                .append(" xmlns:plt=\"http://schemas.xmlsoap.org/ws/2003/05/partner-link/\"")
                .append(" xmlns:ns0=\"").append(ASOS_NAMESPACE).append("\"")
                .append(" xmlns=\"").append(ASOS_NAMESPACE).append("\">\n");

        for (GexDocument shipmentDocument : shipmentGroups(document, rules)) {
            appendShipment(xml, shipmentDocument, rules);
        }

        xml.append("</Shipments>\n");
        return xml.toString();
    }

    private List<GexDocument> shipmentGroups(GexDocument document, List<AsosMappingRule> rules) {
        String groupingField = groupingField(rules);
        if (groupingField.isBlank()) {
            return List.of(document);
        }

        String groupingRecord = groupingField.substring(0, groupingField.indexOf('_'));
        String groupingName = groupingField.substring(groupingField.indexOf('_') + 1);
        Map<String, List<GexRecord>> grouped = new LinkedHashMap<>();

        for (GexRecord record : document.records(groupingRecord)) {
            String key = record.value(groupingName);
            if (key.isBlank()) {
                key = "_NO_GROUP_" + grouped.size();
            }
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(record);
        }

        if (grouped.isEmpty()) {
            return List.of(document);
        }

        return grouped.values().stream()
                .map(records -> document.withRecordGroup(groupingRecord, records))
                .toList();
    }

    private String groupingField(List<AsosMappingRule> rules) {
        for (AsosMappingRule rule : rules) {
            Matcher matcher = GROUP_BY.matcher(rule.gexMapping());
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }

    private void appendShipment(StringBuilder xml, GexDocument document, List<AsosMappingRule> rules) {
        xml.append("  <Shipment>\n");

        for (AsosMappingRule rule : rules) {
            if (!rule.targetPath().startsWith("Shipments.Shipment.")) {
                continue;
            }

            String value = evaluate(rule, document);
            if (value.isBlank() && !rule.mandatory()) {
                continue;
            }

            appendElement(xml, xmlElementName(rule.xmlElement()), value);
        }

        xml.append("  </Shipment>\n");
    }

    private void appendElement(StringBuilder xml, String elementName, String value) {
        xml.append("    <").append(elementName);
        if (value.isBlank()) {
            xml.append("/>\n");
            return;
        }
        xml.append(">")
                .append(escapeXml(value))
                .append("</")
                .append(elementName)
                .append(">\n");
    }

    private String xmlElementName(String mapspecElementName) {
        if ("consigmentId".equals(mapspecElementName)) {
            return "consignmentId";
        }
        return mapspecElementName;
    }

    private String evaluate(AsosMappingRule rule, GexDocument document) {
        String expression = rule.gexMapping();
        String mapping = expression == null ? "" : expression.trim();
        if (mapping.isBlank()) {
            return "";
        }

        Matcher hardcode = HARDCODE.matcher(mapping);
        if (hardcode.find()) {
            return hardcode.group(1);
        }

        if (mapping.toLowerCase().contains("map current date and time")) {
            return statusAchievedDateTimeUtc;
        }

        if ("asosReference".equals(rule.xmlElement())) {
            String groupField = groupingFieldFromExpression(mapping);
            if (!groupField.isBlank()) {
                return document.firstValue(groupField);
            }
        }

        if ("statusAchievedDateTimeUtc".equals(rule.xmlElement())) {
            return statusAchievedDateTimeUtc(mapping, document);
        }

        if ("carrierServiceName".equals(rule.xmlElement())) {
            return carrierServiceName(document);
        }

        if ("carrierParcelStatusId".equals(rule.xmlElement())) {
            return carrierParcelStatusId(mapping, document);
        }

        if ("carrierParcelStatusDescription".equals(rule.xmlElement())) {
            return carrierParcelStatusDescription(mapping, document);
        }

        if (mapping.contains("+")) {
            return evaluateConcat(mapping, document);
        }

        if (mapping.toLowerCase().contains("yyyy-mm-dd") || "bookingDate".equals(rule.xmlElement())) {
            return toIsoDate(firstReferencedValue(mapping, document));
        }

        String conditional = evaluateConditional(mapping, document);
        if (!conditional.isBlank()) {
            return conditional;
        }

        String referenced = firstReferencedValue(mapping, document);
        return referenced.isBlank() ? firstQuotedValue(mapping) : referenced;
    }

    private String groupingFieldFromExpression(String mapping) {
        Matcher matcher = GROUP_BY.matcher(mapping);
        return matcher.find() ? matcher.group(1) : "";
    }

    private String evaluateConcat(String mapping, GexDocument document) {
        StringBuilder builder = new StringBuilder();
        String[] parts = mapping.split("\\+");
        for (String part : parts) {
            String trimmed = part.trim();
            Matcher quoted = QUOTED.matcher(trimmed);
            if (quoted.find()) {
                builder.append(quoted.group(1));
                continue;
            }

            Matcher field = FIELD_REF.matcher(trimmed);
            if (field.find()) {
                builder.append(document.firstValue(field.group()));
            }
        }
        return builder.toString();
    }

    private String firstReferencedValue(String mapping, GexDocument document) {
        Matcher matcher = FIELD_REF.matcher(mapping);
        while (matcher.find()) {
            String value = document.firstValue(matcher.group());
            if (!value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String firstQuotedValue(String mapping) {
        Matcher matcher = QUOTED.matcher(mapping);
        return matcher.find() ? matcher.group(1) : "";
    }

    private String carrierServiceName(GexDocument document) {
        String loadSite = firstAvailable(document, "CSVES_LOADSITE", "SOHEAD_LOADSITE", "CSHEAD_LOADSITE");
        String exportPolicy = document.firstValue("SOHEAD_EXPOLIC");
        if (!loadSite.toUpperCase().contains("AIR")) {
            return "Sea";
        }
        if ("Prepaid".equalsIgnoreCase(exportPolicy)) {
            return "Air - Supplier Paid";
        }
        if ("Collect".equalsIgnoreCase(exportPolicy)) {
            return "Air - ASOS Paid";
        }
        return "Air";
    }

    private String carrierParcelStatusId(String mapping, GexDocument document) {
        String sealNumber = document.firstValue("CSHEAD_SEALNUM3");
        if (mapping.contains("CSHEAD_SEALNUM3") && "R".equalsIgnoreCase(sealNumber)) {
            return "1004";
        }

        String trigger = firstAvailable(document, "CSHEAD_TRIGACT", "SOHEAD_TRIGACT");
        if (mapping.contains("ACTDEP") && containsAnyQuotedValue(mapping, trigger)) {
            return lastNumericQuotedValue(mapping, "1003");
        }

        String letterCr = document.firstValue("SOHEAD_LETTERCR");
        if ("CONFIRM".equalsIgnoreCase(trigger)) {
            return "1000";
        }
        if ("CRITICAL".equalsIgnoreCase(trigger) && "CANCEL".equalsIgnoreCase(letterCr)) {
            return "1002";
        }
        return "1001";
    }

    private String carrierParcelStatusDescription(String mapping, GexDocument document) {
        Matcher hardcode = Pattern.compile("(?i)hard\\s*code\\s+as\\s+\"([^\"]+)\"").matcher(mapping);
        if (hardcode.find()) {
            return hardcode.group(1);
        }

        String trigAct = firstAvailable(document, "CSHEAD_TRIGACT", "SOHEAD_TRIGACT");
        String letterCr = document.firstValue("SOHEAD_LETTERCR");
        if ("CONFIRM".equalsIgnoreCase(trigAct)) {
            return "Carrier Handover Scheduled";
        }
        if ("CRITICAL".equalsIgnoreCase(trigAct) && "CANCEL".equalsIgnoreCase(letterCr)) {
            return "Carrier Handover Cancelled";
        }
        return "Carrier Handover Rescheduled";
    }

    private String evaluateConditional(String mapping, GexDocument document) {
        Matcher ifMatcher = IF_EQUALS_THEN.matcher(mapping);
        while (ifMatcher.find()) {
            if (ifMatcher.group(2).equalsIgnoreCase(document.firstValue(ifMatcher.group(1)))) {
                return ifMatcher.group(3);
            }
        }

        Matcher elseMatcher = ELSE_IF_EQUALS_THEN.matcher(mapping);
        while (elseMatcher.find()) {
            if (elseMatcher.group(2).equalsIgnoreCase(document.firstValue(elseMatcher.group(1)))) {
                return elseMatcher.group(3);
            }
        }
        return "";
    }

    private String statusAchievedDateTimeUtc(String mapping, GexDocument document) {
        String trigger = firstAvailable(document, "CSHEAD_TRIGACT", "SOHEAD_TRIGACT");
        if (mapping.contains("ACTDEP") && !containsAnyQuotedValue(mapping, trigger)) {
            return "";
        }

        String etd = document.firstValue("CSVES_ETD");
        if (!etd.isBlank()) {
            return toUtcDateTime(etd);
        }

        return statusAchievedDateTimeUtc;
    }

    private boolean containsAnyQuotedValue(String mapping, String actualValue) {
        Matcher matcher = IN_TRIGGER.matcher(mapping);
        while (matcher.find()) {
            if (matcher.group(1).equalsIgnoreCase(actualValue)) {
                return true;
            }
        }
        return false;
    }

    private String firstQuotedAfter(String mapping, String marker, String fallback) {
        int markerIndex = mapping.toLowerCase().indexOf(marker.toLowerCase());
        if (markerIndex < 0) {
            return fallback;
        }
        Matcher matcher = QUOTED.matcher(mapping.substring(markerIndex));
        return matcher.find() ? matcher.group(1) : fallback;
    }

    private String lastNumericQuotedValue(String mapping, String fallback) {
        Matcher matcher = QUOTED.matcher(mapping);
        String last = "";
        while (matcher.find()) {
            String value = matcher.group(1);
            if (value.matches("\\d+")) {
                last = value;
            }
        }
        return last.isBlank() ? fallback : last;
    }

    private String firstAvailable(GexDocument document, String... qualifiedNames) {
        for (String qualifiedName : qualifiedNames) {
            String value = document.firstValue(qualifiedName);
            if (!value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String toIsoDate(String value) {
        String digits = value.replaceAll("\\D", "");
        if (digits.length() == 8) {
            return digits.substring(0, 4) + "-" + digits.substring(4, 6) + "-" + digits.substring(6, 8);
        }
        return value;
    }

    private String toUtcDateTime(String value) {
        String digits = value.replaceAll("\\D", "");
        if (digits.length() >= 14) {
            return digits.substring(0, 4)
                    + "-" + digits.substring(4, 6)
                    + "-" + digits.substring(6, 8)
                    + "T" + digits.substring(8, 10)
                    + ":" + digits.substring(10, 12)
                    + ":" + digits.substring(12, 14)
                    + "Z";
        }
        if (digits.length() == 8) {
            return toIsoDate(value) + "T00:00:00Z";
        }
        return value;
    }

    private String escapeXml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
