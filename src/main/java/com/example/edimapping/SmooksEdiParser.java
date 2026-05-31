package com.example.edimapping;

import org.smooks.Smooks;
import org.smooks.io.sink.StringSink;
import org.smooks.io.source.StringSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class SmooksEdiParser {
    private final String configResource;

    public SmooksEdiParser(String configResource) {
        this.configResource = configResource;
    }

    public String parseToXml(String edi) throws IOException {
        try (InputStream config = getClass().getResourceAsStream(configResource)) {
            if (config == null) {
                throw new IllegalArgumentException("Missing Smooks config resource: " + configResource);
            }

            try (Smooks smooks = new Smooks(config)) {
                StringSink result = new StringSink();
                smooks.filterSource(new StringSource(edi), result);
                return result.getResult();
            } catch (Exception exception) {
                throw new IOException("Smooks failed to parse EDI payload", exception);
            }
        }
    }

    public byte[] parseToXmlBytes(String edi) throws IOException {
        return parseToXml(edi).getBytes(StandardCharsets.UTF_8);
    }
}
