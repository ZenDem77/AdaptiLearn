package com.csit321g4.zenzone.adaptilearn.service;

import com.csit321g4.zenzone.adaptilearn.entity.User;
import com.csit321g4.zenzone.adaptilearn.entity.Role;
import com.csit321g4.zenzone.adaptilearn.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User register(User user) {
        String normalizedEmail = normalizeEmail(user.getEmail());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        user.setFirstName(user.getFirstName().trim());
        user.setLastName(user.getLastName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRewardPoints(0);
        return userRepository.save(user);
    }

    public User findByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(normalizeEmail(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    public List<User> findStudents() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRole() == Role.STUDENT)
                .toList();
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public User update(Long id, User updated) {
        User existing = findById(id);
        if (updated.getFirstName() == null || updated.getFirstName().isBlank()
                || updated.getLastName() == null || updated.getLastName().isBlank()
                || updated.getEmail() == null || updated.getEmail().isBlank()
                || updated.getRole() == null || updated.getRewardPoints() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "First name, last name, email, role, and non-negative reward points are required");
        }
        userRepository.findByEmailIgnoreCase(normalizeEmail(updated.getEmail())).ifPresent(user -> {
            if (!user.getId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
            }
        });
        existing.setFirstName(updated.getFirstName().trim());
        existing.setLastName(updated.getLastName().trim());
        existing.setEmail(normalizeEmail(updated.getEmail()));
        existing.setRole(updated.getRole());
        existing.setRewardPoints(updated.getRewardPoints());
        if (updated.getPassword() != null && !updated.getPassword().isBlank()) {
            existing.setPassword(passwordEncoder.encode(updated.getPassword()));
        }
        return userRepository.save(existing);
    }

    public void delete(Long id) {
        userRepository.delete(findById(id));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}