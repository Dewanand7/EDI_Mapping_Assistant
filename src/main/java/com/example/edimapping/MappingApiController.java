package com.example.edimapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class MappingApiController {
    
    private final AnthropicMappingAdvisor advisor = new AnthropicMappingAdvisor();
    private final UniversalFormatConverter formatConverter = new UniversalFormatConverter();
    private final TransformationEngine transformationEngine = new TransformationEngine();

    /**
     * Suggest mappings using Anthropic AI
     */
    public Map<String, Object> suggestMappings(String apiKey, String mapspecText, String sourceText, 
                                                String targetText, String sourceFormat, String targetFormat) {
        List<Map<String, String>> suggestions = advisor.suggestMappings(
            apiKey, mapspecText, sourceText, targetText
        );
        
        return Map.of(
            "success", true,
            "suggestions", suggestions,
            "sourceFormat", sourceFormat,
            "targetFormat", targetFormat,
            "timestamp", new Date().toString()
        );
    }

    /**
     * Parse and extract fields from any supported format
     */
    public Map<String, Object> parseFields(String content, String format) {
        try {
            List<Map<String, Object>> fields = formatConverter.parseFields(content, format);
            return Map.of(
                "success", true,
                "fields", fields,
                "count", fields.size(),
                "format", format
            );
        } catch (Exception e) {
            return Map.of(
                "success", false,
                "error", e.getMessage()
            );
        }
    }

    /**
     * Transform content from source format to target format
     */
    public Map<String, Object> transform(String sourceContent, String sourceFormat, 
                                         String targetFormat, List<ApprovedMapping> mappings) {
        try {
            Object sourceData = formatConverter.parse(sourceContent, DataFormat.from(sourceFormat));
            Object transformedData = transformationEngine.transform(sourceData, mappings, targetFormat);
            String outputContent = formatConverter.serialize(transformedData, DataFormat.from(targetFormat));
            
            return Map.of(
                "success", true,
                "output", outputContent,
                "sourceFormat", sourceFormat,
                "targetFormat", targetFormat
            );
        } catch (Exception e) {
            return Map.of(
                "success", false,
                "error", e.getMessage()
            );
        }
    }

    /**
     * Validate mappings against source and target structures
     */
    public Map<String, Object> validateMappings(String sourceContent, String targetContent,
                                               List<ApprovedMapping> mappings, String sourceFormat) {
        try {
            List<Map<String, String>> validationResults = new ArrayList<>();
            List<Map<String, Object>> sourceFields = formatConverter.parseFields(sourceContent, sourceFormat);
            
            for (ApprovedMapping mapping : mappings) {
                Map<String, String> result = new HashMap<>();
                result.put("mapping", mapping.targetField());
                result.put("source", mapping.sourceField());
                
                boolean sourceExists = sourceFields.stream()
                    .anyMatch(f -> f.get("name").equals(mapping.sourceField()) || 
                                 f.get("path").equals(mapping.sourcePath()));
                result.put("sourceExists", String.valueOf(sourceExists));
                result.put("status", sourceExists ? "valid" : "warning");
                
                validationResults.add(result);
            }
            
            return Map.of(
                "success", true,
                "validationResults", validationResults,
                "totalChecked", validationResults.size(),
                "issues", validationResults.stream().filter(r -> "warning".equals(r.get("status"))).count()
            );
        } catch (Exception e) {
            return Map.of(
                "success", false,
                "error", e.getMessage()
            );
        }
    }

    /**
     * Load Excel mapspec from file
     */
    public Map<String, Object> loadExcelMapspec(String filePath) {
        try {
            List<Map<String, String>> mapspec = AsosMapspecWorkbookLoader.load(filePath);
            return Map.of(
                "success", true,
                "mappings", mapspec,
                "count", mapspec.size()
            );
        } catch (Exception e) {
            return Map.of(
                "success", false,
                "error", e.getMessage()
            );
        }
    }

    /**
     * Export approved mappings in various formats
     */
    public Map<String, Object> exportMappings(List<ApprovedMapping> mappings, 
                                            String sourceFormat, String targetFormat, String exportFormat) {
        try {
            String output = switch (exportFormat.toLowerCase()) {
                case "json" -> JsonWriter.toJson(Map.of(
                    "mappingSet", Map.of(
                        "sourceFormat", sourceFormat,
                        "targetFormat", targetFormat,
                        "mappings", mappings
                    )
                ));
                case "xml" -> XmlMappingTools.toXml(mappings, sourceFormat, targetFormat);
                case "pseudo-code" -> exportPseudoCode(mappings, sourceFormat, targetFormat);
                case "smooks" -> SmooksFixedLengthConfigGenerator.generate(mappings);
                default -> JsonWriter.toJson(mappings);
            };
            
            return Map.of(
                "success", true,
                "output", output,
                "format", exportFormat
            );
        } catch (Exception e) {
            return Map.of(
                "success", false,
                "error", e.getMessage()
            );
        }
    }

    private String exportPseudoCode(List<ApprovedMapping> mappings, String sourceFormat, String targetFormat) {
        StringBuilder sb = new StringBuilder();
        sb.append("SOURCE_FORMAT ").append(sourceFormat.toUpperCase()).append("\n");
        sb.append("TARGET_FORMAT ").append(targetFormat.toUpperCase()).append("\n");
        sb.append("VALIDATION route_errors_to_exception_queue\n\n");
        
        for (ApprovedMapping mapping : mappings) {
            sb.append("MAP ").append(mapping.targetField()).append("\n");
            sb.append("  FROM ").append(mapping.sourceField()).append("\n");
            sb.append("  USING ").append(mapping.transformation()).append("\n");
            sb.append("  REQUIRED ").append(mapping.required()).append("\n");
            if (mapping.defaultValue() != null && !mapping.defaultValue().isEmpty()) {
                sb.append("  DEFAULT ").append(mapping.defaultValue()).append("\n");
            }
            sb.append("  ON_ERROR route_to_exception_queue\n\n");
        }
        
        return sb.toString();
    }
}
