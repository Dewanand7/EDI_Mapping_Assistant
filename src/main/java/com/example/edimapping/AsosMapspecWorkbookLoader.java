package com.example.edimapping;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AsosMapspecWorkbookLoader {
    private final DataFormatter formatter = new DataFormatter(Locale.US);

    public AsosMapspec load(Path workbookPath) throws IOException {
        try (InputStream input = Files.newInputStream(workbookPath);
             Workbook workbook = WorkbookFactory.create(input)) {
            Map<String, List<GexFieldDefinition>> recordLayouts = readRecordLayouts(workbook);
            return new AsosMapspec(
                    readMappingRules(workbook.getSheet("Mapping")),
                    recordLayouts.getOrDefault("SOHEAD", List.of()),
                    recordLayouts.getOrDefault("SOPO", List.of()),
                    recordLayouts
            );
        } catch (Exception exception) {
            throw new IOException("Unable to read ASOS mapspec workbook: " + workbookPath, exception);
        }
    }

    private Map<String, List<GexFieldDefinition>> readRecordLayouts(Workbook workbook) {
        Map<String, List<GexFieldDefinition>> layouts = new LinkedHashMap<>();
        for (Sheet sheet : workbook) {
            String sheetName = sheet.getSheetName();
            if (!sheetName.endsWith(" Record")) {
                continue;
            }
            String recordName = sheetName.substring(0, sheetName.length() - " Record".length()).trim();
            layouts.put(recordName, readRecordLayout(sheet, recordName));
        }
        return layouts;
    }

    private List<AsosMappingRule> readMappingRules(Sheet sheet) {
        if (sheet == null) {
            throw new IllegalArgumentException("Workbook is missing Mapping sheet");
        }

        int headerRowIndex = findHeaderRow(sheet, "Segment");
        List<AsosMappingRule> rules = new ArrayList<>();
        Deque<String> path = new ArrayDeque<>();

        for (int rowIndex = headerRowIndex + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            String segment = value(row, 0);
            String content = value(row, 1);
            String format = value(row, 2);
            String mandatory = value(row, 3);
            String gexMapping = value(row, 4);
            String testingComments = value(row, 5);

            if (segment.isBlank()) {
                continue;
            }

            XmlToken token = XmlToken.parse(segment);
            if (token == null) {
                continue;
            }

            if (token.closing()) {
                pop(path, token.name());
                continue;
            }

            boolean looksLikeContainer = content.isBlank() && format.isBlank() && gexMapping.isBlank();
            if (looksLikeContainer) {
                path.addLast(token.name());
                continue;
            }

            String targetPath = String.join(".", path);
            if (!targetPath.isBlank()) {
                targetPath += ".";
            }
            targetPath += token.name();

            rules.add(new AsosMappingRule(
                    targetPath,
                    token.name(),
                    content,
                    format,
                    mandatory.trim().equalsIgnoreCase("M"),
                    gexMapping,
                    testingComments
            ));
        }

        return rules;
    }

    private List<GexFieldDefinition> readRecordLayout(Sheet sheet, String recordName) {
        if (sheet == null) {
            return List.of();
        }

        List<GexFieldDefinition> fields = new ArrayList<>();
        for (int rowIndex = 4; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            String fieldName = value(row, 1);
            if (fieldName.isBlank()) {
                continue;
            }

            fields.add(new GexFieldDefinition(
                    recordName,
                    value(row, 0),
                    fieldName,
                    intValue(row, 2),
                    value(row, 3),
                    value(row, 4),
                    intValue(row, 5),
                    intValue(row, 10)
            ));
        }

        return fields;
    }

    private int findHeaderRow(Sheet sheet, String expectedFirstCell) {
        for (int rowIndex = 0; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            if (expectedFirstCell.equalsIgnoreCase(value(sheet.getRow(rowIndex), 0))) {
                return rowIndex;
            }
        }
        throw new IllegalArgumentException("Unable to find header row in sheet " + sheet.getSheetName());
    }

    private void pop(Deque<String> path, String name) {
        while (!path.isEmpty()) {
            String removed = path.removeLast();
            if (removed.equals(name)) {
                return;
            }
        }
    }

    private String value(Row row, int cellIndex) {
        if (row == null || row.getCell(cellIndex) == null) {
            return "";
        }
        return formatter.formatCellValue(row.getCell(cellIndex)).trim();
    }

    private int intValue(Row row, int cellIndex) {
        String raw = value(row, cellIndex);
        if (raw.isBlank()) {
            return 0;
        }
        return Integer.parseInt(raw.replaceAll("\\.0$", ""));
    }

    private record XmlToken(String name, boolean closing) {
        static XmlToken parse(String value) {
            String trimmed = value.trim();
            if (!trimmed.startsWith("<") || !trimmed.endsWith(">")) {
                return null;
            }

            boolean closing = trimmed.startsWith("</");
            String name = trimmed
                    .replaceFirst("^</?", "")
                    .replaceFirst("/?>$", "")
                    .trim();

            if (name.isBlank() || name.contains(" ")) {
                return null;
            }

            return new XmlToken(name, closing);
        }
    }
}
