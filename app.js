const state = {
  mappings: [],
  sourceFields: [],
  targetFields: [],
  specRows: []
};

const els = {
  specFile: document.querySelector("#specFile"),
  sourceFile: document.querySelector("#sourceFile"),
  targetFile: document.querySelector("#targetFile"),
  specText: document.querySelector("#specText"),
  sourceText: document.querySelector("#sourceText"),
  targetText: document.querySelector("#targetText"),
  targetFormat: document.querySelector("#targetFormat"),
  generateBtn: document.querySelector("#generateBtn"),
  loadSampleBtn: document.querySelector("#loadSampleBtn"),
  clearBtn: document.querySelector("#clearBtn"),
  mappingBody: document.querySelector("#mappingBody"),
  sourceCount: document.querySelector("#sourceCount"),
  targetCount: document.querySelector("#targetCount"),
  specCount: document.querySelector("#specCount"),
  confidenceAvg: document.querySelector("#confidenceAvg"),
  statusText: document.querySelector("#statusText"),
  logicOutput: document.querySelector("#logicOutput"),
  jsonOutput: document.querySelector("#jsonOutput"),
  xmlOutput: document.querySelector("#xmlOutput"),
  smooksOutput: document.querySelector("#smooksOutput"),
  expectedOutput: document.querySelector("#expectedOutput")
};

const sample = {
  spec: `Source Field,Target Field,Rule,Mandatory,Default
BIG02,PurchaseOrderNumber,Direct,Y,
BIG01,InvoiceDate,Convert MMDDYYYY to YYYY-MM-DD,Y,
N102,SupplierName,Direct,Y,
IT102,Quantity,Numeric direct,Y,0
IT104,UnitPrice,Numeric direct,Y,0
REF02,BuyerCode,Lookup buyer code,Y,UNKNOWN`,
  source: `ISA*00*          *00*          *12*SUPPLIER       *12*BUYER          *260427*1015*U*00401*000000001*0*T*>~
GS*IN*SUPPLIER*BUYER*20260427*1015*1*X*004010~
ST*810*0001~
BIG*04272026*PO-77889**INV-4561~
REF*IA*B1002~
N1*SU*ACME Manufacturing~
IT1*1*25*EA*14.50**VN*SKU-100~
SE*7*0001~
GE*1*1~
IEA*1*000000001~`,
  target: `{
  "invoice": {
    "purchaseOrderNumber": "PO-77889",
    "invoiceDate": "2026-04-27",
    "supplierName": "ACME Manufacturing",
    "buyerCode": "B1002",
    "lines": [
      {
        "quantity": 25,
        "unitPrice": 14.50
      }
    ]
  }
}`
};

function normalize(value) {
  return String(value || "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "");
}

function tokenize(value) {
  return String(value || "")
    .replace(/([a-z])([A-Z])/g, "$1 $2")
    .split(/[^A-Za-z0-9]+/)
    .filter(Boolean)
    .map((item) => item.toLowerCase());
}

function readFileInto(input, textarea) {
  const file = input.files?.[0];
  if (!file) return;
  const reader = new FileReader();
  reader.onload = () => {
    textarea.value = String(reader.result || "");
  };
  reader.readAsText(file);
}

function parseDelimitedTable(text) {
  const rows = String(text || "")
    .trim()
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);

  if (!rows.length) return [];

  const delimiter = rows[0].includes("\t") ? "\t" : ",";
  const headers = rows[0].split(delimiter).map((cell) => cell.trim());

  return rows.slice(1).map((line) => {
    const cells = line.split(delimiter).map((cell) => cell.trim());
    return headers.reduce((row, header, index) => {
      row[header] = cells[index] || "";
      return row;
    }, {});
  });
}

function flattenJson(value, prefix = "") {
  const fields = [];
  if (Array.isArray(value)) {
    value.forEach((item, index) => {
      fields.push(...flattenJson(item, `${prefix}[${index}]`));
    });
    return fields;
  }

  if (value && typeof value === "object") {
    Object.entries(value).forEach(([key, nested]) => {
      fields.push(...flattenJson(nested, prefix ? `${prefix}.${key}` : key));
    });
    return fields;
  }

  fields.push({
    path: prefix || "root",
    name: (prefix || "root").split(/[.[\]]/).filter(Boolean).at(-1),
    value
  });
  return fields;
}

