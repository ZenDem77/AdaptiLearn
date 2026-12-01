package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.entity.Lesson;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ResourceAuthorizationService {

    private final UserService userService;

    public ResourceAuthorizationService(UserService userService) {
        this.userService = userService;
    }

    public User requireTeacher(String email) {
        User user = userService.findByEmail(email);
        if (user.getRole() != Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only teachers can manage learning content");
        }
        return user;
    }

    public boolean isTeacher(String email) {
        return userService.findByEmail(email).getRole() == Role.TEACHER;
    }

    public void requireTeacherOwnsClassroom(String email, Classroom classroom) {
        User teacher = requireTeacher(email);
        if (classroom.getOwner() == null || !classroom.getOwner().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found");
        }
    }

    public void requireTeacherOwnsLesson(String email, Lesson lesson) {
        User teacher = requireTeacher(email);
        if (!lesson.getTeacher().getId().equals(teacher.getId())
                || lesson.getClassroom().getOwner() == null
                || !lesson.getClassroom().getOwner().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found");
        }
    }

    public void requireTeacherOwnsQuiz(String email, Quiz quiz) {
        if (quiz.getTopicKey() != null || quiz.getLesson() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found");
        }
        requireTeacherOwnsLesson(email, quiz.getLesson());
    }

    public boolean canReadQuiz(String email, Quiz quiz) {
        User user = userService.findByEmail(email);
        if (user.getRole() == Role.TEACHER) {
            if (quiz.getTopicKey() != null || quiz.getLesson() == null) return false;
            Lesson lesson = quiz.getLesson();
            return lesson.getTeacher().getId().equals(user.getId())
                    && lesson.getClassroom().getOwner() != null
                    && lesson.getClassroom().getOwner().getId().equals(user.getId());
        }
        if (!Boolean.TRUE.equals(quiz.getPublished())) return false;
        if (quiz.getTopicKey() != null) return true;
        return quiz.getLesson() != null && isEnrolled(user, quiz.getLesson().getClassroom());
    }

    public boolean canReadLesson(String email, Lesson lesson) {
        User user = userService.findByEmail(email);
        if (user.getRole() == Role.TEACHER) {
            return lesson.getTeacher().getId().equals(user.getId())
                    && lesson.getClassroom().getOwner() != null
                    && lesson.getClassroom().getOwner().getId().equals(user.getId());
        }
        return isEnrolled(user, lesson.getClassroom());
    }

    private boolean isEnrolled(User student, Classroom classroom) {
        return classroom.getStudents().stream()
                .anyMatch(enrolled -> enrolled.getId().equals(student.getId()));
    }
}
