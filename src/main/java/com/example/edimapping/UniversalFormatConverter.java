package com.example.edimapping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.w3c.dom.*;
import org.w3c.dom.ls.DOMImplementationLS;
import org.w3c.dom.ls.LSSerializer;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal format parser and converter supporting XML, JSON, EDI, CSV, DFF, PFF
 */
public final class UniversalFormatConverter {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Detect format of given content
     */
    public DataFormat detectFormat(String content) {
        String trimmed = content.trim();
        
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return DataFormat.JSON;
        }
        if (trimmed.startsWith("<")) {
            return DataFormat.XML;
        }
        if (trimmed.contains("*") && trimmed.contains("~")) {
            return DataFormat.EDI;
        }
        if (trimmed.contains("|")) {
            return DataFormat.DFF;
        }
        
        return DataFormat.PFF; // Default to positional flat file
    }

    /**
     * Parse content into internal representation based on format
     */
    public Object parse(String content, DataFormat format) throws Exception {
        return switch (format) {
            case XML -> parseXml(content);
            case JSON -> parseJson(content);
            case EDI -> parseEdi(content);
            case CSV -> parseCsv(content);
            case DFF -> parseDelimitedFlatFile(content);
            case PFF -> parsePositionalFlatFile(content);
            default -> throw new IllegalArgumentException("Unsupported format: " + format);
        };
    }

    /**
     * Parse content into field list
     */
    public List<Map<String, Object>> parseFields(String content, String format) {
        DataFormat fmt = DataFormat.from(format);
        return parseFields(content, fmt);
    }

    public List<Map<String, Object>> parseFields(String content, DataFormat format) {
        try {
            return switch (format) {
                case XML -> parseXmlFields(content);
                case JSON -> parseJsonFields(content);
                case EDI -> parseEdiFields(content);
                case CSV -> parseCsvFields(content);
                case DFF -> parseDelimitedFlatFileFields(content);
                case PFF -> parsePositionalFlatFileFields(content);
                default -> new ArrayList<>();
            };
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * Serialize object to string in specified format
     */
    public String serialize(Object data, DataFormat format) throws Exception {
        return switch (format) {
            case XML -> serializeToXml(data);
            case JSON -> serializeToJson(data);
            case EDI -> serializeToEdi(data);
            case CSV -> serializeToCsv(data);
            case DFF -> serializeToDelimitedFlatFile(data);
            case PFF -> serializeToPositionalFlatFile(data);
            default -> throw new IllegalArgumentException("Unsupported format: " + format);
        };
    }

    // ============ XML OPERATIONS ============

    private Document parseXml(String content) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new InputSource(new StringReader(content)));
    }

    private List<Map<String, Object>> parseXmlFields(String content) throws Exception {
        Document doc = parseXml(content);
        List<Map<String, Object>> fields = new ArrayList<>();
        walkXmlElement(doc.getDocumentElement(), "", fields);
        return fields;
    }

    private void walkXmlElement(Element element, String path, List<Map<String, Object>> fields) {
        String currentPath = path.isEmpty() ? element.getTagName() : path + "." + element.getTagName();
        
        for (int i = 0; i < element.getAttributes().getLength(); i++) {
            Attr attr = (Attr) element.getAttributes().item(i);
            Map<String, Object> field = new HashMap<>();
            field.put("path", currentPath + "@" + attr.getName());
            field.put("name", attr.getName());
            field.put("value", attr.getValue());
            field.put("type", "attribute");
            fields.add(field);
        }
        
        NodeList children = element.getChildNodes();
        boolean hasElementChildren = false;
        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i).getNodeType() == Node.ELEMENT_NODE) {
                hasElementChildren = true;
                walkXmlElement((Element) children.item(i), currentPath, fields);
            }
        }
        
        if (!hasElementChildren) {
            String text = element.getTextContent().trim();
            if (!text.isEmpty()) {
                Map<String, Object> field = new HashMap<>();
                field.put("path", currentPath);
                field.put("name", element.getTagName());
                field.put("value", text);
                field.put("type", "element");
                fields.add(field);
            }
        }
    }

    private String serializeToXml(Object data) throws Exception {
        if (data instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) data;
            StringBuilder sb = new StringBuilder();
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            sb.append("<root>\n");
            mapToXml(map, sb, 1);
            sb.append("</root>");
            return sb.toString();
        }
        return XmlMappingTools.toXmlString(data);
    }

    private void mapToXml(Map<?, ?> map, StringBuilder sb, int indent) {
        String indentStr = "  ".repeat(indent);
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey());
            Object value = entry.getValue();
            
            if (value instanceof Map) {
                sb.append(indentStr).append("<").append(key).append(">\n");
                mapToXml((Map<?, ?>) value, sb, indent + 1);
                sb.append(indentStr).append("</").append(key).append(">\n");
            } else if (value instanceof List) {
                for (Object item : (List<?>) value) {
                    if (item instanceof Map) {
                        sb.append(indentStr).append("<").append(key).append(">\n");
                        mapToXml((Map<?, ?>) item, sb, indent + 1);
                        sb.append(indentStr).append("</").append(key).append(">\n");
                    }
                }
            } else {
                sb.append(indentStr).append("<").append(key).append(">")
                  .append(escapeXml(String.valueOf(value)))
                  .append("</").append(key).append(">\n");
            }
        }
    }

    // ============ JSON OPERATIONS ============

    private Object parseJson(String content) throws Exception {
        return objectMapper.readValue(content, Object.class);
    }

    private List<Map<String, Object>> parseJsonFields(String content) throws Exception {
        JsonNode root = objectMapper.readTree(content);
        List<Map<String, Object>> fields = new ArrayList<>();
        walkJsonNode(root, "", fields);
        return fields;
    }

    private void walkJsonNode(JsonNode node, String path, List<Map<String, Object>> fields) {
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                String currentPath = path.isEmpty() ? entry.getKey() : path + "." + entry.getKey();
                walkJsonNode(entry.getValue(), currentPath, fields);
            });
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                String currentPath = path + "[" + i + "]";
                walkJsonNode(node.get(i), currentPath, fields);
            }
        } else {
            Map<String, Object> field = new HashMap<>();
            field.put("path", path);
            field.put("name", path.split("[.\\[\\]]") != null ? 
                    path.split("[.\\[\\]]")[path.split("[.\\[\\]]").length - 1] : path);
            field.put("value", node.asText());
            field.put("type", node.isNumber() ? "number" : 
                             node.isBoolean() ? "boolean" : "string");
            fields.add(field);
        }
    }

    private String serializeToJson(Object data) throws Exception {
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(data);
    }

    // ============ EDI OPERATIONS ============

    private Object parseEdi(String content) throws Exception {
        return new X12Document(content);
    }

    private List<Map<String, Object>> parseEdiFields(String content) throws Exception {
        List<Map<String, Object>> fields = new ArrayList<>();
        String[] segments = content.split("~");
        int segmentIndex = 0;
        
        for (String segment : segments) {
            String[] elements = segment.trim().split("\\*");
            if (elements.length == 0) continue;
            
            String segmentId = elements[0];
            for (int i = 1; i < elements.length; i++) {
                Map<String, Object> field = new HashMap<>();
                String elementId = segmentId + String.format("%02d", i);
                field.put("path", segmentIndex + "." + elementId);
                field.put("name", elementId);
                field.put("value", elements[i]);
                field.put("type", "edi-element");
                fields.add(field);
            }
            segmentIndex++;
        }
        
        return fields;
    }

    private String serializeToEdi(Object data) throws Exception {
        if (data instanceof Map) {
            return dataToEdiSegment((Map<?, ?>) data);
        }
        return data.toString();
    }

    private String dataToEdiSegment(Map<?, ?> data) {
        StringBuilder sb = new StringBuilder();
        List<String> values = new ArrayList<>();
        
        for (Map.Entry<?, ?> entry : data.entrySet()) {
            values.add(String.valueOf(entry.getValue()));
        }
        
        sb.append("MAP*").append(String.join("*", values)).append("~");
        return sb.toString();
    }

    // ============ CSV OPERATIONS ============

    private Object parseCsv(String content) throws Exception {
        List<Map<String, String>> records = new ArrayList<>();
        String[] lines = content.split("\n");
        if (lines.length == 0) return records;
        
        String[] headers = lines[0].split(",");
        for (int i = 1; i < lines.length; i++) {
            String[] values = lines[i].split(",");
            Map<String, String> record = new HashMap<>();
            for (int j = 0; j < headers.length; j++) {
                record.put(headers[j].trim(), j < values.length ? values[j].trim() : "");
            }
            records.add(record);
        }
        
        return records;
    }

    private List<Map<String, Object>> parseCsvFields(String content) throws Exception {
        List<Map<String, Object>> fields = new ArrayList<>();
        String[] lines = content.split("\n");
        if (lines.length == 0) return fields;
        
        String[] headers = lines[0].split(",");
        for (String header : headers) {
            Map<String, Object> field = new HashMap<>();
            field.put("path", header.trim());
            field.put("name", header.trim());
            field.put("value", "");
            field.put("type", "csv-column");
            fields.add(field);
        }
        
        return fields;
    }

    private String serializeToCsv(Object data) throws Exception {
        if (data instanceof List) {
            List<?> list = (List<?>) data;
            if (list.isEmpty()) return "";
            
            StringBuilder sb = new StringBuilder();
            if (list.get(0) instanceof Map) {
                Map<?, ?> first = (Map<?, ?>) list.get(0);
                sb.append(String.join(",", first.keySet().stream().map(String::valueOf).toList())).append("\n");
                
                for (Object item : list) {
                    Map<?, ?> map = (Map<?, ?>) item;
                    List<String> values = map.values().stream().map(v -> "\"" + v.toString().replace("\"", "\"\"") + "\"").toList();
                    sb.append(String.join(",", values)).append("\n");
                }
            }
            return sb.toString();
        }
        return data.toString();
    }

    // ============ DELIMITED FLAT FILE OPERATIONS ============

    private Object parseDelimitedFlatFile(String content) throws Exception {
        List<Map<String, String>> records = new ArrayList<>();
        String[] lines = content.split("\n");
        
        for (int i = 0; i < lines.length; i++) {
            String[] fields = lines[i].split("\\|");
            Map<String, String> record = new HashMap<>();
            for (int j = 0; j < fields.length; j++) {
                record.put("field" + j, fields[j].trim());
            }
            records.add(record);
        }
        
        return records;
    }

    private List<Map<String, Object>> parseDelimitedFlatFileFields(String content) throws Exception {
        List<Map<String, Object>> fields = new ArrayList<>();
        String[] lines = content.split("\n");
        
        for (int i = 0; i < lines.length; i++) {
            String[] parts = lines[i].split("\\|");
            for (int j = 0; j < parts.length; j++) {
                Map<String, Object> field = new HashMap<>();
                field.put("path", "line" + i + ".field" + j);
                field.put("name", "field" + j);
                field.put("value", parts[j].trim());
                field.put("type", "dff-field");
                fields.add(field);
            }
        }
        
        return fields;
    }

    private String serializeToDelimitedFlatFile(Object data) throws Exception {
        if (data instanceof List) {
            List<?> list = (List<?>) data;
            StringBuilder sb = new StringBuilder();
            for (Object item : list) {
                if (item instanceof Map) {
                    Map<?, ?> map = (Map<?, ?>) item;
                    List<String> values = map.values().stream().map(String::valueOf).toList();
                    sb.append(String.join("|", values)).append("\n");
                }
            }
            return sb.toString();
        }
        return data.toString();
    }

    // ============ POSITIONAL FLAT FILE OPERATIONS ============

    private Object parsePositionalFlatFile(String content) throws Exception {
        List<String> records = new ArrayList<>();
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                records.add(line);
            }
        }
        return records;
    }

    private List<Map<String, Object>> parsePositionalFlatFileFields(String content) throws Exception {
        List<Map<String, Object>> fields = new ArrayList<>();
        String[] lines = content.split("\n");
        
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int fieldWidth = 10;
            int fieldNum = 0;
            
            for (int pos = 0; pos < line.length(); pos += fieldWidth) {
                int endPos = Math.min(pos + fieldWidth, line.length());
                String value = line.substring(pos, endPos).trim();
                
                Map<String, Object> field = new HashMap<>();
                field.put("path", "line" + i + ".pos" + pos);
                field.put("name", "field" + fieldNum);
                field.put("value", value);
                field.put("position", pos);
                field.put("length", endPos - pos);
                field.put("type", "pff-field");
                fields.add(field);
                fieldNum++;
            }
        }
        
        return fields;
    }

    private String serializeToPositionalFlatFile(Object data) throws Exception {
        if (data instanceof List) {
            List<?> list = (List<?>) data;
            StringBuilder sb = new StringBuilder();
            for (Object item : list) {
                if (item instanceof Map) {
                    Map<?, ?> map = (Map<?, ?>) item;
                    for (Object value : map.values()) {
                        String str = String.valueOf(value);
                        sb.append(str.length() >= 10 ? str.substring(0, 10) : 
                                 String.format("%-10s", str));
                    }
                    sb.append("\n");
                }
            }
            return sb.toString();
        }
        return data.toString();
    }

    private static String escapeXml(String text) {
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&apos;");
    }
}
