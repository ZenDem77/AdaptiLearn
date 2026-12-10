package com.csit321g4.zenzone.adaptilearn.controller;

import com.csit321g4.zenzone.adaptilearn.dto.LessonRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.service.LessonDocumentStorageService;
import com.csit321g4.zenzone.adaptilearn.service.LessonService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.security.Principal;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/lessons")
public class LessonController {

    private final LessonService lessonService;
    private final LessonDocumentStorageService lessonDocumentStorageService;

    public LessonController(LessonService lessonService, LessonDocumentStorageService lessonDocumentStorageService) {
        this.lessonService = lessonService;
        this.lessonDocumentStorageService = lessonDocumentStorageService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Lesson create(@Valid @RequestBody LessonRequest request, Principal principal) {
        return lessonService.create(request, principal.getName());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Lesson createWithDocument(
            @Valid @RequestPart("lesson") LessonRequest request,
            @RequestPart(value = "document", required = false) MultipartFile document,
            Principal principal) {
        return lessonService.createWithDocument(request, document, principal.getName());
    }

    @GetMapping
    public List<Lesson> findAll(Principal principal) {
        return lessonService.findAll(principal.getName());
    }

    @GetMapping("/{id}")
    public Lesson findById(@PathVariable Long id, Principal principal) {
        return lessonService.findById(id, principal.getName());
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Lesson update(@PathVariable Long id, @Valid @RequestBody LessonRequest request, Principal principal) {
        return lessonService.update(id, request, principal.getName());
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Lesson updateWithDocument(
            @PathVariable Long id,
            @Valid @RequestPart("lesson") LessonRequest request,
            @RequestPart(value = "document", required = false) MultipartFile document,
            @RequestParam(defaultValue = "false") boolean removeDocument,
            Principal principal) {
        return lessonService.updateWithDocument(id, request, document, removeDocument, principal.getName());
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<Resource> getDocument(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean download,
            Principal principal) {
        Lesson lesson = lessonService.findById(id, principal.getName());
        String storageKey = lesson.getDocumentStorageKey();
        if (storageKey == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson PDF not found");
        }

        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(lesson.getDocumentFileName(), StandardCharsets.UTF_8)
                .build();
        ResponseEntity.BodyBuilder response = ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString());
        if (lesson.getDocumentSizeBytes() != null) {
            response.contentLength(lesson.getDocumentSizeBytes());
        }
        return response.body(lessonDocumentStorageService.load(storageKey));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal principal) {
        lessonService.delete(id, principal.getName());
    }
}