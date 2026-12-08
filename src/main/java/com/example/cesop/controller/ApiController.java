package com.example.cesop.controller;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import com.example.cesop.service.JsonXmlService;
import com.example.cesop.service.XmlRestoreService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final JsonXmlService converter;
    private final XmlRestoreService restorer;

    public ApiController(JsonXmlService converter, XmlRestoreService restorer) {
        this.converter = converter;
        this.restorer = restorer;
    }

    @PostMapping(value = "/convert", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> convert(@RequestBody String json) throws Exception {
        return converter.convert(json);
    }

    @PostMapping(value = "/reconvert", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, String> reconvert(@RequestParam("file") MultipartFile file) throws Exception {
        if (file.isEmpty()) throw new IllegalArgumentException("Please select an XML file.");
        String xml = new String(file.getBytes(), StandardCharsets.UTF_8);
        return Map.of("fileName", "restored-xml.xml", "xml", restorer.restore(xml));
    }
}
