#!/usr/bin/env python3
"""
AI-Assisted Mapping Automation REST API Backend
Provides Flask-based REST endpoints for mapping transformation and AI suggestions
"""

from flask import Flask, request, jsonify
from flask_cors import CORS
import json
import os
import sys
import requests
from typing import Dict, List, Any
import re
from datetime import datetime
from dotenv import load_dotenv

# Load environment variables
load_dotenv()

app = Flask(__name__)
CORS(app)

# Configuration
ANTHROPIC_API_KEY = os.getenv('ANTHROPIC_API_KEY', '')
ANTHROPIC_API_URL = 'https://api.anthropic.com/v1/messages'
ANTHROPIC_MODEL = 'claude-opus-4-1-20250805'

# ============================================================================
# Format Detection and Parsing
# ============================================================================

def detect_format(content: str) -> str:
    """Detect the format of the input content"""
    if not content:
        return 'unknown'
    
    content = content.strip()
    if content.startswith('{') or content.startswith('['):
        return 'json'
    elif content.startswith('<'):
        return 'xml'
    elif '*' in content and '~' in content:
        return 'edi'
    elif '|' in content:
        return 'dff'
    else:
        return 'pff'

def parse_fields(content: str, format_type: str) -> List[Dict[str, Any]]:
    """Parse fields from any format"""
    fields = []
    
    if format_type == 'json':
        fields = parse_json_fields(content)
    elif format_type == 'xml':
        fields = parse_xml_fields(content)
    elif format_type == 'edi':
        fields = parse_edi_fields(content)
    elif format_type == 'csv' or format_type == 'dff':
        fields = parse_delimited_fields(content)
    elif format_type == 'pff':
        fields = parse_positional_fields(content)
    
    return fields

def parse_json_fields(content: str) -> List[Dict[str, Any]]:
    """Parse fields from JSON"""
    fields = []
    try:
        data = json.loads(content)
        
        def walk(obj, path=''):
            if isinstance(obj, dict):
                for key, value in obj.items():
                    current_path = f"{path}.{key}" if path else key
                    walk(value, current_path)
            elif isinstance(obj, list):
                for i, item in enumerate(obj):
                    current_path = f"{path}[{i}]"
                    walk(item, current_path)
            else:
                fields.append({
                    'path': path,
                    'name': path.split('.')[-1].split('[')[0],
                    'value': str(obj),
                    'type': 'json'
                })
        
        walk(data)
    except json.JSONDecodeError:
        pass
    
    return fields

def parse_xml_fields(content: str) -> List[Dict[str, Any]]:
    """Parse fields from XML"""
    fields = []
    try:
        import xml.etree.ElementTree as ET
        root = ET.fromstring(content)
        
        def walk(element, path=''):
            current_path = f"{path}.{element.tag}" if path else element.tag
            
            # Add attributes
            for attr, value in element.attrib.items():
                fields.append({
                    'path': f"{current_path}@{attr}",
                    'name': attr,
                    'value': value,
                    'type': 'xml-attr'
                })
            
            # Check for child elements
            has_children = len(element) > 0
            if not has_children and element.text and element.text.strip():
                fields.append({
                    'path': current_path,
                    'name': element.tag,
                    'value': element.text.strip(),
                    'type': 'xml-element'
                })
            
            for child in element:
                walk(child, current_path)
        
        walk(root)
    except:
        pass
    
    return fields

def parse_edi_fields(content: str) -> List[Dict[str, Any]]:
    """Parse fields from EDI"""
    fields = []
    segments = content.split('~')
    
    edi_dict = {
        'BIG01': 'InvoiceDate', 'BIG02': 'PurchaseOrderNumber',
        'N102': 'SupplierName',
        'IT101': 'LineNumber', 'IT102': 'Quantity', 'IT104': 'UnitPrice'
    }
    
    for seg_idx, segment in enumerate(segments):
        if not segment.strip():
            continue
        
        parts = segment.split('*')
        seg_id = parts[0]
        
        for elem_idx, element in enumerate(parts[1:], 1):
            element_id = f"{seg_id}{elem_idx:02d}"
            fields.append({
                'path': f"{seg_idx}.{element_id}",
                'name': element_id,
                'label': edi_dict.get(element_id, element_id),
                'value': element,
                'type': 'edi'
            })
    
    return fields

def parse_delimited_fields(content: str) -> List[Dict[str, Any]]:
    """Parse fields from delimited file"""
    fields = []
    lines = content.strip().split('\n')
    
    for line_idx, line in enumerate(lines):
        parts = line.split('|')
        for field_idx, field in enumerate(parts):
            fields.append({
                'path': f"line{line_idx}.field{field_idx}",
                'name': f"field{field_idx}",
                'value': field.strip(),
                'type': 'dff'
            })
    
    return fields

