package com.messaging.controller;

import com.messaging.service.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "aws.enabled", havingValue = "true")
public class FileController {

    private final S3Service s3Service;

    /**
     * Uploads a file to AWS S3 and returns the S3 key and a pre-signed download URL.
     * The pre-signed URL is valid for 1 hour.
     */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadFile(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) throws Exception {

        String s3Key = s3Service.uploadFile(file, authentication.getName());
        String presignedUrl = s3Service.generatePresignedUrl(s3Key);

        return ResponseEntity.ok(Map.of(
                "s3Key", s3Key,
                "url", presignedUrl,
                "fileName", file.getOriginalFilename()
        ));
    }

    /**
     * Generates a fresh pre-signed URL for an existing S3 file.
     * Useful when the original URL has expired.
     */
    @GetMapping("/presigned-url")
    public ResponseEntity<Map<String, String>> getPresignedUrl(@RequestParam String s3Key) {
        String url = s3Service.generatePresignedUrl(s3Key);
        return ResponseEntity.ok(Map.of("url", url));
    }
}
