package com.example.vault.controller;

import com.example.vault.model.FileMetadata;
import com.example.vault.model.User;
import com.example.vault.repository.UserRepository;
import com.example.vault.service.FileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/files")
public class FileController {
    private final FileService fileService;
    @Autowired
    private UserRepository userRepository;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    // Upload a file (will be encrypted before saving)
    @PostMapping("/upload")
    public ResponseEntity<FileMetadata> upload(@RequestParam("file") MultipartFile file, Authentication auth) throws Exception {
        Long userId = getUserIdFromAuth(auth);
        FileMetadata meta = fileService.saveFile(file, userId);
        return ResponseEntity.ok(meta);
    }

    // Download a file (will be decrypted before sending)
    @GetMapping("/download/{id}")
    public ResponseEntity<ByteArrayResource> download(@PathVariable Long id, Authentication auth) throws Exception {
        Long userId = getUserIdFromAuth(auth);
        byte[] data = fileService.downloadFile(id, userId);

        FileMetadata meta = fileService.getFileMetadata(id);

        ByteArrayResource resource = new ByteArrayResource(data);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + meta.getOriginalFileName() + "\"")
                .contentType(MediaType.parseMediaType(meta.getContentType() != null ? meta.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE))
                .body(resource);
    }

    // List all files for the current user
    @GetMapping("")
    public ResponseEntity<List<FileMetadata>> listAllFiles(Authentication authentication) {
        Long userId = getUserIdFromAuth(authentication);
        List<FileMetadata> files = fileService.getFilesForUser(userId);
        return ResponseEntity.ok(files);
    }

    // Delete a file
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteFile(@PathVariable Long id, Authentication auth) {
        Long userId = getUserIdFromAuth(auth);

        try {
            boolean deleted = fileService.deleteFile(id, userId);
            if (deleted) {
                return ResponseEntity.ok("File deleted successfully.");
            } else {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Access denied.");
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    // Search files by name
    @GetMapping("/search")
    public ResponseEntity<List<FileMetadata>> searchFiles(@RequestParam String query, Authentication auth) {
        Long userId = getUserIdFromAuth(auth);
        List<FileMetadata> results = fileService.searchFilesByName(query, userId);
        return ResponseEntity.ok(results);
    }

    // Helper method: extract userId from JWT Authentication
    private Long getUserIdFromAuth(Authentication auth) {
        org.springframework.security.core.userdetails.User principal =
                (org.springframework.security.core.userdetails.User) auth.getPrincipal();
        String email = principal.getUsername();
        return userRepository.findByEmail(email)
                .map(User::getId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}