def parse_positional_fields(content: str) -> List[Dict[str, Any]]:
    """Parse fields from positional file"""
    fields = []
    lines = content.strip().split('\n')
    field_width = 10
    
    for line_idx, line in enumerate(lines):
        field_num = 0
        for pos in range(0, len(line), field_width):
            end_pos = min(pos + field_width, len(line))
            value = line[pos:end_pos].strip()
            
            fields.append({
                'path': f"line{line_idx}.pos{pos}",
                'name': f"field{field_num}",
                'value': value,
                'position': pos,
                'length': end_pos - pos,
                'type': 'pff'
            })
            field_num += 1
    
    return fields

# ============================================================================
# AI Mapping Suggestions
# ============================================================================

def call_anthropic_api(prompt: str) -> str:
    """Call Anthropic Claude API"""
    if not ANTHROPIC_API_KEY:
        return ""
    
    headers = {
        'x-api-key': ANTHROPIC_API_KEY,
        'anthropic-version': '2023-06-01',
        'content-type': 'application/json'
    }
    
    body = {
        'model': ANTHROPIC_MODEL,
        'max_tokens': 2000,
        'messages': [{
            'role': 'user',
            'content': prompt
        }]
    }
    
    try:
        response = requests.post(ANTHROPIC_API_URL, json=body, headers=headers, timeout=90)
        response.raise_for_status()
        data = response.json()
        
        if 'content' in data and len(data['content']) > 0:
            return data['content'][0]['text']
    except Exception as e:
        print(f"Anthropic API error: {e}", file=sys.stderr)
    
    return ""

def get_ai_suggestions(mapspec: str, source: str, target: str) -> List[Dict[str, Any]]:
    """Get AI-powered mapping suggestions"""
    if not ANTHROPIC_API_KEY:
        return fallback_suggestions(mapspec, source)
    
    prompt = f"""You are an enterprise data mapping analyst. Analyze the mapping specification, source sample, and target sample.
Return ONLY valid JSON (no markdown, no code blocks, just JSON) with this exact structure:
{{
  "mappings": [
    {{
      "targetField": "field_name",
      "sourceField": "source_field",
      "transformation": "direct",
      "required": "Y",
      "defaultValue": "",
      "confidence": 85,
      "notes": "explanation"
    }}
  ]
}}

Mapping Specification (first 2000 chars):
{mapspec[:2000]}

Source Sample (first 2000 chars):
{source[:2000]}

Target Sample (first 2000 chars):
{target[:2000]}

Analyze and provide mapping suggestions."""
    
    response = call_anthropic_api(prompt)
    return parse_ai_response(response) or fallback_suggestions(mapspec, source)

def parse_ai_response(response: str) -> List[Dict[str, Any]]:
    """Parse AI response into mappings"""
    mappings = []
    try:
        # Extract JSON from response
        json_match = re.search(r'\{.*\}', response, re.DOTALL)
        if json_match:
            data = json.loads(json_match.group())
            if 'mappings' in data:
                mappings = data['mappings']
    except:
        pass
    
    return mappings

def fallback_suggestions(mapspec: str, source: str) -> List[Dict[str, Any]]:
    """Generate heuristic suggestions without AI"""
    suggestions = []
    lines = mapspec.split('\n')
    
    for line in lines:
        if not line.strip() or 'Source Field' in line:
            continue
        
        parts = [p.strip() for p in line.split(',')]
        if len(parts) >= 2:
            suggestions.append({
                'targetField': parts[1],
                'sourceField': parts[0],
                'transformation': parts[2] if len(parts) > 2 else 'direct',
                'required': parts[3] if len(parts) > 3 else 'N',
                'defaultValue': parts[4] if len(parts) > 4 else '',
                'confidence': 40,
                'notes': 'Fallback suggestion - review recommended'
            })
    
    return suggestions

# ============================================================================
# REST API Endpoints
# ============================================================================

@app.route('/health', methods=['GET'])
def health():
    """Health check endpoint"""
    return jsonify({
        'status': 'ok',
        'timestamp': datetime.now().isoformat(),
        'anthropic_configured': bool(ANTHROPIC_API_KEY)
    })

