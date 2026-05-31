# AI-Assisted Mapping Automation Prototype - Implementation Guide

## Overview

This is a comprehensive mapping automation prototype that uses AI (Claude Anthropic) and intelligent heuristics to:
- Suggest data mappings between source and target formats
- Support multiple data formats (XML, EDI, JSON, CSV, DFF, PFF)
- Handle complex transformations (date formatting, concatenation, conditional logic, XPath, XSLT)
- Generate transformation logic in multiple output formats

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    Browser Interface                        │
│  - Upload/paste mapping specs, source, target files         │
│  - Review and edit mapping recommendations                  │
│  - Export transformation logic                              │
└─────────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────────┐
│                  REST API Backend                           │
│  - MappingApiController.java                                │
│  - Handles file parsing, transformation, validation         │
└─────────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────────┐
│              Transformation Pipeline                        │
│                                                             │
│  ┌────────────────────────────────────────────────────┐    │
│  │ Input (Any Format)                                 │    │
│  │ ↓                                                  │    │
│  │ UniversalFormatConverter.parse()                   │    │
│  │ ↓                                                  │    │
│  │ TransformationEngine.transform()                   │    │
│  │ ├─ Direct mapping                                  │    │
│  │ ├─ Date formatting (MMDDYYYY ↔ YYYY-MM-DD, etc)   │    │
│  │ ├─ Concatenation & grouping                        │    │
│  │ ├─ Numeric & type conversion                       │    │
│  │ ├─ UTC timestamp formatting                        │    │
│  │ ├─ Conditional logic evaluation                    │    │
│  │ ├─ XPath/XML navigation                            │    │
│  │ └─ Hardcoded values & defaults                     │    │
│  │ ↓                                                  │    │
│  │ UniversalFormatConverter.serialize()               │    │
│  │ ↓                                                  │    │
│  │ Output (Requested Format)                          │    │
│  └────────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────────┐
│           Supporting Components                             │
│                                                             │
│  - AnthropicMappingAdvisor: AI-powered suggestions          │
│  - ExcelMapspecLoader: Read Excel workbooks                 │
│  - Smooks Integration: EDI parsing & generation             │
│  - XmlMappingTools: XML manipulation utilities              │
│  - JsonWriter: JSON serialization                           │
└─────────────────────────────────────────────────────────────┘
```

## Key Classes

### MappingApiController
RESTful API for all mapping operations:
- `suggestMappings()` - Get AI-powered mapping suggestions
- `parseFields()` - Parse any format and extract fields
- `transform()` - Apply mappings and convert formats
- `validateMappings()` - Check mapping validity
- `loadExcelMapspec()` - Import Excel specifications
- `exportMappings()` - Export in JSON, XML, pseudo-code, or Smooks format

### UniversalFormatConverter
Handles parsing and serialization of all supported formats:
- XML (with XPath support)
- JSON (nested structure preservation)
- EDI (X12/EDIFACT with segment parsing)
- CSV (header-based parsing)
- DFF - Delimited Flat File (pipe-separated)
- PFF - Positional Flat File (fixed-width)

### TransformationEngine
Advanced transformation rules engine supporting:
- **Direct Mapping**: Pass-through without modification
- **Date Formatting**: Convert between date formats
  - MMDDYYYY ↔ YYYY-MM-DD
  - YYYYMMDD ↔ ISO formats
  - UTC timestamp generation
- **Concatenation**: Combine multiple fields
- **Numeric Conversion**: Convert to BigDecimal/Long with validation
- **Text Normalization**: Uppercase, lowercase, trim
- **Conditional Logic**: If-then-else expressions
- **Type Coercion**: Automatic type detection and conversion

### AnthropicMappingAdvisor
AI-powered mapping suggestions using Claude:
- Analyzes mapping specs, source, and target samples
- Returns confidence scores for suggestions
- Falls back to heuristic suggestions if API unavailable
- Parses AI responses into actionable mappings

### ExcelMapspecLoader
Reads mapping specifications and record layouts from Excel:
- Flexible column name detection
- Support for record layout sheets with positions and lengths
- Load specific sheets or entire workbooks

## Supported Transformations

### Format-to-Format Conversions
- XML ↔ XML (including XPath)
- XML ↔ JSON
- XML ↔ EDI
- EDI ↔ EDI
- EDI ↔ JSON
- JSON ↔ JSON
- JSON ↔ CSV
- CSV ↔ CSV
- CSV ↔ DFF
- CSV ↔ PFF
- PFF ↔ DFF

### Transformation Rules
```
direct                          # Pass source value to target
hardcode "value"                # Use hardcoded value
concat({field1}|{field2})       # Concatenate multiple fields
if condition then value         # Conditional transformation
convert_date MMDDYYYY YYYY-MM-DD # Date format conversion
numeric                         # Convert to number
decimal                         # Convert to BigDecimal
uppercase                       # Convert to uppercase
lowercase                       # Convert to lowercase
trim                            # Remove whitespace
utc_timestamp                   # Generate UTC timestamp
```

## Browser UI Features

### Step 1: Inputs
- **Mapping Spec**: Paste or upload CSV/TSV with mapping definitions
- **Sample Input**: Paste or upload source file (EDI, XML, JSON, CSV, DFF, PFF)
- **Expected Output**: Paste or upload target file
- **Format Detection**: Automatic format detection with override options

### Step 2: Analysis
- Display field counts from all three inputs
- Show average confidence of recommendations
- Provide real-time parsing feedback

### Step 3: Review
- Table view of all recommendations
- Edit individual mappings
- Approve/reject recommendations
- Track confidence scores
- Mark fields as required or optional

### Step 4: Export
- **Generated Logic**: Pseudo-code for transformation engine
- **Mapping JSON**: Export approved mappings as JSON metadata
- **Mapping XML**: Export as XML metadata
- **Smooks Config**: Auto-generated Smooks configuration for EDI/PFF
- **Expected Output**: Generated in selected target format

## REST API Endpoints

```bash
POST /api/mappings/suggest
  Body: { apiKey, mapspec, sourceContent, targetContent, sourceFormat, targetFormat }
  Returns: { suggestions, timestamp }

