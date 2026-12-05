package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.dto.ClassroomRequest;
import com.csit321g4.zenzone.adaptilearn.entity.Classroom;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.repository.ClassroomRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.ArrayList;

@Service
public class ClassroomService {

    private final ClassroomRepository classroomRepository;
    private final UserService userService;

    public ClassroomService(ClassroomRepository classroomRepository, UserService userService) {
        this.classroomRepository = classroomRepository;
        this.userService = userService;
    }

    public Classroom create(ClassroomRequest request, String email) {
        User teacher = requireTeacher(email);
        return classroomRepository.save(apply(new Classroom(), request, teacher));
    }

    public List<Classroom> findAll(String email) {
        User teacher = requireTeacher(email);
        return classroomRepository.findByOwnerId(teacher.getId());
    }

    public Classroom findById(Long id, String email) {
        User teacher = requireTeacher(email);
        Classroom classroom = classroomRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found"));
        requireOwner(classroom, teacher);
        return classroom;
    }

    public Classroom update(Long id, ClassroomRequest request, String email) {
        User teacher = requireTeacher(email);
        return classroomRepository.save(apply(findById(id, email), request, teacher));
    }

    public void delete(Long id, String email) {
        classroomRepository.delete(findById(id, email));
    }

    private Classroom apply(Classroom classroom, ClassroomRequest request, User teacher) {
        classroom.setName(request.name());
        classroom.setSubject(request.subject());
        classroom.setJoinCode(request.joinCode());
        classroom.setOwner(teacher);
        List<User> students = new ArrayList<>();
        for (Long studentId : request.studentIds()) {
            User student = userService.findById(studentId);
            if (student.getRole() != Role.STUDENT) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only students can be enrolled in a classroom");
            }
            students.add(student);
        }
        classroom.setStudents(students);
        return classroom;
    }

    private User requireTeacher(String email) {
        User teacher = userService.findByEmail(email);
        if (teacher.getRole() != Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only teachers can manage classrooms");
        }
        return teacher;
    }

    private void requireOwner(Classroom classroom, User teacher) {
        if (classroom.getOwner() == null || !classroom.getOwner().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found");
        }
    }
}
