package com.example.edimapping;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class MappingSpecLoader {
    private MappingSpecLoader() {
    }

    public static List<MappingRule> load(Path csvPath) throws IOException {
        List<String> lines = Files.readAllLines(csvPath);
        List<MappingRule> rules = new ArrayList<>();

        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                continue;
            }

            String[] cells = line.split(",", -1);
            if (cells.length < 5) {
                throw new IllegalArgumentException("Invalid mapping row " + (i + 1) + ": " + line);
            }

            rules.add(new MappingRule(
                    cells[0].trim(),
                    cells[1].trim(),
                    cells[2].trim(),
                    "Y".equalsIgnoreCase(cells[3].trim()) || "true".equalsIgnoreCase(cells[3].trim()),
                    cells[4].trim()
            ));
        }

        return rules;
    }
}