POST /api/mappings/parse
  Body: { content, format }
  Returns: { fields, count, format }

POST /api/mappings/transform
  Body: { sourceContent, sourceFormat, targetFormat, mappings }
  Returns: { output, sourceFormat, targetFormat }

POST /api/mappings/validate
  Body: { sourceContent, targetContent, mappings, sourceFormat }
  Returns: { validationResults, totalChecked, issues }

POST /api/mapspec/load-excel
  Body: { filePath }
  Returns: { mappings, count }

POST /api/mappings/export
  Body: { mappings, sourceFormat, targetFormat, exportFormat }
  Returns: { output, format }
```

## Usage Examples

### Example 1: EDI to XML Transformation
```javascript
// 1. Load mapping spec from CSV
const spec = `
Source Field,Target Field,Rule,Mandatory,Default
BIG02,PurchaseOrderNumber,Direct,Y,
BIG01,InvoiceDate,Convert MMDDYYYY to YYYY-MM-DD,Y,
N102,SupplierName,Direct,Y,
IT102,Quantity,Numeric direct,Y,0
IT104,UnitPrice,Numeric direct,Y,0
`;

// 2. Provide source EDI
const source = `ISA*00*...*BIG*04272026*...~`;

// 3. Get AI suggestions
const suggestions = await fetch('/api/mappings/suggest', {
  method: 'POST',
  body: JSON.stringify({
    apiKey: 'sk-ant-...',
    mapspec: spec,
    sourceContent: source,
    sourceFormat: 'edi',
    targetFormat: 'xml'
  })
});

// 4. Transform with approved mappings
const result = await fetch('/api/mappings/transform', {
  method: 'POST',
  body: JSON.stringify({
    sourceContent: source,
    sourceFormat: 'edi',
    targetFormat: 'xml',
    mappings: approvedMappings
  })
});
```

### Example 2: Excel Mapspec Loading
```java
// Load mappings from Excel workbook
List<Map<String, String>> mappings = 
    ExcelMapspecLoader.loadMappings("mapping-spec.xlsx");

