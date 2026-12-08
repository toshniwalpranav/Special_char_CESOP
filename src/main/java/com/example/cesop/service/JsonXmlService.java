package com.example.cesop.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Iterator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

@Service
public class JsonXmlService {
    private final ObjectMapper objectMapper;

    public JsonXmlService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> convert(String json) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("The JSON root must be an object (start with { and end with }).");
        }

        StringBuilder xml = new StringBuilder();
        List<Map<String, String>> monitor = new ArrayList<>();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<CESOPDemoReport>\n");

        Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            String elementName = toXmlName(field.getKey());
            appendElement(xml, elementName, field.getValue(), "/CESOPDemoReport/" + elementName, 1, monitor);
        }
        xml.append("</CESOPDemoReport>\n");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("fileName", "converted-cesop.xml");
        response.put("xml", xml.toString());
        response.put("monitor", monitor);
        response.put("escapedCount", monitor.size());
        response.put("note", "Generic demonstration XML; not validated against the official CESOP XSD.");
        return response;
    }

    private void appendElement(StringBuilder xml, String name, JsonNode value, String path,
                               int depth, List<Map<String, String>> monitor) {
        indent(xml, depth);
        xml.append('<').append(name).append('>');

        if (value == null || value.isNull()) {
            xml.append("</").append(name).append(">\n");
            return;
        }

        if (value.isObject()) {
            xml.append('\n');
            Iterator<Map.Entry<String, JsonNode>> fields = value.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                String childName = toXmlName(field.getKey());
                appendElement(xml, childName, field.getValue(), path + "/" + childName, depth + 1, monitor);
            }
            indent(xml, depth);
            xml.append("</").append(name).append(">\n");
            return;
        }

        if (value.isArray()) {
            xml.append('\n');
            for (int i = 0; i < value.size(); i++) {
                appendElement(xml, "item", value.get(i), path + "/item[" + i + "]", depth + 1, monitor);
            }
            indent(xml, depth);
            xml.append("</").append(name).append(">\n");
            return;
        }

        String text = value.isTextual() ? value.textValue() : value.asText();
        appendEscapedText(xml, text, path, monitor);
        xml.append("</").append(name).append(">\n");
    }

    // Escape all five requested characters explicitly in XML text nodes.
    // This produces literal entity text in the downloaded XML source.
    private void appendEscapedText(StringBuilder xml, String text, String path,
                                   List<Map<String, String>> monitor) {
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (!isLegalXml10(codePoint)) {
                throw new IllegalArgumentException("XML 1.0 does not allow character U+"
                        + String.format("%04X", codePoint) + " at " + path + ". Remove or replace it in the JSON.");
            }

            String original = new String(Character.toChars(codePoint));
            String escaped = switch (codePoint) {
                case '&' -> "&amp;";
                case '<' -> "&lt;";
                case '>' -> "&gt;";
                case '"' -> "&quot;";
                case '\'' -> "&apos;";
                default -> original;
            };
            xml.append(escaped);

            if (!original.equals(escaped)) {
                Map<String, String> row = new LinkedHashMap<>();
                row.put("xmlPath", path);
                row.put("originalCharacter", original);
                row.put("codePoint", String.format("U+%04X", codePoint));
                row.put("xmlRepresentation", escaped);
                row.put("action", "Escaped in XML source");
                monitor.add(row);
            }
        }
    }

    private boolean isLegalXml10(int cp) {
        return cp == 0x9 || cp == 0xA || cp == 0xD
                || (cp >= 0x20 && cp <= 0xD7FF)
                || (cp >= 0xE000 && cp <= 0xFFFD)
                || (cp >= 0x10000 && cp <= 0x10FFFF);
    }

    private String toXmlName(String input) {
        String name = input.replaceAll("[^A-Za-z0-9_.-]", "_");
        if (name.isEmpty() || !name.matches("[A-Za-z_].*")) name = "field_" + name;
        if (name.regionMatches(true, 0, "xml", 0, 3)) name = "field_" + name;
        return name;
    }

    private void indent(StringBuilder xml, int depth) {
        xml.append("  ".repeat(depth));
    }
}
