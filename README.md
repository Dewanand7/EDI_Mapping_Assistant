# AI-Assisted Mapping Automation Prototype

A comprehensive mapping automation prototype that leverages AI and intelligent heuristics to generate data transformations between multiple formats (XML, EDI, JSON, CSV, DFF, PFF) with support for complex business rules.

## 🎯 Quick Start

### Browser UI (No Server Required)
```bash
# Static HTML interface
open index.html

# React prototype with AI integration
open react-prototype.html
```

### Python REST API
```bash
# Install dependencies
pip install -r requirements.txt

# Set API key
export ANTHROPIC_API_KEY=sk-ant-...

# Start server
python api_server.py
# API available at http://localhost:5000
```

### Java Backend
```bash
# Build project
mvn clean package

# Run sample transformation
mvn exec:java

# Or with custom files
mvn exec:java -Dexec.args="data/sample-810.edi data/mapping-spec.csv target/output.json target/intermediate.xml"
```

## 📋 Features

### Input Processing
- ✅ **Mapping Specifications**: CSV/TSV or pasted Excel rows
- ✅ **Source Files**: EDI (X12/EDIFACT), XML, JSON, CSV, DFF, PFF formats
- ✅ **Target Samples**: XML, JSON, EDI, CSV, DFF, PFF formats
- ✅ **Automatic Format Detection**: Or manual override

### AI-Powered Suggestions
- ✅ **Anthropic Claude Integration**: Smart mapping recommendations
- ✅ **Fallback Heuristics**: Works without API key
- ✅ **Confidence Scoring**: See how confident each suggestion is
- ✅ **Analyst Review**: Edit and approve recommendations

### Advanced Transformations
- ✅ **Direct Mapping**: Pass-through without modification
- ✅ **Date Formatting**: MMDDYYYY ↔ YYYY-MM-DD, YYYYMMDD, ISO formats, UTC timestamps
- ✅ **Numeric Conversion**: Automatic type detection (Integer, BigDecimal)
- ✅ **Concatenation**: Combine multiple fields with separators
- ✅ **Conditional Logic**: If-then-else expressions
- ✅ **Text Normalization**: Uppercase, lowercase, trim, escape
- ✅ **Hardcoded Values**: Static values for required fields
- ✅ **XPath Navigation**: XML field extraction and mapping
- ✅ **Default Handling**: Fallback values when source is missing

### Format Conversions
```
Supported bidirectional conversions:
- XML ↔ JSON       - XML ↔ EDI        - JSON ↔ JSON
- JSON ↔ CSV       - EDI ↔ EDI        - CSV ↔ DFF
- XML ↔ XML        - EDI ↔ JSON       - PFF ↔ DFF
```

### Export Options
- ✅ **Pseudo-Code**: Human-readable transformation logic
- ✅ **JSON Metadata**: Machine-readable mapping definitions
- ✅ **XML Metadata**: Exchange format for mapping specs
- ✅ **Smooks Configuration**: Auto-generated EDI/PFF parsing config
- ✅ **Expected Output**: Generated in target format

## 🏗️ Architecture

```
┌──────────────────────────────────────┐
│      Browser Interface               │
│  • HTML/JS/CSS UI                    │
│  • File upload & paste               │
│  • Real-time preview                 │
└──────────────────────────────────────┘
              ↓
┌──────────────────────────────────────┐
│    REST API Backend (Python Flask)   │
│  • Format detection & parsing        │
│  • Anthropic API integration         │
│  • Fallback heuristics               │
│  • Export generation                 │
└──────────────────────────────────────┘
              ↓
┌──────────────────────────────────────┐
│    Transformation Engine (Java)      │
│  • UniversalFormatConverter          │
│  • TransformationEngine              │
│  • Smooks EDI parser                 │
│  • ExcelMapspecLoader                │
└──────────────────────────────────────┘
```

## 📁 Project Structure