function flattenXml(text) {
  const parser = new DOMParser();
  const doc = parser.parseFromString(text, "application/xml");
  if (doc.querySelector("parsererror")) return [];

  const fields = [];
  function walk(node, path) {
    const elementChildren = Array.from(node.children || []);
    const currentPath = path ? `${path}.${node.nodeName}` : node.nodeName;

    Array.from(node.attributes || []).forEach((attr) => {
      fields.push({
        path: `${currentPath}@${attr.name}`,
        name: attr.name,
        value: attr.value
      });
    });

    if (!elementChildren.length) {
      const textValue = node.textContent?.trim();
      if (textValue) {
        fields.push({
          path: currentPath,
          name: node.nodeName,
          value: textValue
        });
      }
      return;
    }

    elementChildren.forEach((child) => walk(child, currentPath));
  }

  walk(doc.documentElement, "");
  return fields;
}

const ediDictionary = {
  BIG01: "InvoiceDate",
  BIG02: "PurchaseOrderNumber",
  BIG04: "InvoiceNumber",
  N101: "EntityIdentifierCode",
  N102: "SupplierName",
  REF01: "ReferenceQualifier",
  REF02: "BuyerCode",
  IT101: "LineNumber",
  IT102: "Quantity",
  IT103: "UnitOfMeasure",
  IT104: "UnitPrice",
  IT107: "VendorPartNumber"
};

function flattenEdi(text) {
  return String(text || "")
    .split("~")
    .map((segment) => segment.trim())
    .filter(Boolean)
    .flatMap((segment, segmentIndex) => {
      const parts = segment.split("*");
      const segmentId = parts[0];
      return parts.slice(1).map((value, index) => {
        const elementId = `${segmentId}${String(index + 1).padStart(2, "0")}`;
        return {
          path: `${segmentIndex + 1}.${elementId}`,
          name: elementId,
          label: ediDictionary[elementId] || elementId,
          value
        };
      });
    });
}

function parseFields(text) {
  const trimmed = String(text || "").trim();
  if (!trimmed) return [];

  if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
    try {
      return flattenJson(JSON.parse(trimmed));
    } catch {
      return [];
    }
  }

  if (trimmed.startsWith("<")) {
    return flattenXml(trimmed);
  }

  if (/^[A-Z]{2,3}\*/m.test(trimmed) || trimmed.includes("~")) {
    return flattenEdi(trimmed);
  }

  return trimmed.split(/\r?\n/).map((line, index) => ({
    path: `line.${index + 1}`,
    name: `line${index + 1}`,
    value: line
  }));
}

function detectSourceFormat(text) {
  const trimmed = String(text || "").trim();
  if (!trimmed) return "unknown";
  if (trimmed.startsWith("{") || trimmed.startsWith("[")) return "json";
  if (trimmed.startsWith("<")) return "xml";
  if (/^[A-Z]{2,3}\*/m.test(trimmed) || trimmed.includes("~")) return "edi";
  if (/^(SOHEAD|SOPO|[A-Z0-9]{6,10})/m.test(trimmed)) return "positional";
  return "flat-file";
}

function detectTargetFormat(text) {
  const selected = els.targetFormat.value;
  if (selected !== "auto") return selected;
  return detectSourceFormat(text);
}

function getSpecValue(row, possibleNames) {
  const entry = Object.entries(row).find(([key]) => possibleNames.includes(normalize(key)));
  return entry ? entry[1] : "";
}

