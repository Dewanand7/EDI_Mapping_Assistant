package com.example.edimapping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

public final class AnthropicMappingAdvisor {
    private static final URI MESSAGES_ENDPOINT = URI.create("https://api.anthropic.com/v1/messages");
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient;

    public AnthropicMappingAdvisor() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .build();
    }

    /**
     * Suggest mappings using Anthropic Claude API
     */
    public List<Map<String, String>> suggestMappings(String apiKey, String mapspec, String sourceSample, String targetSample) {
        if (apiKey == null || apiKey.isBlank()) {
            return fallbackSuggestions(mapspec, sourceSample);
        }

        try {
            String response = callAnthropicApi(apiKey, mapspec, sourceSample, targetSample);
            return parseMappingSuggestions(response);
        } catch (Exception e) {
            System.err.println("Anthropic API error, falling back to heuristics: " + e.getMessage());
            return fallbackSuggestions(mapspec, sourceSample);
        }
    }

    /**
     * Call Anthropic Claude API with mapping suggestions prompt
     */
    private String callAnthropicApi(String apiKey, String mapspec, String sourceSample, String targetSample) 
            throws IOException, InterruptedException {
        String prompt = String.format("""
                You are an enterprise data mapping analyst. Analyze the mapping specification, source sample, and target sample.
                Return ONLY valid JSON (no markdown, no code blocks, just JSON) with this exact structure:
                {
                  "mappings": [
                    {
                      "targetField": "field_name",
                      "sourceField": "source_field_or_path",
                      "transformation": "direct|convert_date|concat|hardcode|condition|numeric|uppercase|lowercase",
                      "required": "Y",
                      "defaultValue": "",
                      "confidence": 85,
                      "notes": "explanation"
                    }
                  ]
                }

                Mapping Specification:
                %s

                Source Sample:
                %s

                Target Sample:
                %s
                
                Analyze and provide mapping suggestions.
                """, truncate(mapspec, 4000), truncate(sourceSample, 4000), truncate(targetSample, 4000));

        String body = String.format("""
                {
                  "model": "claude-opus-4-1-20250805",
                  "max_tokens": 2000,
                  "messages": [
                    {
                      "role": "user",
                      "content": %s
                    }
                  ]
                }
                """, jsonString(prompt));

        HttpRequest request = HttpRequest.newBuilder(MESSAGES_ENDPOINT)
                .timeout(Duration.ofSeconds(90))
                .header("content-type", "application/json")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Anthropic API error: " + response.statusCode() + " - " + response.body());
        }

        // Extract the text content from the response
        try {
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode content = root.path("content").get(0).path("text");
            return content.asText();
        } catch (Exception e) {
            return response.body();
        }
    }

    /**
     * Parse mapping suggestions from API response
     */
    private List<Map<String, String>> parseMappingSuggestions(String response) {
        List<Map<String, String>> mappings = new ArrayList<>();

        try {
            // Try to extract JSON from response
            String jsonStr = response;
            if (response.contains("{")) {
                jsonStr = response.substring(response.indexOf("{"));
                if (response.contains("}")) {
                    jsonStr = jsonStr.substring(0, jsonStr.lastIndexOf("}") + 1);
                }
            }

            JsonNode root = objectMapper.readTree(jsonStr);
            JsonNode mappingsArray = root.path("mappings");

            if (mappingsArray.isArray()) {
                for (JsonNode mapping : mappingsArray) {
                    Map<String, String> m = new HashMap<>();
                    m.put("targetField", mapping.path("targetField").asText(""));
                    m.put("sourceField", mapping.path("sourceField").asText(""));
                    m.put("transformation", mapping.path("transformation").asText("direct"));
                    m.put("required", mapping.path("required").asText("N"));
                    m.put("defaultValue", mapping.path("defaultValue").asText(""));
                    m.put("confidence", String.valueOf(mapping.path("confidence").asInt(50)));
                    m.put("notes", mapping.path("notes").asText(""));
                    if (!m.get("targetField").isEmpty()) {
                        mappings.add(m);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error parsing AI suggestions: " + e.getMessage());
        }

        return mappings;
    }

    /**
     * Fallback heuristic-based suggestions when API is unavailable
     */
    private List<Map<String, String>> fallbackSuggestions(String mapspec, String sourceSample) {
        List<Map<String, String>> suggestions = new ArrayList<>();

        // Parse mapspec for basic suggestions
        String[] specLines = mapspec.split("\n");
        for (String line : specLines) {
            if (line.trim().isEmpty() || line.startsWith("Source Field")) continue;

            String[] parts = line.split(",");
            if (parts.length >= 2) {
                Map<String, String> suggestion = new HashMap<>();
                suggestion.put("sourceField", parts[0].trim());
                suggestion.put("targetField", parts[1].trim());
                suggestion.put("transformation", parts.length > 2 ? parts[2].trim() : "direct");
                suggestion.put("required", parts.length > 3 ? parts[3].trim() : "N");
                suggestion.put("defaultValue", parts.length > 4 ? parts[4].trim() : "");
                suggestion.put("confidence", "40");
                suggestion.put("notes", "Fallback suggestion - review recommended");
                suggestions.add(suggestion);
            }
        }

        return suggestions;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return "";
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private String jsonString(String value) {
        if (value == null) return "\"\"";
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t") + "\"";
    }
}