// Load record layout for positional files
List<Map<String, Object>> layout = 
    ExcelMapspecLoader.loadRecordLayout("mapping-spec.xlsx", "RecordLayout");
```

### Example 3: Complex Date Formatting
```
Transformation: "Convert date MMDDYYYY to ISO format"
Source Value: 04272026
Result: 2026-04-27
```

## Installation & Setup

### Prerequisites
- Java 17+
- Maven 3.8+
- Node.js (for browser if not using static HTML)

### Build
```bash
mvn clean package
```

### Run Java Application
```bash
mvn exec:java -Dexec.mainClass="com.example.edimapping.EdiMappingApplication"
```

### Open Browser UI
```bash
# Static HTML (no server required)
open index.html

# Or with React prototype
open react-prototype.html
```

## Configuration

### Anthropic API Key
Set environment variable or pass via UI:
```bash
export ANTHROPIC_API_KEY=sk-ant-...
```

### Smooks Configuration
Edit `src/main/resources/smooks-config.xml` for EDI parsing rules:
```xml
<edi:parser segmentTerminator="~"
            dataElementSeparator="*"
            compositeDataElementSeparator=":"
            escapeCharacter="?"/>
```

## Advanced Features

### Custom Transformation Rules
Extend `TransformationEngine.applyTransformation()` to add custom logic:
```java
private Object applyTransformation(String sourceValue, ApprovedMapping mapping) {
    String transformation = mapping.transformation();
    
    // Custom rule: my_custom_transform
    if ("my_custom_transform".equals(transformation)) {
        return myCustomLogic(sourceValue);
    }
    
    // ... rest of transformations
}
```

### XPath Support for XML
```java
// Automatic XPath extraction from XML
UniversalFormatConverter converter = new UniversalFormatConverter();
List<Map<String, Object>> fields = converter.parseFields(xmlContent, DataFormat.XML);
// Returns paths like: root.invoice.lines[0].amount
```

### XSLT Transformation
Integration point for custom XSLT processing:
```java
// Can be extended to support XSLT templates
String xsltTransform = "<xsl:stylesheet>...</xsl:stylesheet>";
```

## Troubleshooting

### Format Not Detected
- Ensure content has proper format markers (XML: `<`, JSON: `{`, EDI: `*~`)
- Use explicit format selection in UI

### Mapping Confidence Low
- Add more specific mapping specs
- Provide complete sample data
- Use Anthropic API for AI suggestions

### Date Conversion Errors
- Verify date format in spec matches source data
- Common formats: MMDDYYYY, YYYYMMDD, YYYY-MM-DD

### Excel Load Issues
- Ensure columns are named: Source Field, Target Field, Rule, Mandatory, Default
- Check Excel file format is .xlsx (not .xls)

## Performance Considerations

- **Batch Processing**: Process multiple records in single transform call
- **Format Detection**: Pre-specify format for large files (faster than detection)
- **Caching**: Cache parsed schemas for repeated use
- **API Limits**: Anthropic has rate limits; implement retry logic

## Security Notes

⚠️ **IMPORTANT**: Never expose Anthropic API key in browser!
- Pass API key only server-side via environment variable
- Proxy API calls through backend service
- For production: Use authentication and authorization

## Future Enhancements

- [ ] WebSocket support for real-time streaming transformations
- [ ] Advanced XSLT template library
- [ ] Mapping version control and audit trails
- [ ] Performance profiling and optimization
- [ ] Multi-threaded transformation for large files
- [ ] Custom validation rules engine
- [ ] Mapping templates and reusable patterns
- [ ] Integration with MuleSoft, Talend, etc.

## Support

For issues or questions:
1. Check troubleshooting section above
2. Review sample files in `data/` directory
3. Enable debug logging in `TransformationEngine`
4. Check API response details in browser console

## License

This implementation is provided as-is for enterprise data integration use cases.
