package com.example.edimapping;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class EdiMappingApplication {
    private EdiMappingApplication() {
    }

    public static void main(String[] args) throws Exception {
        Path ediInput = args.length > 0 ? Path.of(args[0]) : Path.of("data/sample-810.edi");
        Path mappingSpec = args.length > 1 ? Path.of(args[1]) : Path.of("data/mapping-spec.csv");
        Path outputJson = args.length > 2 ? Path.of(args[2]) : Path.of("target/generated/invoice-output.json");
        Path smooksXml = args.length > 3 ? Path.of(args[3]) : Path.of("target/generated/intermediate-smooks.xml");

        String edi = Files.readString(ediInput, StandardCharsets.UTF_8);
        List<MappingRule> rules = MappingSpecLoader.load(mappingSpec);

        SmooksEdiParser smooksParser = new SmooksEdiParser("/smooks-config.xml");
        Files.createDirectories(smooksXml.getParent());
        Files.write(smooksXml, smooksParser.parseToXmlBytes(edi));

        X12Document document = X12Document.parse(edi);
        Map<String, Object> transformed = new TransformationEngine().transform(document, rules);

        Files.createDirectories(outputJson.getParent());
        Files.writeString(outputJson, JsonWriter.toJson(transformed), StandardCharsets.UTF_8);

        System.out.println("Smooks intermediate XML: " + smooksXml.toAbsolutePath());
        System.out.println("Generated mapping output: " + outputJson.toAbsolutePath());
    }
}
