# AI Mapping Automation - Examples & Walkthroughs

This document provides detailed examples of common mapping scenarios you can use with the prototype.

## Example 1: EDI to JSON - Purchase Order

### Scenario
Transform an X12 850 (Purchase Order) EDI message into a structured JSON document.

### Source EDI Data
```
ISA*00*          *00*          *12*BUYERCOMPANY     *12*SUPPLIER        *260427*1015*U*00401*000000001*0*T*>~
GS*PO*BUYERCOMPANY*SUPPLIER*20260427*1015*1*X*004010~
ST*850*0001~
BEG*00*SA*PO-12345**20260427~
N1*BY*BUYER INC~
N3*123 MAIN ST~
N4*ANYTOWN*ST*12345~
N1*ST*RECEIVING WAREHOUSE~
PO1*1*100*EA*25.50*VN*SKU-A001*IN*MFG-123~
PO1*2*50*EA*35.75*VN*SKU-B002*IN*MFG-124~
CTT*2~
SE*11*0001~
GE*1*1~
IEA*1*000000001~
```

### Mapping Specification
```
Source Field,Target Field,Rule,Mandatory,Default
BEG03,poNumber,Direct,Y,
BEG05,poDate,Convert MMDDYYYY to YYYY-MM-DD,Y,
N102,buyerName,Direct,Y,
N103,buyerAddress,Direct,N,
N104,buyerCity,Direct,N,
N105,buyerState,Direct,N,
N106,buyerZip,Direct,N,
PO101,lineNumber,Numeric,Y,0
PO102,quantity,Numeric,Y,0
PO103,unit,Direct,Y,EA
PO104,unitPrice,Numeric decimal,Y,0.00
PO106,vendorPartNumber,Direct,N,
PO109,manufacturerPartNumber,Direct,N,
```

### Expected JSON Output
```json
{
  "invoice": {
    "poNumber": "PO-12345",
    "poDate": "2026-04-27",
    "buyer": {
      "name": "BUYER INC",
      "address": "123 MAIN ST",
      "city": "ANYTOWN",
      "state": "ST",
      "zip": "12345"
    },
    "lineItems": [
      {
        "lineNumber": 1,
        "quantity": 100,
        "unit": "EA",
        "unitPrice": 25.50,
        "vendorPartNumber": "SKU-A001",
        "manufacturerPartNumber": "MFG-123"
      },
      {
        "lineNumber": 2,
        "quantity": 50,
        "unit": "EA",
        "unitPrice": 35.75,
        "vendorPartNumber": "SKU-B002",
        "manufacturerPartNumber": "MFG-124"
      }
    ]
  }
}
```

### Step-by-Step Walkthrough

1. **Browser UI**
   - Open `index.html` in your browser
   - Set "Output Format" to "JSON"

2. **Input Data**
   - Paste the EDI source above in "Sample Input" section
   - Paste the mapping spec in "Mapping Spec" section
   - Paste the expected JSON output in "Expected Output" section

3. **Generate**
   - Click "Generate Mapping Logic" button
   - System analyzes all three inputs

4. **Review**
   - Scroll to "Analyst Review Queue"
   - Verify date conversion from MMDDYYYY to YYYY-MM-DD
   - Approve high-confidence mappings (70%+)

5. **Export**
   - Scroll to "Export" section
   - Review "Generated Logic" pseudo-code
   - Copy "Mapping JSON" for use in transformation engine

---

## Example 2: CSV to XML - Customer Records

### Scenario
Transform customer data from CSV format to an XML structure for import into CRM system.

### Source CSV Data
```csv
customerId,firstName,lastName,emailAddress,phoneNumber,createdDate,accountBalance
CUST-001,John,Smith,john.smith@example.com,555-1234,04272020,1500.00
CUST-002,Jane,Johnson,jane.j@example.com,555-5678,04282020,2500.50
CUST-003,Bob,Williams,bob.w@example.com,555-9012,04292020,0.00
```