function scoreMatch(target, source, specRow) {
  const targetName = normalize(target.name);
  const targetPath = normalize(target.path);
  const sourceName = normalize(source.name);
  const sourceLabel = normalize(source.label || "");
  const sourcePath = normalize(source.path);
  const specSource = normalize(getSpecValue(specRow || {}, ["sourcefield", "source", "inputfield", "sourceelement"]));

  let score = 0;
  if (specSource && (sourceName === specSource || sourceLabel === specSource || sourcePath.includes(specSource))) score += 60;
  if (targetName && (sourceName === targetName || sourceLabel === targetName)) score += 45;
  if (targetPath.includes(sourceName) || targetPath.includes(sourceLabel)) score += 20;

  const targetTokens = new Set(tokenize(target.path));
  tokenize(source.label || source.name).forEach((token) => {
    if (targetTokens.has(token)) score += 8;
  });

  if (String(target.value) === String(source.value)) score += 20;
  if (looksNumeric(target.value) && looksNumeric(source.value)) score += 7;
  if (looksDate(target.value) && looksDate(source.value)) score += 12;

  return Math.min(score, 100);
}

function looksNumeric(value) {
  return value !== "" && value !== null && !Number.isNaN(Number(value));
}

function looksDate(value) {
  return /\b\d{4}-\d{2}-\d{2}\b|\b\d{8}\b|\b\d{2}\/\d{2}\/\d{4}\b/.test(String(value || ""));
}

function inferTransformation(target, source, specRow) {
  const rule = getSpecValue(specRow || {}, ["rule", "transformation", "logic", "businessrule"]);
  if (rule) return rule;

  if (looksDate(target.value) && looksDate(source.value) && String(target.value) !== String(source.value)) {
    return "Convert date format to target standard";
  }

  if (looksNumeric(target.value) && looksNumeric(source.value)) {
    return "Convert to numeric and validate precision";
  }

  if (String(target.value).toUpperCase() === String(source.value).toUpperCase() && String(target.value) !== String(source.value)) {
    return "Normalize text casing";
  }

  return "Direct field mapping";
}

function buildRecommendations() {
  const specByTarget = new Map(
    state.specRows.map((row) => [normalize(getSpecValue(row, ["targetfield", "target", "outputfield", "targetelement"])), row])
  );
  const targets = state.targetFields.length
    ? state.targetFields
    : state.specRows
        .map((row) => getSpecValue(row, ["targetfield", "target", "outputfield", "targetelement"]))
        .filter(Boolean)
        .map((target) => ({ path: target, name: target, value: "" }));

  return targets.map((target) => {
    const specRow = specByTarget.get(normalize(target.name)) || specByTarget.get(normalize(target.path)) || {};
    const ranked = state.sourceFields
      .map((source) => ({ source, score: scoreMatch(target, source, specRow) }))
      .sort((a, b) => b.score - a.score);
    const best = ranked[0] || { source: { path: "", name: "", value: "" }, score: 0 };
    const required = getSpecValue(specRow, ["mandatory", "required", "isrequired"]) || "Review";

    return {
      approved: best.score >= 45,
      targetField: target.path,
      targetValue: target.value,
      sourceField: best.source.label ? `${best.source.name} (${best.source.label})` : best.source.name,
      sourcePath: best.source.path,
      sourceValue: best.source.value,
      transformation: inferTransformation(target, best.source, specRow),
      required,
      defaultValue: getSpecValue(specRow, ["default", "defaultvalue"]),
      confidence: best.score
    };
  });
}

function confidenceClass(value) {
  if (value >= 70) return "high";
  if (value >= 40) return "medium";
  return "low";
}

function renderMappings() {
  if (!state.mappings.length) {
    els.mappingBody.innerHTML = `<tr class="empty-row"><td colspan="6">No recommendations yet.</td></tr>`;
    return;
  }

  els.mappingBody.innerHTML = state.mappings
    .map((mapping, index) => `
      <tr>
        <td><input type="checkbox" data-index="${index}" data-field="approved" ${mapping.approved ? "checked" : ""} aria-label="Approve ${mapping.targetField}" /></td>
        <td><input value="${escapeHtml(mapping.targetField)}" data-index="${index}" data-field="targetField" /></td>
        <td><input value="${escapeHtml(mapping.sourceField)}" data-index="${index}" data-field="sourceField" /></td>
        <td><input value="${escapeHtml(mapping.transformation)}" data-index="${index}" data-field="transformation" /></td>
        <td>
          <select data-index="${index}" data-field="required">
            ${["Y", "N", "Review"].map((option) => `<option ${String(mapping.required).toUpperCase() === option.toUpperCase() ? "selected" : ""}>${option}</option>`).join("")}
          </select>
        </td>
        <td><span class="confidence ${confidenceClass(mapping.confidence)}">${mapping.confidence}%</span></td>
      </tr>
    `)
    .join("");
}

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function escapeXml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