```
.
├── index.html                    # Browser-based UI (static)
├── react-prototype.html          # React prototype with AI
├── app.js                        # Browser logic and field parsing
├── styles.css                    # UI styling
├── api_server.py                 # Flask REST API backend
├── pom.xml                       # Maven configuration
├── requirements.txt              # Python dependencies
├── .env.example                  # Environment configuration template
│
├── src/main/java/com/example/edimapping/
│   ├── MappingApiController.java              # REST API endpoints
│   ├── UniversalFormatConverter.java          # Format parsing & serialization
│   ├── TransformationEngine.java              # Transformation rules engine
│   ├── AnthropicMappingAdvisor.java           # AI integration
│   ├── ExcelMapspecLoader.java                # Excel workbook loading
│   ├── EdiMappingApplication.java             # CLI entry point
│   ├── SmooksEdiParser.java                   # EDI parsing with Smooks
│   ├── TransformationEngine.java              # Core transformation logic
│   ├── DataFormat.java                        # Format enumeration
│   ├── MappingRule.java                       # Mapping rule definition
│   ├── ApprovedMapping.java                   # User-approved mapping
│   ├── X12Document.java                       # X12 EDI document model
│   └── ...other utility classes
│
├── src/main/resources/
│   └── smooks-config.xml                      # Smooks EDI configuration
│
├── data/
│   ├── sample-810.edi                         # Sample X12 invoice
│   ├── mapping-spec.csv                       # Sample mapping specification
│   └── asos-confirm-sample.gex                # Sample source file
│
├── IMPLEMENTATION_GUIDE.md                    # Detailed implementation guide
└── README.md                                  # This file
```

## 🚀 Usage Examples

### Example 1: EDI to JSON (Browser)

1. **Load Sample Data**
   - Click "Load Sample" button
   - System loads EDI invoice sample

2. **Generate Recommendations**
   - Click "Generate Mapping Logic" button
   - System parses EDI and generates field suggestions
   - Shows source/target field counts and confidence scores

3. **Review Mappings**
   - Scroll to "Analyst Review Queue" section
   - Edit transformation rules as needed
   - Approve high-confidence mappings

4. **Export**
   - Scroll to "Export" section
   - Review generated logic in multiple formats
   - Copy JSON, XML, or pseudo-code

### Example 2: API-Driven Transformation

```python
import requests

API_URL = "http://localhost:5000"

# 1. Parse source file
response = requests.post(f"{API_URL}/api/mappings/parse", json={
    "content": open("input.edi").read(),
    "format": "edi"
})
source_fields = response.json()["fields"]

# 2. Get AI suggestions
response = requests.post(f"{API_URL}/api/mappings/suggest", json={
    "mapspec": "BIG02,PurchaseOrderNumber,Direct,Y,\n",
    "sourceContent": open("input.edi").read(),
    "targetContent": open("expected.json").read()
})
suggestions = response.json()["suggestions"]

# 3. Export as pseudo-code
response = requests.post(f"{API_URL}/api/mappings/export", json={
    "mappings": suggestions,
    "exportFormat": "pseudo-code",
    "sourceFormat": "edi",
    "targetFormat": "json"
})
print(response.json()["output"])
```

### Example 3: Excel Mapspec Loading (Java)

```java
// Load mapping specification from Excel
List<Map<String, String>> mappings = 
    ExcelMapspecLoader.loadMappings("mapping-spec.xlsx");

// Load record layout for positional files
List<Map<String, Object>> layout = 
    ExcelMapspecLoader.loadRecordLayout(
        "mapping-spec.xlsx", 
        "RecordLayout"
    );

// Transform using loaded specs
TransformationEngine engine = new TransformationEngine();
Object sourceData = new UniversalFormatConverter()
    .parse(sourceContent, DataFormat.EDI);

List<ApprovedMapping> approvedMappings = 
    mappings.stream()
        .map(m -> new ApprovedMapping(
            m.get("targetField"),
            null,
            m.get("sourceField"),
            null,
            m.get("rule"),
            m.get("mandatory"),
            m.get("default"),
            50
        ))
        .toList();

Object result = engine.transform(sourceData, approvedMappings, "json");
```

## 🔧 Configuration

### Environment Variables
```bash
# Required for AI suggestions
export ANTHROPIC_API_KEY=sk-ant-...

# Optional: API server settings
export FLASK_ENV=production
export API_PORT=5000
```

