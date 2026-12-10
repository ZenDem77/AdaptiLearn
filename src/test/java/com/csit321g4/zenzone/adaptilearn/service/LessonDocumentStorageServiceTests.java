package com.csit321g4.zenzone.adaptilearn.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LessonDocumentStorageServiceTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesPdfUsingSafeServerFilenameAndCanLoadAndDeleteIt() throws IOException {
        byte[] pdf = "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII);
        LessonDocumentStorageService storage = new LessonDocumentStorageService(temporaryDirectory.toString(), pdf.length);
        MockMultipartFile upload = new MockMultipartFile(
                "document",
                "C:\\teacher-files\\lesson.pdf",
                "application/pdf",
                pdf);

        LessonDocumentStorageService.StoredDocument stored = storage.store(upload);

        assertThat(stored.fileName()).isEqualTo("lesson.pdf");
        assertThat(stored.sizeBytes()).isEqualTo(pdf.length);
        assertThat(storage.load(stored.storageKey()).getInputStream().readAllBytes()).containsExactly(pdf);
        storage.delete(stored.storageKey());
        assertThatThrownBy(() -> storage.load(stored.storageKey()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsFilesThatAreNotNamedAsPdf() {
        LessonDocumentStorageService storage = new LessonDocumentStorageService(temporaryDirectory.toString(), 100);
        MockMultipartFile upload = new MockMultipartFile(
                "document",
                "lesson.txt",
                "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));

        assertThatThrownBy(() -> storage.store(upload))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsPdfExtensionWhenFileSignatureIsInvalid() {
        LessonDocumentStorageService storage = new LessonDocumentStorageService(temporaryDirectory.toString(), 100);
        MockMultipartFile upload = new MockMultipartFile(
                "document",
                "lesson.pdf",
                "application/pdf",
                "not a pdf".getBytes(StandardCharsets.US_ASCII));

        assertThatThrownBy(() -> storage.store(upload))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsPdfAboveConfiguredSizeLimit() {
        LessonDocumentStorageService storage = new LessonDocumentStorageService(temporaryDirectory.toString(), 4);
        MockMultipartFile upload = new MockMultipartFile(
                "document",
                "lesson.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));

        assertThatThrownBy(() -> storage.store(upload))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
    }
}
