package com.nchl.javaparser.controller;

import com.nchl.javaparser.service.DynamicAnalysisService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/api/ast")
public class AnalysisController {

    private final DynamicAnalysisService dynamicService;

    public AnalysisController(DynamicAnalysisService dynamicService) {
        this.dynamicService = dynamicService;
    }

    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> analyzeJavaFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
        }

        try {
            // Create temp file with original name first
            Path uploadTemp = Files.createTempFile("upload_", ".tmp");
            file.transferTo(uploadTemp);

            try {
                Map<String, Object> results = dynamicService.analyze(uploadTemp);
                return ResponseEntity.ok(results);
            } finally {
                Files.deleteIfExists(uploadTemp);
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "error", "Analysis failed",
                    "message", e.getMessage()
            ));
        }
    }
}