### Smooks Configuration
Edit `src/main/resources/smooks-config.xml` for EDI parsing:
```xml
<edi:parser 
    segmentTerminator="~"
    dataElementSeparator="*"
    compositeDataElementSeparator=":"
    escapeCharacter="?"/>
```

## 📊 Supported Data Formats

### EDI (Electronic Data Interchange)
- X12 standard (870, 810, 850, etc.)
- EDIFACT format
- Composite elements with separators
- Segment-based parsing

### XML (eXtensible Markup Language)
- Namespace support
- XPath-based field extraction
- Attribute and element mapping
- Nested structure preservation

### JSON (JavaScript Object Notation)
- Nested object/array handling
- Path notation: `obj.array[0].field`
- Type preservation (string, number, boolean)

### CSV (Comma-Separated Values)
- Header-based column identification
- Configurable delimiters
- Quoted field support

### DFF (Delimited Flat File)
- Pipe-separated fields (`field1|field2|field3`)
- Custom delimiter support
- Line-by-line parsing

### PFF (Positional Flat File)
- Fixed-width field definitions
- Automatic field boundary detection
- Position and length extraction

## 🧪 Testing & Examples

### Run Sample Transformation
```bash
mvn exec:java -Dexec.mainClass="com.example.edimapping.EdiMappingApplication"
```

### Test Format Detection
```python
curl -X POST http://localhost:5000/api/formats/detect \
  -H "Content-Type: application/json" \
  -d '{"content": "{\"key\": \"value\"}"}'
```

### Test Field Parsing
```bash
curl -X POST http://localhost:5000/api/mappings/parse \
  -H "Content-Type: application/json" \
  -d '{
    "content": "ISA*00*...*~",
    "format": "edi"
  }'
```

## 🔐 Security Considerations

⚠️ **IMPORTANT**: Never expose API keys in browser code!

**Recommended Approach:**
1. Store Anthropic API key on server (environment variable)
2. Browser calls your backend REST API
3. Backend proxies calls to Anthropic with secure authentication
4. Return only relevant data to browser

```python
# ✅ SECURE: Server-side integration
@app.route('/api/mappings/suggest', methods=['POST'])
def suggest_mappings():
    api_key = os.getenv('ANTHROPIC_API_KEY')  # From server env
    # ... call Anthropic API
```

```javascript
// ❌ INSECURE: Don't do this!
const response = await fetch('https://api.anthropic.com/v1/messages', {
    headers: {
        'x-api-key': process.env.ANTHROPIC_API_KEY  // Exposed to browser!
    }
});
```

## 📈 Performance Tips

- **Batch Processing**: Process multiple records in single call
- **Format Specification**: Pre-specify format for large files (faster than detection)
- **Caching**: Cache parsed schemas for repeated use
- **API Rate Limiting**: Implement backoff for rate limits

## 🐛 Troubleshooting

### Format Not Detected
- Ensure content has proper format markers
- XML: starts with `<`
- JSON: starts with `{` or `[`
- EDI: contains `*` and `~`
- Use explicit format parameter

### Low Mapping Confidence
- Provide more complete mapping specifications
- Include representative sample data
- Use Anthropic API for better suggestions

### Date Conversion Issues
- Verify date format in mapping spec matches source data
- Common formats: MMDDYYYY, YYYYMMDD, YYYY-MM-DD
- Check timezone requirements (UTC vs. local)

### Excel Loading Errors
- Ensure columns are properly named (flexible matching)
- Use `.xlsx` format (not `.xls`)
- Check for blank rows at end of data

## 📚 Documentation