### Mapping Specification
```
Source Field,Target Field,Rule,Mandatory,Default
customerId,customer@id,Direct,Y,
firstName,firstName,Direct,Y,
lastName,lastName,Direct,Y,
emailAddress,contact/email,Direct,N,
phoneNumber,contact/phone,Direct,N,
createdDate,createdDate,Convert MMDDYYYY to YYYY-MM-DD,Y,
accountBalance,accountInfo/balance,Numeric decimal,Y,0.00
```

### Expected XML Output
```xml
<?xml version="1.0" encoding="UTF-8"?>
<customers>
  <customer id="CUST-001">
    <firstName>John</firstName>
    <lastName>Smith</lastName>
    <contact>
      <email>john.smith@example.com</email>
      <phone>555-1234</phone>
    </contact>
    <createdDate>2020-04-27</createdDate>
    <accountInfo>
      <balance>1500.00</balance>
    </accountInfo>
  </customer>
  <customer id="CUST-002">
    <firstName>Jane</firstName>
    <lastName>Johnson</lastName>
    <contact>
      <email>jane.j@example.com</email>
      <phone>555-5678</phone>
    </contact>
    <createdDate>2020-04-28</createdDate>
    <accountInfo>
      <balance>2500.50</balance>
    </accountInfo>
  </customer>
</customers>
```

---

## Example 3: JSON to EDI - Invoice Export

### Scenario
Export invoice data from JSON to EDI X12 format for transmission to trading partners.

### Source JSON Data
```json
{
  "invoices": [
    {
      "invoiceNumber": "INV-2024-001",
      "invoiceDate": "2024-04-27",
      "customerName": "ACME Corp",
      "totalAmount": 1500.00,
      "items": [
        {
          "partNumber": "PART-A",
          "quantity": 10,
          "unitPrice": 50.00,
          "extendedPrice": 500.00
        },
        {
          "partNumber": "PART-B",
          "quantity": 20,
          "unitPrice": 50.00,
          "extendedPrice": 1000.00
        }
      ]
    }
  ]
}
```

### Advanced Transformation Rules

#### Concatenation Example
**Rule**: `concat("INV-" + invoiceNumber + "-" + customerCode)`
- Combines multiple fields with separators
- Source: `invoiceNumber`, `customerCode`
- Result: `INV-2024-001-ACME`

#### Date Formatting Example
**Rule**: `Convert date 2024-04-27 to MMDDYYYY`
- Transforms: `2024-04-27` → `04272024`
- Useful for X12 date fields

#### Conditional Logic Example
**Rule**: `if totalAmount > 1000 then PREMIUM else STANDARD`
- Evaluates condition and applies rule
- Used for customer classification

#### Default Value Example
**Rule**: `Direct, default=UNKNOWN`
- Uses provided value if source is missing
- Prevents null/empty fields in output

---

## Example 4: Fixed-Width File Parsing

### Scenario
Parse a positional flat file (PFF) with fixed-width fields.

### Source Data (PFF)
```
POSORDER001      2024042720240601ACME CORP    
POS00010000100.0050.0010000.00
POS00020002025.0010.0025000.00
```

### Record Layout
```
Field,Position,Length,Type
recordType,1,3,String
documentId,4,20,String
createdDate,24,8,String (YYYYMMDD)
shipDate,32,8,String (YYYYMMDD)
vendorName,40,20,String
lineNumber,60,4,Numeric
quantity,64,6,Numeric
unitPrice,70,10,Numeric Decimal
taxAmount,80,10,Numeric Decimal
totalAmount,90,10,Numeric Decimal
```

### Mapping Output
```json
{
  "orders": [
    {
      "recordType": "POS",
      "documentId": "ORDER001",
      "createdDate": "2024-04-27",
      "shipDate": "2024-06-01",
      "vendorName": "ACME CORP",
      "lines": [
        {
          "lineNumber": 1,
          "quantity": 100,
          "unitPrice": 50.00,
          "taxAmount": 10000.00
        }
      ]
    }
  ]
}
```

