package com.csit321g4.zenzone.adaptilearn.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class LessonDocumentStorageService {

    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final Path storageDirectory;
    private final long maximumFileSizeBytes;

    public LessonDocumentStorageService(
            @Value("${app.lesson-storage.directory:./data/lesson-files}") String storageDirectory,
            @Value("${app.lesson-storage.max-file-size-bytes:3145728}") long maximumFileSizeBytes) {
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
        this.maximumFileSizeBytes = maximumFileSizeBytes;
    }

    public StoredDocument store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a PDF file to upload");
        }
        if (file.getSize() > maximumFileSizeBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Lesson PDFs must be 3 MB or smaller");
        }

        String fileName = safeFileName(file.getOriginalFilename());
        if (!fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF files can be uploaded");
        }
        verifyPdfSignature(file);

        String storageKey = UUID.randomUUID().toString();
        Path destination = storageDirectory.resolve(storageKey + ".pdf");
        try {
            Files.createDirectories(storageDirectory);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, destination);
            }
        } catch (IOException exception) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store the lesson PDF", exception);
        }

        return new StoredDocument(storageKey, fileName, file.getSize());
    }

    public Resource load(String storageKey) {
        Path file = resolve(storageKey);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson PDF not found");
        }
        return new FileSystemResource(file);
    }

    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) return;
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not remove the lesson PDF", exception);
        }
    }

    private void verifyPdfSignature(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            byte[] signature = input.readNBytes(PDF_SIGNATURE.length);
            if (!java.util.Arrays.equals(signature, PDF_SIGNATURE)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected file is not a valid PDF");
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded lesson PDF", exception);
        }
    }

    private String safeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF file must have a filename");
        }
        String normalized = originalFileName.replace('\\', '/');
        String fileName = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        if (fileName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF file must have a filename");
        }
        return fileName.length() <= 255 ? fileName : fileName.substring(fileName.length() - 255);
    }

    private Path resolve(String storageKey) {
        try {
            UUID.fromString(storageKey);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson PDF not found");
        }
        Path file = storageDirectory.resolve(storageKey + ".pdf").normalize();
        if (!file.startsWith(storageDirectory)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson PDF not found");
        }
        return file;
    }

    public record StoredDocument(String storageKey, String fileName, long sizeBytes) {
    }
}