function exportJson(approved, sourceFormat, targetFormat) {
  return JSON.stringify({
    mappingSet: {
      name: "approved-mapping-logic",
      sourceFormat,
      targetFormat,
      generatedAt: new Date().toISOString(),
      mappings: approved.map((mapping, index) => ({
        sequence: index + 1,
        targetField: mapping.targetField,
        sourceField: mapping.sourceField,
        sourcePath: mapping.sourcePath,
        transformation: mapping.transformation,
        required: mapping.required,
        defaultValue: mapping.defaultValue || null,
        confidence: mapping.confidence
      }))
    }
  }, null, 2);
}

function exportXml(approved, sourceFormat, targetFormat) {
  if (!approved.length) return `<mappings sourceFormat="${escapeXml(sourceFormat)}" targetFormat="${escapeXml(targetFormat)}" />`;
  const rows = approved.map((mapping, index) => `  <mapping sequence="${index + 1}">
    <target>${escapeXml(mapping.targetField)}</target>
    <source>${escapeXml(mapping.sourceField || "REVIEW_REQUIRED")}</source>
    <sourcePath>${escapeXml(mapping.sourcePath || "")}</sourcePath>
    <transformation>${escapeXml(mapping.transformation)}</transformation>
    <required>${escapeXml(mapping.required)}</required>
    <defaultValue>${escapeXml(mapping.defaultValue || "")}</defaultValue>
    <confidence>${mapping.confidence}</confidence>
  </mapping>`).join("\n");
  return `<?xml version="1.0" encoding="UTF-8"?>
<mappings sourceFormat="${escapeXml(sourceFormat)}" targetFormat="${escapeXml(targetFormat)}" generatedAt="${escapeXml(new Date().toISOString())}">
${rows}
</mappings>`;
}

function exportPseudoCode(approved, sourceFormat, targetFormat) {
  if (!approved.length) return "No approved mappings yet.";

  const header = [
    `SOURCE_FORMAT ${sourceFormat.toUpperCase()}`,
    `TARGET_FORMAT ${targetFormat.toUpperCase()}`,
    sourceFormat === "edi" ? "PARSER Smooks EDI cartridge" : "",
    sourceFormat === "positional" ? "PARSER Smooks fixed-length cartridge" : "",
    "VALIDATION route_errors_to_exception_queue"
  ].filter(Boolean);

  const body = approved
    .map((mapping) => {
      const lines = [
        `MAP ${mapping.targetField}`,
        `  FROM ${mapping.sourceField || "REVIEW_REQUIRED"}`,
        `  USING ${mapping.transformation}`,
        `  REQUIRED ${mapping.required}`
      ];
      if (mapping.defaultValue) lines.push(`  DEFAULT ${mapping.defaultValue}`);
      lines.push(`  ON_ERROR route_to_exception_queue`);
      return lines.join("\n");
    })
    .join("\n\n");

  return `${header.join("\n")}\n\n${body}`;
}

