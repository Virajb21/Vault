package com.example.vault.repository;

import com.example.vault.model.FileMetadata;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FileMetadataRepository extends JpaRepository<FileMetadata, Long> {
    List<FileMetadata> findByUserId(Long userId);
    List<FileMetadata> findByUserIdAndOriginalFileNameContainingIgnoreCase(Long userId, String query);

}