---

## Example 5: Complex XSLT Transformation

### Scenario
Apply complex XPath-based extraction and transformation.

### Source XML
```xml
<orderData>
  <header>
    <orderID>ORD-12345</orderID>
    <orderDate>2024-04-27T10:30:00Z</orderDate>
    <customer>
      <id>CUST-789</id>
      <name>Premium Partner Inc</name>
      <tier>PREMIUM</tier>
    </customer>
  </header>
  <items>
    <item>
      <sku>SKU-001</sku>
      <quantity>100</quantity>
      <price>25.00</price>
    </item>
    <item>
      <sku>SKU-002</sku>
      <quantity>50</quantity>
      <price>30.00</price>
    </item>
  </items>
</orderData>
```

### XPath-Based Mappings
```
Source Field (XPath),Target Field,Rule
//header/orderID,orderId,Direct
//header/orderDate,orderDateTime,UTC timestamp
//header/customer/tier,customerTier,Uppercase
//items/item[price > 25]/sku,expensiveSkus,Concatenate with comma
sum(//items/item/quantity),totalQuantity,Numeric
count(//items/item),itemCount,Numeric
//header/customer/name + " (" + //header/customer/tier + ")",displayName,Concatenate
```

### Transformation Example
```json
{
  "order": {
    "id": "ORD-12345",
    "dateTime": "2024-04-27T10:30:00Z",
    "customer": {
      "tier": "PREMIUM",
      "displayName": "Premium Partner Inc (PREMIUM)"
    },
    "summary": {
      "totalQuantity": 150,
      "itemCount": 2,
      "expensiveSkus": "SKU-002"
    }
  }
}
```

---

## Example 6: Conditional Transformation

### Scenario
Apply different transformations based on data values (e.g., discount calculation).

### Mapping Rules with Conditions
```
Source Field,Target Field,Rule,Mandatory,Default
orderAmount,finalPrice,"if orderAmount > 1000 then orderAmount * 0.9 else orderAmount",Y,
orderAmount,discountApplied,"if orderAmount > 1000 then Y else N",Y,N
customerTier,discount,"if customerTier = PREMIUM then 15 elif customerTier = GOLD then 10 else 0",Y,0
shippingDate,dayOfWeek,"if shippingDate matches FRIDAY then EXPEDITED else STANDARD",N,STANDARD
```

### Processing Example
```
Input:
- orderAmount: 1500.00
- customerTier: PREMIUM
- shippingDate: 2024-04-27 (Friday)

Output:
- finalPrice: 1350.00 (1500 * 0.9)
- discountApplied: Y
- discount: 15
- dayOfWeek: EXPEDITED
```

---

## Example 7: API-Based Transformation

### Python Example
```python
import requests
import json

API_URL = "http://localhost:5000/api/mappings"

# Step 1: Parse EDI source
with open("invoice.edi") as f:
    edi_content = f.read()

response = requests.post(f"{API_URL}/parse", json={
    "content": edi_content,
    "format": "edi"
})
print(f"Source fields: {len(response.json()['fields'])}")

# Step 2: Get AI suggestions
with open("mapping-spec.csv") as f:
    spec = f.read()

with open("expected.json") as f:
    expected = f.read()

response = requests.post(f"{API_URL}/suggest", json={
    "mapspec": spec,
    "sourceContent": edi_content,
    "targetContent": expected
})
suggestions = response.json()["suggestions"]
print(f"Suggestions: {len(suggestions)}")

# Step 3: Transform
response = requests.post(f"{API_URL}/transform", json={
    "sourceContent": edi_content,
    "sourceFormat": "edi",
    "targetFormat": "json",
    "mappings": suggestions
})
print("Transformation result:")
print(json.dumps(response.json(), indent=2))
```

