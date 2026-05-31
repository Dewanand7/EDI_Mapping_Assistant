package com.example.edimapping;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class AsosPositionalToXmlApplication {
    private AsosPositionalToXmlApplication() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: mvn exec:java -Dexec.mainClass=com.example.edimapping.AsosPositionalToXmlApplication -Dexec.args=\"<mapspec.xlsx> <input-flat-file> [output.xml] [statusAchievedDateTimeUtc]\"");
            System.exit(2);
        }

        Path mapspecPath = Path.of(args[0]);
        Path inputPath = Path.of(args[1]);
        Path outputPath = args.length > 2 ? Path.of(args[2]) : Path.of("target/generated/asos-booking-confirmation.xml");
        String statusAchievedDateTimeUtc = args.length > 3 ? args[3] : null;

        AsosMapspec mapspec = new AsosMapspecWorkbookLoader().load(mapspecPath);
        List<String> lines = Files.readAllLines(inputPath, StandardCharsets.UTF_8);
        GexDocument document = new PositionalFlatFileParser().parse(lines, mapspec);

        if (document.recordsByType().isEmpty()) {
            throw new IllegalArgumentException("Input flat file does not contain any records matching workbook layouts");
        }

        AsosXmlTransformer transformer = statusAchievedDateTimeUtc == null
                ? new AsosXmlTransformer()
                : new AsosXmlTransformer(statusAchievedDateTimeUtc);
        String xml = transformer.transform(document, mapspec.mappingRules());
        if (outputPath.getParent() != null) {
            Files.createDirectories(outputPath.getParent());
        }
        Files.writeString(outputPath, xml, StandardCharsets.UTF_8);

        document.recordsByType().forEach((recordName, records) ->
                System.out.println(recordName + " records parsed: " + records.size()));
        System.out.println("Generated XML: " + outputPath.toAbsolutePath());
    }
}
