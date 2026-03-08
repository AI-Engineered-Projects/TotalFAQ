package com.ai.engineered.totalfaq.controller;

import com.ai.engineered.totalfaq.service.IngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;


@RestController
public class IngestionController {

    private static final Logger log = LoggerFactory.getLogger(IngestionController.class);

    private final IngestionService ingestionService;

    public IngestionController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/api/v1/files/ingest")
    public ResponseEntity<String> handleFileUploads(@RequestParam("file") MultipartFile file,
                                                    @RequestParam("ingestType") String ingestType) {
        log.info("Received file upload request: filename={}, ingestType={}", file.getOriginalFilename(), ingestType);

        try{
            byte[] fileContent = file.getBytes();
            ingestionService.ingest(fileContent, file.getOriginalFilename(), ingestType);
            return ResponseEntity.ok("File ingested successfully");
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to process the file.");
        }
    }

}