- **[IMPLEMENTATION_GUIDE.md](IMPLEMENTATION_GUIDE.md)** - Detailed technical guide
- **[API Reference](#api-endpoints)** - REST API documentation
- **[Code Examples](#usage-examples)** - Usage scenarios

## 🛣️ Roadmap

- [ ] WebSocket support for streaming transformations
- [ ] Advanced XSLT template library
- [ ] Mapping version control and audit trails
- [ ] Performance profiling dashboard
- [ ] Multi-threaded transformation engine
- [ ] Custom validation rules
- [ ] Mapping templates and patterns
- [ ] Enterprise system integration (Salesforce, SAP, etc.)

## 📝 License

This implementation is provided as-is for enterprise data integration use cases.

## 🤝 Support

For issues or questions:
1. Check [Troubleshooting](#troubleshooting) section
2. Review sample files in `data/` directory
3. Enable debug logging
4. Check browser console for errors
5. Review API response details in network tab

## Generic Java Mapping Layer

The Java implementation includes a generic layer for future mapping flows:

- `DataFormat`: XML, JSON, EDI, CSV, DFF, PFF, and unknown.
- `ApprovedMapping`: analyst-approved mapping metadata.
- `TargetOutputGenerator`: creates expected output in the requested format.
- `XmlMappingTools`: XPath extraction and XSLT transformation helpers.
- `MappingAutomationFlow`: facade showing where Smooks parsing feeds rule evaluation and target generation.
- `MappingAutomationDemoApplication`: runnable sample for source-to-target output generation.
- `AnthropicMappingAdvisor`: server-side Anthropic Messages API client for AI mapping suggestions.
- `AnthropicMappingAdvisorCli`: command-line wrapper for mapspec + source-file analysis.

Example commands after Java compile:

```powershell
java -cp target\check com.example.edimapping.MappingAutomationDemoApplication xml json
java -cp target\check com.example.edimapping.MappingAutomationDemoApplication edi xml
java -cp target\check com.example.edimapping.MappingAutomationDemoApplication json edi
```

Smooks is used where it is strongest:

- EDI parsing and EDI normalization.
- Fixed-width positional flat-file parsing.
- Delimited enterprise flat-file parsing.

Native Java XML/JSON parsing, XPath, and XSLT are used when XML/JSON mapping is simpler or when mapspec rules include complex XPath/XSLT logic.

Server-side AI suggestion example:

```powershell
java -cp target\check com.example.edimapping.AnthropicMappingAdvisorCli "<ANTHROPIC_API_KEY>" data/mapping-spec.csv data/sample-810.edi xml
```

## ASOS Excel Mapspec Loader

Your sample workbook is a GEX-to-XML mapspec:

```text
Map_BookingConfirmation_GEX_to_XML_ASOS.xlsx
```

The Java loader reads:

- `Mapping` sheet: target XML elements and GEX mapping rules.
- `SOHEAD Record` sheet: fixed-width SOHEAD field layout.
- `SOPO Record` sheet: fixed-width SOPO field layout.

Run the extractor:

```powershell
mvn compile exec:java -Dexec.mainClass=com.example.edimapping.AsosMapspecExportApplication -Dexec.args="C:\Users\dewanand\OneDrive - Default Directory\Resources\MaerskTask\ORACLE\LNS\ASOS\BOOKING\Map_BookingConfirmation_GEX_to_XML_ASOS.xlsx target/generated/asos-mapspec"
```

Generated files:

- `target/generated/asos-mapspec/asos-normalized-mapping.csv`
- `target/generated/asos-mapspec/gex-record-layout.json`
- `target/generated/asos-mapspec/smooks-sohead-fixed-length.xml`
- `target/generated/asos-mapspec/smooks-sopo-fixed-length.xml`

The generated Smooks fixed-length configs are built from the workbook record-layout tabs. They use the Smooks fixed-length reader namespace:

```xml
xmlns:fl="https://www.smooks.org/xsd/smooks/fixed-length-1.4.xsd"
```

## Positional Flat File To XML

For the ASOS booking confirmation flow, use this executable path. It reads the Excel mapspec, parses the mixed positional flat file records, and creates the target XML.

```powershell
mvn compile exec:java -Dexec.mainClass=com.example.edimapping.AsosPositionalToXmlApplication -Dexec.args="C:\Users\dewanand\OneDrive - Default Directory\Resources\MaerskTask\ORACLE\LNS\ASOS\BOOKING\Map_BookingConfirmation_GEX_to_XML_ASOS.xlsx data/asos-confirm-sample.gex target/generated/asos-booking-confirmation.xml"
```

For repeatable comparison against an expected XML timestamp, pass the fourth argument:

```powershell
mvn compile exec:java -Dexec.mainClass=com.example.edimapping.AsosPositionalToXmlApplication -Dexec.args="C:\Users\dewanand\OneDrive - Default Directory\Resources\MaerskTask\ORACLE\LNS\ASOS\BOOKING\Map_BookingConfirmation_GEX_to_XML_ASOS.xlsx C:\Users\dewanand\OneDrive - Default Directory\Resources\MaerskTask\ORACLE\LNS\ASOS\BOOKING\CONFIRM_FROM_SHIPPER_SGH0000107253_MANUAL.txt target/generated/asos-booking-confirmation.xml 2024-02-23T16:59:18Z"
```

This path handles:

- Any fixed-width record with a workbook layout sheet named `<RECORD> Record`, such as `SOHEAD Record`, `SOPO Record`, `CSHEAD Record`, or `CSVES Record`.
- Direct field mappings such as `SOHEAD_ORIGCTRY`.
- Concatenation rules such as `SOHEAD_SOCITY + SOHEAD_SONUMBER`.
- Hardcoded values such as `Hardcode "Maersk"`.
- Booking date formatting to `YYYY-MM-DD`.
- Carrier service and status rules from the mapspec.
- ASOS target XML namespace declarations.
- Mapspec typo correction from `<consigmentId>` to output `<consignmentId>`.

Your attached PPF and XML examples do not look like a matched pair: the PPF contains `SGH0000107253` and PO values `20052200666400/401/402`, while the XML contains `YAX0003810483`, `50743571/572`, `KWA`, and `2023-12-15`. Use them as format examples unless you have the exact corresponding input/output pair for value-by-value validation.

### Future Mapspec Pattern

The implementation now supports mapspecs like the shipped-status example in the screenshot:

- `<Shipment>` grouping can be driven by text such as `Create a new <Shipment> group whenever is a new value for SOPO_PONUMBER`.
- Field references are generic `RECORD_FIELD` tokens, so mappings can use `CSHEAD_ORIGCTRY`, `CSVES_LOADCITY`, `CSVES_ETD`, `SOHEAD_ORIGDATE`, and future record names without code changes.
- Output remains XML only for this ASOS flow.
- Smooks fixed-length config files are generated for every workbook record layout sheet.
- Runtime transformation handles direct fields, hardcoded constants, concatenation, simple `if FIELD = "value" then "output"` rules, `YYYY-MM-DD` date formatting, and UTC timestamp formatting from `CSVES_ETD`.

## Suggested Demo Flow

1. Click **Load Sample**.
2. Review the generated field mappings.
3. Edit a source field or transformation rule.
4. Approve or unapprove rows.
5. Copy the generated logic or JSON from the export section.

## Export Formats

The browser prototype now produces five export panes after analyst approval:

- **Generated Logic**: readable pseudo-code for transformation review.
- **Mapping JSON**: structured mapping metadata for downstream automation.
- **Mapping XML**: XML representation of approved mappings.
- **Smooks Config**: generated template when the source looks like EDI or positional/fixed-width flat file.
- **Expected Output**: generated preview in the selected target format.

Supported output previews:

- XML
- JSON
- EDI
- CSV
- DFF, delimited flat file
- PFF, positional fixed-width flat file

Supported flow examples:

- XML to XML
- XML to EDI
- EDI to XML
- XML to JSON
- JSON to XML
- EDI to JSON
- EDI to EDI
- JSON to JSON
- CSV/DFF/PFF to XML, JSON, EDI, CSV, DFF, or PFF

Smooks output is generated for:

- EDI input: creates a Smooks EDI parser configuration with mapping comments.
- Positional or flat-file input: creates a Smooks fixed-length reader template with mapping comments.

For JSON or XML source files, the app keeps Smooks optional and exports only the mapping metadata because native JSON/XML parsing is usually enough.

## Prototype Scope

The browser version uses deterministic client-side automation to simulate the mapping assistant workflow. The Smooks version demonstrates how the same idea can be implemented in a Java integration stack. A production version could add:

- Excel `.xlsx` parsing.
- AI model-based mapping recommendations.
- Trading partner knowledge base.
- EDI schema validation.
- Human approval workflow.
- Export to MuleSoft, Boomi, Sterling, XSLT, SQL, or custom transformation code.