function exportSmooksConfig(approved, sourceFormat) {
  if (!approved.length) {
    return "No approved mappings yet.";
  }

  if (sourceFormat === "edi") {
    return `<?xml version="1.0" encoding="UTF-8"?>
<smooks-resource-list xmlns="https://www.smooks.org/xsd/smooks-2.0.xsd"
                      xmlns:core="https://www.smooks.org/xsd/smooks/smooks-core-1.6.xsd"
                      xmlns:edi="https://www.smooks.org/xsd/smooks/edi-2.0.xsd">
  <core:filterSettings terminateOnException="true"/>
  <edi:parser segmentTerminator="~%WSP*; %NL;%WSP*;"
              dataElementSeparator="*"
              compositeDataElementSeparator=":"
              escapeCharacter="?"/>

${approved.map((mapping) => `  <!-- ${escapeXml(mapping.targetField)} <= ${escapeXml(mapping.sourceField || "REVIEW_REQUIRED")} | ${escapeXml(mapping.transformation)} -->`).join("\n")}
</smooks-resource-list>`;
  }

  if (sourceFormat === "positional" || sourceFormat === "flat-file") {
    const fieldDefinitions = approved
      .map((mapping) => fieldNameForSmooks(mapping.sourceField || mapping.sourcePath || mapping.targetField))
      .filter(Boolean)
      .map((field) => `${field}[AUTO]?trim`)
      .join(",");

    return `<?xml version="1.0" encoding="UTF-8"?>
<smooks-resource-list xmlns="https://www.smooks.org/xsd/smooks-2.0.xsd"
                      xmlns:fl="https://www.smooks.org/xsd/smooks/fixed-length-1.4.xsd">
  <!-- Replace AUTO lengths with values from the record layout sheet, then run Smooks fixed-length parsing. -->
  <fl:reader fields="${escapeXml(fieldDefinitions || "$ignore$[AUTO]")}"
             rootElementName="records"
             recordElementName="record"/>

${approved.map((mapping) => `  <!-- ${escapeXml(mapping.targetField)} <= ${escapeXml(mapping.sourceField || "REVIEW_REQUIRED")} | ${escapeXml(mapping.transformation)} -->`).join("\n")}
</smooks-resource-list>`;
  }

  return `Smooks is not required for detected source format: ${sourceFormat}.

Approved mappings can be exported as pseudo-code, JSON, or XML metadata.`;
}

function exportExpectedOutput(approved, targetFormat) {
  const entries = approved.map((mapping) => ({
    target: cleanTargetName(mapping.targetField),
    source: mapping.sourceField || mapping.sourcePath || "REVIEW_REQUIRED",
    value: mapping.sourceValue || mapping.defaultValue || sampleValueFor(mapping)
  }));

  if (!entries.length) {
    return `No approved mappings yet.`;
  }

  if (targetFormat === "xml") return toTargetXml(entries);
  if (targetFormat === "json") return toTargetJson(entries);
  if (targetFormat === "edi") return toTargetEdi(entries);
  if (targetFormat === "csv") return toTargetCsv(entries);
  if (targetFormat === "dff") return toDelimitedFlatFile(entries);
  if (targetFormat === "pff" || targetFormat === "positional") return toPositionalFlatFile(entries);

  return toTargetJson(entries);
}

function cleanTargetName(path) {
  return String(path || "field")
    .split(/[.@[\]]+/)
    .filter(Boolean)
    .at(-1)
    .replace(/[^A-Za-z0-9_-]/g, "") || "field";
}

function sampleValueFor(mapping) {
  if (/hardcode\s+"([^"]+)"/i.test(mapping.transformation)) {
    return mapping.transformation.match(/hardcode\s+"([^"]+)"/i)[1];
  }
  if (looksDate(mapping.targetValue)) return mapping.targetValue;
  if (mapping.targetValue !== undefined && mapping.targetValue !== null && mapping.targetValue !== "") return mapping.targetValue;
  return `{${mapping.sourceField || "value"}}`;
}

function toTargetXml(entries) {
  const body = entries
    .map((entry) => `    <${entry.target}>${escapeXml(entry.value)}</${entry.target}>`)
    .join("\n");
  return `<?xml version="1.0" encoding="UTF-8"?>
<Output>
  <Record>
${body}
  </Record>
</Output>`;
}

function toTargetJson(entries) {
  return JSON.stringify({
    output: entries.reduce((row, entry) => {
      row[entry.target] = entry.value;
      return row;
    }, {})
  }, null, 2);
}

function toTargetEdi(entries) {
  const segmentId = "MAP";
  const values = entries.map((entry) => String(entry.value).replace(/[~*]/g, " "));
  return `${segmentId}*${values.join("*")}~`;
}

