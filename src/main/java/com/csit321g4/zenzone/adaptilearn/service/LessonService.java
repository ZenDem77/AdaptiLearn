package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.LessonRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.repository.LessonRepository;
import com.csit321g4.zenzone.adaptilearn.repository.ClassroomRepository;
import com.csit321g4.zenzone.adaptilearn.repository.ProgressRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class LessonService {

    private final LessonRepository lessonRepository;
    private final ClassroomRepository classroomRepository;
    private final UserService userService;
    private final ClassroomService classroomService;
    private final LessonDocumentStorageService lessonDocumentStorageService;
    private final QuizRepository quizRepository;
    private final ProgressRepository progressRepository;

    public LessonService(
            LessonRepository lessonRepository,
            ClassroomRepository classroomRepository,
            UserService userService,
            ClassroomService classroomService,
            LessonDocumentStorageService lessonDocumentStorageService,
            QuizRepository quizRepository,
            ProgressRepository progressRepository) {
        this.lessonRepository = lessonRepository;
        this.classroomRepository = classroomRepository;
        this.userService = userService;
        this.classroomService = classroomService;
        this.lessonDocumentStorageService = lessonDocumentStorageService;
        this.quizRepository = quizRepository;
        this.progressRepository = progressRepository;
    }

    public Lesson create(LessonRequest request, String email) {
        Lesson lesson = new Lesson();
        apply(lesson, request, requireTeacher(email), email);
        return lessonRepository.save(lesson);
    }

    public Lesson createWithDocument(LessonRequest request, MultipartFile document, String email) {
        Lesson lesson = new Lesson();
        apply(lesson, request, requireTeacher(email), email);
        LessonDocumentStorageService.StoredDocument storedDocument = storeDocument(document);
        if (storedDocument != null) setDocument(lesson, storedDocument);
        try {
            return lessonRepository.save(lesson);
        } catch (DataAccessException exception) {
            cleanupNewDocument(storedDocument, exception);
            throw exception;
        }
    }

    public List<Lesson> findAll(String email) {
        User user = userService.findByEmail(email);
        if (user.getRole() == Role.TEACHER) {
            return lessonRepository.findByTeacherId(user.getId()).stream()
                    .filter(lesson -> lesson.getClassroom().getOwner() != null
                            && lesson.getClassroom().getOwner().getId().equals(user.getId()))
                    .toList();
        }
        List<Long> classroomIds = classroomRepository.findByStudentsId(user.getId()).stream()
                .map(Classroom::getId)
                .toList();
        return classroomIds.isEmpty()
                ? List.of()
                : lessonRepository.findByClassroomIdIn(classroomIds);
    }

    public Lesson findById(Long id, String email) {
        User user = userService.findByEmail(email);
        Lesson lesson = lessonRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
        if (user.getRole() == Role.TEACHER) {
            requireTeacherOwns(lesson, user);
        } else if (lesson.getClassroom().getStudents().stream()
                .noneMatch(student -> student.getId().equals(user.getId()))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found");
        }
        return lesson;
    }

    public Lesson update(Long id, LessonRequest request, String email) {
        User teacher = requireTeacher(email);
        Lesson lesson = findById(id, email);
        apply(lesson, request, teacher, email);
        return lessonRepository.save(lesson);
    }

    public Lesson updateWithDocument(
            Long id,
            LessonRequest request,
            MultipartFile document,
            boolean removeDocument,
            String email) {
        User teacher = requireTeacher(email);
        Lesson lesson = findById(id, email);
        String previousStorageKey = lesson.getDocumentStorageKey();
        apply(lesson, request, teacher, email);

        LessonDocumentStorageService.StoredDocument storedDocument = storeDocument(document);
        if (storedDocument != null) {
            setDocument(lesson, storedDocument);
        } else if (removeDocument) {
            clearDocument(lesson);
        }

        try {
            Lesson savedLesson = lessonRepository.save(lesson);
            if (previousStorageKey != null && !previousStorageKey.equals(savedLesson.getDocumentStorageKey())) {
                lessonDocumentStorageService.delete(previousStorageKey);
            }
            return savedLesson;
        } catch (DataAccessException exception) {
            cleanupNewDocument(storedDocument, exception);
            throw exception;
        }
    }

    public void delete(Long id, String email) {
        requireTeacher(email);
        Lesson lesson = findById(id, email);
        boolean hasLinkedQuizzes = quizRepository.existsByLessonId(id);
        boolean hasStudentProgress = progressRepository.existsByLessonId(id);
        if (hasLinkedQuizzes || hasStudentProgress) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    lessonDeletionConflictMessage(hasLinkedQuizzes, hasStudentProgress));
        }
        try {
            lessonRepository.delete(lesson);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This lesson is still referenced by other records, so it can't be deleted.",
                    exception);
        }
        lessonDocumentStorageService.delete(lesson.getDocumentStorageKey());
    }

    private String lessonDeletionConflictMessage(boolean hasLinkedQuizzes, boolean hasStudentProgress) {
        if (hasLinkedQuizzes && hasStudentProgress) {
            return "This lesson still has linked quizzes and student progress records. Remove those references before deleting the lesson.";
        }
        if (hasLinkedQuizzes) {
            return "This lesson still has linked quizzes. Delete or move those quizzes before deleting the lesson; quizzes with student attempts cannot be deleted.";
        }
        return "Student progress records are linked to this lesson. Remove those records before deleting the lesson.";
    }

    private void apply(Lesson lesson, LessonRequest request, User teacher, String email) {
        lesson.setTitle(request.title());
        lesson.setDescription(request.description());
        lesson.setContent(request.content());
        lesson.setTeacher(teacher);
        lesson.setClassroom(classroomService.findById(request.classroomId(), email));
    }

    private LessonDocumentStorageService.StoredDocument storeDocument(MultipartFile document) {
        return document == null || document.isEmpty()
                ? null
                : lessonDocumentStorageService.store(document);
    }

    private void setDocument(Lesson lesson, LessonDocumentStorageService.StoredDocument document) {
        lesson.setDocumentStorageKey(document.storageKey());
        lesson.setDocumentFileName(document.fileName());
        lesson.setDocumentSizeBytes(document.sizeBytes());
    }

    private void clearDocument(Lesson lesson) {
        lesson.setDocumentStorageKey(null);
        lesson.setDocumentFileName(null);
        lesson.setDocumentSizeBytes(null);
    }

    private void cleanupNewDocument(
            LessonDocumentStorageService.StoredDocument document,
            DataAccessException originalException) {
        if (document == null) return;
        try {
            lessonDocumentStorageService.delete(document.storageKey());
        } catch (ResponseStatusException cleanupException) {
            originalException.addSuppressed(cleanupException);
        }
    }

    private User requireTeacher(String email) {
        User teacher = userService.findByEmail(email);
        if (teacher.getRole() != Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only teachers can manage lessons");
        }
        return teacher;
    }

    private void requireTeacherOwns(Lesson lesson, User teacher) {
        if (!lesson.getTeacher().getId().equals(teacher.getId())
                || lesson.getClassroom().getOwner() == null
                || !lesson.getClassroom().getOwner().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found");
        }
    }
}