package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.entity.Progress;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.ProgressRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProgressService {

    private final ProgressRepository progressRepository;
    private final UserService userService;

    public ProgressService(ProgressRepository progressRepository, UserService userService) {
        this.progressRepository = progressRepository;
        this.userService = userService;
    }

    public List<Progress> findAll(String email, Long userId, Long lessonId) {
        User user = requireStudent(email);
        if (userId != null && !userId.equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Students can only view their own progress");
        }
        return progressRepository.findByUserId(user.getId()).stream()
                .filter(progress -> lessonId == null || progress.getLesson().getId().equals(lessonId))
                .toList();
    }

    public Progress findById(Long id, String email) {
        User user = requireStudent(email);
        Progress progress = progressRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Progress not found"));
        if (!progress.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Progress not found");
        }
        return progress;
    }

    private User requireStudent(String email) {
        User student = userService.findByEmail(email);
        if (student.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only students can view personal progress");
        }
        return student;
    }
}