@app.route('/api/mappings/suggest', methods=['POST'])
def suggest_mappings():
    """GET AI suggestions for mappings"""
    try:
        data = request.json or {}
        mapspec = data.get('mapspec', '')
        source = data.get('sourceContent', '')
        target = data.get('targetContent', '')
        source_format = detect_format(source)
        target_format = detect_format(target)
        
        suggestions = get_ai_suggestions(mapspec, source, target)
        
        return jsonify({
            'success': True,
            'suggestions': suggestions,
            'sourceFormat': source_format,
            'targetFormat': target_format,
            'timestamp': datetime.now().isoformat()
        })
    except Exception as e:
        return jsonify({
            'success': False,
            'error': str(e)
        }), 400

@app.route('/api/mappings/parse', methods=['POST'])
def parse():
    """Parse fields from content"""
    try:
        data = request.json or {}
        content = data.get('content', '')
        format_type = data.get('format') or detect_format(content)
        
        fields = parse_fields(content, format_type)
        
        return jsonify({
            'success': True,
            'fields': fields,
            'count': len(fields),
            'format': format_type
        })
    except Exception as e:
        return jsonify({
            'success': False,
            'error': str(e)
        }), 400

@app.route('/api/formats/detect', methods=['POST'])
def detect():
    """Detect format of content"""
    try:
        data = request.json or {}
        content = data.get('content', '')
        format_type = detect_format(content)
        
        return jsonify({
            'success': True,
            'format': format_type,
            'confidence': 100 if format_type != 'unknown' else 0
        })
    except Exception as e:
        return jsonify({
            'success': False,
            'error': str(e)
        }), 400

@app.route('/api/mappings/transform', methods=['POST'])
def transform():
    """Transform source to target format"""
    try:
        data = request.json or {}
        source_format = data.get('sourceFormat', 'json')
        target_format = data.get('targetFormat', 'json')
        mappings = data.get('mappings', [])
        
        # This would integrate with Java TransformationEngine
        # For now, return acknowledgment
        return jsonify({
            'success': True,
            'message': 'Transform call would invoke Java TransformationEngine',
            'sourceFormat': source_format,
            'targetFormat': target_format,
            'mappingsCount': len(mappings)
        })
    except Exception as e:
        return jsonify({
            'success': False,
            'error': str(e)
        }), 400

@app.route('/api/mappings/export', methods=['POST'])
def export_mappings():
    """Export mappings in various formats"""
    try:
        data = request.json or {}
        mappings = data.get('mappings', [])
        export_format = data.get('exportFormat', 'json').lower()
        source_format = data.get('sourceFormat', 'unknown')
        target_format = data.get('targetFormat', 'unknown')
        
        if export_format == 'json':
            output = json.dumps({
                'mappingSet': {
                    'sourceFormat': source_format,
                    'targetFormat': target_format,
                    'generatedAt': datetime.now().isoformat(),
                    'mappings': mappings
                }
            }, indent=2)
        elif export_format == 'csv':
            lines = ['Target Field,Source Field,Transformation,Required,Default']
            for m in mappings:
                lines.append(f"{m.get('targetField', '')},{m.get('sourceField', '')},{m.get('transformation', '')},{m.get('required', 'N')},{m.get('defaultValue', '')}")
            output = '\n'.join(lines)
        elif export_format == 'pseudo-code':
            lines = [
                f"SOURCE_FORMAT {source_format.upper()}",
                f"TARGET_FORMAT {target_format.upper()}",
                ""
            ]
            for m in mappings:
                lines.append(f"MAP {m.get('targetField', '')}")
                lines.append(f"  FROM {m.get('sourceField', '')}")
                lines.append(f"  USING {m.get('transformation', '')}")
                lines.append(f"  REQUIRED {m.get('required', 'N')}")
                if m.get('defaultValue'):
                    lines.append(f"  DEFAULT {m.get('defaultValue')}")
                lines.append("")
            output = '\n'.join(lines)
        else:
            output = json.dumps(mappings, indent=2)
        
        return jsonify({
            'success': True,
            'output': output,
            'format': export_format
        })
    except Exception as e:
        return jsonify({
            'success': False,
            'error': str(e)
        }), 400

# ============================================================================
# Error Handler
# ============================================================================

@app.errorhandler(404)
def not_found(error):
    return jsonify({
        'success': False,
        'error': 'Endpoint not found'
    }), 404

@app.errorhandler(500)
def server_error(error):
    return jsonify({
        'success': False,
        'error': 'Internal server error'
    }), 500

# ============================================================================
# Main
# ============================================================================

if __name__ == '__main__':
    print("Starting AI Mapping Automation API...")
    print(f"Anthropic configured: {bool(ANTHROPIC_API_KEY)}")
    app.run(debug=True, host='0.0.0.0', port=5000)
