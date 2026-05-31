package com.example.edimapping;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AnthropicMappingAdvisorCli {
    private AnthropicMappingAdvisorCli() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            System.err.println("Usage: java ... AnthropicMappingAdvisorCli <api-key> <mapspec-file> <source-file> <target-format> [model]");
            System.exit(2);
        }

        String apiKey = args[0];
        String mapspec = Files.readString(Path.of(args[1]), StandardCharsets.UTF_8);
        String source = Files.readString(Path.of(args[2]), StandardCharsets.UTF_8);
        DataFormat targetFormat = DataFormat.from(args[3]);
        String model = args.length > 4 ? args[4] : "claude-opus-4-1-20250805";
        DataFormat sourceFormat = detectSourceFormat(source);

        String response = new AnthropicMappingAdvisor(apiKey, model)
                .suggestMappings(mapspec, source, sourceFormat, targetFormat);
        System.out.println(response);
    }

    private static DataFormat detectSourceFormat(String source) {
        String trimmed = source == null ? "" : source.trim();
        if (trimmed.startsWith("<")) {
            return DataFormat.XML;
        }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return DataFormat.JSON;
        }
        if (trimmed.contains("~") || trimmed.matches("(?s).*\\b[A-Z]{2,3}\\*.*")) {
            return DataFormat.EDI;
        }
        if (trimmed.contains("|")) {
            return DataFormat.DFF;
        }
        if (trimmed.matches("(?s)^[A-Z0-9]{6,10}.*")) {
            return DataFormat.PFF;
        }
        return DataFormat.UNKNOWN;
    }
}