### cURL Example
```bash
# Parse fields
curl -X POST http://localhost:5000/api/mappings/parse \
  -H "Content-Type: application/json" \
  -d '{
    "content": "$(cat invoice.edi | jq -Rs .)",
    "format": "edi"
  }' | jq .

# Get suggestions
curl -X POST http://localhost:5000/api/mappings/suggest \
  -H "Content-Type: application/json" \
  -d '{
    "mapspec": "BIG02,InvoiceNumber,Direct,Y,",
    "sourceContent": "$(cat invoice.edi | jq -Rs .)",
    "targetContent": "$(cat expected.json | jq -Rs .)"
  }' | jq .fields

# Export as pseudo-code
curl -X POST http://localhost:5000/api/mappings/export \
  -H "Content-Type: application/json" \
  -d '{
    "mappings": [...],
    "sourceFormat": "edi",
    "targetFormat": "json",
    "exportFormat": "pseudo-code"
  }' | jq -r .output
```

---

## Example 8: Data Type Conversion

### Numeric Conversion Rules
```
Rule Type,Example Input,Expected Output,Notes
Direct numeric,100,100,Pass-through
String to integer,"100",100,Strips whitespace
String to decimal,"100.50",100.50,Preserves precision
Currency string,"$1,500.00",1500.00,Removes symbols/separators
Percentage,"75%",75,Removes percent sign
Scientific notation,"1.5E+3",1500,Converts to standard format
```

### Date Conversion Rules
```
Source Format,Target Format,Example,Transformation
MMDDYYYY,YYYY-MM-DD,04272024,2024-04-27
YYYYMMDD,MM/DD/YYYY,20240427,04/27/2024
DD-Mon-YY,YYYY-MM-DD,27-Apr-24,2024-04-27
ISO 8601,Epoch timestamp,2024-04-27,1714156800
MM/DD/YYYY,MMDDYYYY,04/27/2024,04272024
```

---

## Example 9: Multi-Format Round-Trip

### Scenario
Convert EDI → XML → JSON → CSV, demonstrating format preservation.

### Round-Trip Data Flow
```
EDI Input:
ISA*...*BIG*04272024*INV-001*~

  ↓ (Convert to XML)

XML:
<invoice>
  <invoiceDate>2024-04-27</invoiceDate>
  <invoiceNumber>INV-001</invoiceNumber>
</invoice>

  ↓ (Convert to JSON)

JSON:
{
  "invoice": {
    "invoiceDate": "2024-04-27",
    "invoiceNumber": "INV-001"
  }
}

  ↓ (Convert to CSV)

CSV:
invoiceDate,invoiceNumber
2024-04-27,INV-001
```

---

## Troubleshooting Guide

### Issue: "Format Not Detected"
**Solution**: 
- Check content starts with proper marker (`<` for XML, `{` for JSON, `*~` for EDI)
- Or manually select format from dropdown

### Issue: "Low Confidence Scores"
**Solution**:
- Provide more detailed mapping specification
- Include complete sample data
- Use Anthropic API key for AI-powered suggestions

### Issue: "Date Conversion Fails"
**Solution**:
- Verify source date format matches specification
- Check for timezone requirements
- Use ISO 8601 format (YYYY-MM-DD) as standard intermediate format

### Issue: "Missing Required Fields"
**Solution**:
- Check all mandatory fields are mapped
- Set appropriate default values
- Mark as "Review" if uncertainty exists

---

## Best Practices

1. **Always provide sample data** - 2-3 complete records help AI understand patterns
2. **Use clear field names** - Helps with automatic matching
3. **Test with edge cases** - Empty values, special characters, min/max values
4. **Version your mappings** - Keep history of changes
5. **Document custom rules** - Explain business logic for future maintenance
6. **Validate output** - Always check transformed data against expected format

---

## Next Steps

1. Start with **Example 1** (simple EDI to JSON)
2. Try **Example 2** (CSV to XML) for CSV experience
3. Experiment with **API examples** for programmatic use
4. Build your own mapping using the walkthrough process
