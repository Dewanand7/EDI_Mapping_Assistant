package com.example.edimapping;

import java.io.FileInputStream;
import java.util.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Loads mapping specifications and record layouts from Excel workbooks
 */
public final class ExcelMapspecLoader {
    
    /**
     * Load mappings from Excel workbook
     * Expected format:
     * - First sheet named "Mappings" with columns: Source Field, Target Field, Rule, Mandatory, Default
     * - Optional sheet named "RecordLayout" with record structure information
     */
    public static List<Map<String, String>> loadMappings(String filePath) throws Exception {
        List<Map<String, String>> mappings = new ArrayList<>();
        
        try (FileInputStream file = new FileInputStream(filePath);
             Workbook workbook = new XSSFWorkbook(file)) {
            
            Sheet sheet = workbook.getSheet("Mappings");
            if (sheet == null) {
                sheet = workbook.getSheetAt(0);
            }
            
            if (sheet == null) {
                return mappings;
            }
            
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                return mappings;
            }
            
            // Get column indices
            int sourceIdx = getColumnIndex(headerRow, "Source", "source", "from", "inputfield");
            int targetIdx = getColumnIndex(headerRow, "Target", "target", "to", "outputfield");
            int ruleIdx = getColumnIndex(headerRow, "Rule", "rule", "transformation", "logic");
            int mandatoryIdx = getColumnIndex(headerRow, "Mandatory", "mandatory", "required", "isrequired");
            int defaultIdx = getColumnIndex(headerRow, "Default", "default", "defaultvalue");
            
            // Read data rows
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                String source = getCellValue(row, sourceIdx);
                String target = getCellValue(row, targetIdx);
                
                if (source.isEmpty() || target.isEmpty()) continue;
                
                Map<String, String> mapping = new HashMap<>();
                mapping.put("sourceField", source);
                mapping.put("targetField", target);
                mapping.put("rule", getCellValue(row, ruleIdx));
                mapping.put("mandatory", getCellValue(row, mandatoryIdx));
                mapping.put("default", getCellValue(row, defaultIdx));
                
                mappings.add(mapping);
            }
        }
        
        return mappings;
    }

    /**
     * Load record layout (field definitions with positions and lengths)
     */
    public static List<Map<String, Object>> loadRecordLayout(String filePath, String sheetName) throws Exception {
        List<Map<String, Object>> recordLayout = new ArrayList<>();
        
        try (FileInputStream file = new FileInputStream(filePath);
             Workbook workbook = new XSSFWorkbook(file)) {
            
            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                return recordLayout;
            }
            
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                return recordLayout;
            }
            
            // Get column indices for record layout
            int fieldNameIdx = getColumnIndex(headerRow, "Field", "field", "name", "fieldname");
            int positionIdx = getColumnIndex(headerRow, "Position", "position", "start", "offset");
            int lengthIdx = getColumnIndex(headerRow, "Length", "length", "width", "size");
            int typeIdx = getColumnIndex(headerRow, "Type", "type", "datatype", "format");
            
            // Read data rows
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                String fieldName = getCellValue(row, fieldNameIdx);
                if (fieldName.isEmpty()) continue;
                
                Map<String, Object> layout = new HashMap<>();
                layout.put("fieldName", fieldName);
                layout.put("position", getCellNumericValue(row, positionIdx));
                layout.put("length", getCellNumericValue(row, lengthIdx));
                layout.put("type", getCellValue(row, typeIdx));
                
                recordLayout.add(layout);
            }
        }
        
        return recordLayout;
    }

    /**
     * Load all sheets from workbook
     */
    public static Map<String, List<Map<String, String>>> loadAllSheets(String filePath) throws Exception {
        Map<String, List<Map<String, String>>> allSheets = new LinkedHashMap<>();
        
        try (FileInputStream file = new FileInputStream(filePath);
             Workbook workbook = new XSSFWorkbook(file)) {
            
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                List<Map<String, String>> sheetData = loadSheet(sheet);
                allSheets.put(sheet.getSheetName(), sheetData);
            }
        }
        
        return allSheets;
    }

    private static List<Map<String, String>> loadSheet(Sheet sheet) {
        List<Map<String, String>> data = new ArrayList<>();
        
        Row headerRow = sheet.getRow(0);
        if (headerRow == null) {
            return data;
        }
        
        List<String> headers = new ArrayList<>();
        for (int i = 0; i < headerRow.getLastCellNum(); i++) {
            headers.add(getCellValue(headerRow, i));
        }
        
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;
            
            Map<String, String> rowData = new HashMap<>();
            for (int j = 0; j < headers.size(); j++) {
                rowData.put(headers.get(j), getCellValue(row, j));
            }
            
            // Skip empty rows
            if (rowData.values().stream().anyMatch(v -> !v.isEmpty())) {
                data.add(rowData);
            }
        }
        
        return data;
    }

    private static int getColumnIndex(Row row, String... possibleNames) {
        Set<String> lowerNames = new HashSet<>();
        for (String name : possibleNames) {
            lowerNames.add(name.toLowerCase());
        }
        
        for (int i = 0; i < row.getLastCellNum(); i++) {
            String cellValue = getCellValue(row, i).toLowerCase();
            if (lowerNames.stream().anyMatch(n -> cellValue.contains(n) || n.contains(cellValue))) {
                return i;
            }
        }
        
        return -1;
    }

    private static String getCellValue(Row row, int cellIndex) {
        if (cellIndex < 0 || row == null) {
            return "";
        }
        
        Cell cell = row.getCell(cellIndex);
        if (cell == null) {
            return "";
        }
        
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getDateCellValue().toString();
                } else {
                    yield String.valueOf((long) cell.getNumericCellValue());
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }

    private static long getCellNumericValue(Row row, int cellIndex) {
        if (cellIndex < 0 || row == null) {
            return 0;
        }
        
        Cell cell = row.getCell(cellIndex);
        if (cell == null || cell.getCellType() != CellType.NUMERIC) {
            return 0;
        }
        
        return (long) cell.getNumericCellValue();
    }
}