function toTargetCsv(entries) {
  const headers = entries.map((entry) => csvCell(entry.target)).join(",");
  const values = entries.map((entry) => csvCell(entry.value)).join(",");
  return `${headers}\n${values}`;
}

function toDelimitedFlatFile(entries) {
  return entries.map((entry) => `${entry.target}|${entry.value}`).join("\n");
}

function toPositionalFlatFile(entries) {
  return entries
    .map((entry) => String(entry.value).padEnd(Math.max(10, String(entry.value).length), " ").slice(0, Math.max(10, String(entry.value).length)))
    .join("");
}

function csvCell(value) {
  const text = String(value ?? "");
  return `"${text.replace(/"/g, '""')}"`;
}

function fieldNameForSmooks(value) {
  return String(value || "")
    .replace(/\([^)]*\)/g, "")
    .replace(/[^A-Za-z0-9_]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 60);
}

function refreshExports() {
  const approved = state.mappings.filter((mapping) => mapping.approved);
  const sourceFormat = detectSourceFormat(els.sourceText.value);
  const targetFormat = detectTargetFormat(els.targetText.value);

  els.logicOutput.textContent = exportPseudoCode(approved, sourceFormat, targetFormat);
  els.jsonOutput.textContent = exportJson(approved, sourceFormat, targetFormat);
  els.xmlOutput.textContent = exportXml(approved, sourceFormat, targetFormat);
  els.smooksOutput.textContent = exportSmooksConfig(approved, sourceFormat);
  els.expectedOutput.textContent = exportExpectedOutput(approved, targetFormat);
}

function updateMetrics() {
  els.sourceCount.textContent = state.sourceFields.length;
  els.targetCount.textContent = state.targetFields.length;
  els.specCount.textContent = state.specRows.length;
  const avg = state.mappings.length
    ? Math.round(state.mappings.reduce((sum, item) => sum + item.confidence, 0) / state.mappings.length)
    : 0;
  els.confidenceAvg.textContent = `${avg}%`;
}

function generate() {
  state.specRows = parseDelimitedTable(els.specText.value);
  state.sourceFields = parseFields(els.sourceText.value);
  state.targetFields = parseFields(els.targetText.value);
  state.mappings = buildRecommendations();

  renderMappings();
  updateMetrics();
  refreshExports();

  const approvedCount = state.mappings.filter((mapping) => mapping.approved).length;
  els.statusText.textContent = `${state.mappings.length} recommendations created. ${approvedCount} pre-approved by confidence threshold.`;
}

function clearAll() {
  [els.specText, els.sourceText, els.targetText].forEach((textarea) => {
    textarea.value = "";
  });
  [els.specFile, els.sourceFile, els.targetFile].forEach((input) => {
    input.value = "";
  });
  state.mappings = [];
  state.sourceFields = [];
  state.targetFields = [];
  state.specRows = [];
  renderMappings();
  updateMetrics();
  refreshExports();
  els.statusText.textContent = "Load or paste data, then generate recommendations.";
}

function loadSample() {
  els.specText.value = sample.spec;
  els.sourceText.value = sample.source;
  els.targetText.value = sample.target;
  generate();
}

els.specFile.addEventListener("change", () => readFileInto(els.specFile, els.specText));
els.sourceFile.addEventListener("change", () => readFileInto(els.sourceFile, els.sourceText));
els.targetFile.addEventListener("change", () => readFileInto(els.targetFile, els.targetText));
els.targetFormat.addEventListener("change", refreshExports);
els.generateBtn.addEventListener("click", generate);
els.loadSampleBtn.addEventListener("click", loadSample);
els.clearBtn.addEventListener("click", clearAll);

els.mappingBody.addEventListener("input", (event) => {
  const target = event.target;
  const index = Number(target.dataset.index);
  const field = target.dataset.field;
  if (!Number.isInteger(index) || !field) return;
  state.mappings[index][field] = target.type === "checkbox" ? target.checked : target.value;
  refreshExports();
});
