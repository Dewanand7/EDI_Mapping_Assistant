package com.example.edimapping;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AsosMapspecExportApplication {
    private AsosMapspecExportApplication() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.err.println("Usage: mvn exec:java -Dexec.mainClass=com.example.edimapping.AsosMapspecExportApplication -Dexec.args=\"<mapspec.xlsx> [output-dir]\"");
            System.exit(2);
        }

        Path workbook = Path.of(args[0]);
        Path outputDir = args.length > 1 ? Path.of(args[1]) : Path.of("target/generated/asos-mapspec");
        Files.createDirectories(outputDir);

        AsosMapspec mapspec = new AsosMapspecWorkbookLoader().load(workbook);

        Path mappingCsv = outputDir.resolve("asos-normalized-mapping.csv");
        Files.writeString(mappingCsv, toMappingCsv(mapspec.mappingRules()), StandardCharsets.UTF_8);

        Path layoutJson = outputDir.resolve("gex-record-layout.json");
        Files.writeString(layoutJson, toLayoutJson(mapspec), StandardCharsets.UTF_8);

        SmooksFixedLengthConfigGenerator configGenerator = new SmooksFixedLengthConfigGenerator();
        Map<String, Path> smooksConfigs = new LinkedHashMap<>();
        for (Map.Entry<String, List<GexFieldDefinition>> entry : mapspec.recordLayouts().entrySet()) {
            String recordName = entry.getKey();
            Path configPath = outputDir.resolve("smooks-" + recordName.toLowerCase() + "-fixed-length.xml");
            Files.writeString(configPath, configGenerator.generate(recordName, entry.getValue()), StandardCharsets.UTF_8);
            smooksConfigs.put(recordName, configPath);
        }

        System.out.println("Mapping rows exported: " + mapspec.mappingRules().size());
        mapspec.recordLayouts().forEach((recordName, fields) ->
                System.out.println(recordName + " fields exported: " + fields.size()));
        System.out.println("Normalized mapping CSV: " + mappingCsv.toAbsolutePath());
        System.out.println("GEX layout JSON: " + layoutJson.toAbsolutePath());
        smooksConfigs.forEach((recordName, configPath) ->
                System.out.println(recordName + " Smooks config: " + configPath.toAbsolutePath()));
    }

    private static String toMappingCsv(List<AsosMappingRule> rules) {
        StringBuilder builder = new StringBuilder("targetPath,xmlElement,description,format,mandatory,gexMapping,testingComments\n");
        for (AsosMappingRule rule : rules) {
            builder.append(rule.toCsvRow()).append("\n");
        }
        return builder.toString();
    }

    private static String toLayoutJson(AsosMapspec mapspec) {
        Map<String, Object> root = new LinkedHashMap<>();
        mapspec.recordLayouts().forEach((recordName, fields) ->
                root.put(recordName, toFieldMaps(fields)));
        return JsonWriter.toJson(root);
    }

    private static List<Map<String, Object>> toFieldMaps(List<GexFieldDefinition> fields) {
        return fields.stream()
                .map(field -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("qualifiedName", field.qualifiedName());
                    item.put("description", field.description());
                    item.put("fieldName", field.fieldName());
                    item.put("length", field.length());
                    item.put("fieldType", field.fieldType());
                    item.put("decimals", field.decimals());
                    item.put("recordPosition", field.recordPosition());
                    item.put("startPosition", field.startPosition());
                    return item;
                })
                .toList();
    }
}
