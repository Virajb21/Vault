package com.example.vault.service;

import com.example.vault.model.FileMetadata;
import com.example.vault.repository.FileMetadataRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class FileService {
    private final FileMetadataRepository fileRepo;
    private final CryptoService cryptoService;

    @Value("${file.upload-dir}")
    private String uploadDir;

    public FileService(FileMetadataRepository fileRepo, CryptoService cryptoService) {
        this.fileRepo = fileRepo;
        this.cryptoService = cryptoService;
    }

    // 🔐 Save file with AES-GCM encryption
    public FileMetadata saveFile(MultipartFile file, Long userId) throws IOException {
        String storedFileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path path = Paths.get(uploadDir, storedFileName);

        // Encrypt while writing to disk
        byte[] iv;
        try (InputStream in = file.getInputStream();
             OutputStream out = Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
            iv = cryptoService.encryptStream(in, out);
        } catch (Exception e) {
            throw new IOException("File encryption failed", e);
        }

        FileMetadata meta = new FileMetadata();
        meta.setOriginalFileName(file.getOriginalFilename());
        meta.setStoredFileName(storedFileName);
        meta.setFilePath(path.toString());
        meta.setContentType(file.getContentType());
        meta.setUploadTime(LocalDateTime.now());
        meta.setUserId(userId);
        meta.setExpiryTime(LocalDateTime.now().plusDays(7)); // default 7-day expiry
        meta.setIv(Base64.getEncoder().encodeToString(iv));  // ✅ store IV as Base64 string
        meta.setEncryptionAlgorithm(cryptoService.getAlgorithmName());

        return fileRepo.save(meta);
    }

    // 🔓 Decrypt file before returning
    public byte[] downloadFile(Long fileId, Long currentUserId) throws IOException {
        FileMetadata meta = fileRepo.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));

        if (!meta.getUserId().equals(currentUserId)) {
            throw new SecurityException("Access denied");
        }

        if (meta.getExpiryTime() != null && meta.getExpiryTime().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("File expired");
        }

        Path path = Paths.get(meta.getFilePath());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (InputStream in = Files.newInputStream(path);
             OutputStream out = baos) {
            byte[] iv = Base64.getDecoder().decode(meta.getIv()); // ✅ convert back to bytes
            cryptoService.decryptStream(in, out, iv);
        } catch (Exception e) {
            throw new IOException("File decryption failed", e);
        }

        return baos.toByteArray();
    }

    public List<FileMetadata> getFilesForUser(Long userId) {
        return fileRepo.findByUserId(userId);
    }

    public boolean deleteFile(Long fileId, Long currentUserId) {
        FileMetadata file = fileRepo.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));

        if (!file.getUserId().equals(currentUserId)) {
            throw new SecurityException("You are not authorized to delete this file.");
        }

        // Delete file from disk
        File physicalFile = new File(file.getFilePath());
        if (physicalFile.exists()) {
            physicalFile.delete();
        }

        // Delete metadata
        fileRepo.deleteById(fileId);
        return true;
    }

    public List<FileMetadata> searchFilesByName(String query, Long currentUserId) {
        return fileRepo.findByUserIdAndOriginalFileNameContainingIgnoreCase(currentUserId, query);
    }

    public FileMetadata getFileMetadata(Long fileId) {
        return fileRepo.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));
    }
}
