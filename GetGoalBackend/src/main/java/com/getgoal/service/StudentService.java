package com.getgoal.service;

import java.util.Locale;
import org.springframework.stereotype.Service;
import com.getgoal.model.Student;
import com.getgoal.repository.StudentRepo;
import com.getgoal.temp.LoginCredentials;

@Service
public class StudentService {
    private final StudentRepo studentRepo;

    public StudentService(StudentRepo studentRepo) {
        this.studentRepo = studentRepo;
    }

    public void saveStudent(Student student) {
        if (student == null || blank(student.getName()) || blank(student.getEmail())
                || (blank(student.getRole()) && blank(student.getTech()))
                || blank(student.getLevel()) || student.getPassword() == null || student.getPassword().length() < 8) {
            throw new IllegalArgumentException("Complete all fields and use a password of at least 8 characters.");
        }
        String email = student.getEmail().trim().toLowerCase(Locale.ROOT);
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (studentRepo.findByEmailIgnoreCase(email) != null) {
            throw new DuplicateEmailException();
        }
        // Never allow a signup request to overwrite an existing document by supplying an ID.
        student.setId(null);
        student.setName(student.getName().trim());
        if (!blank(student.getRole())) student.setRole(student.getRole().trim());
        if (student.getSkills() != null) student.setSkills(student.getSkills().stream()
                .filter(value -> !blank(value)).map(String::trim).distinct().toList());
        student.setEmail(email);
        student.setPassword(PasswordHasher.hash(student.getPassword()));
        studentRepo.save(student);
    }

    public Student loginStudent(LoginCredentials credentials) {
        if (credentials == null || blank(credentials.getEmail()) || credentials.getPassword() == null) return null;
        Student student = studentRepo.findByEmailIgnoreCase(credentials.getEmail().trim());
        if (student == null || !PasswordHasher.matches(credentials.getPassword(), student.getPassword())) return null;
        if (!PasswordHasher.isHashed(student.getPassword())) {
            student.setPassword(PasswordHasher.hash(credentials.getPassword()));
            studentRepo.save(student);
        }
        return student;
    }

    public static class DuplicateEmailException extends RuntimeException {
        public DuplicateEmailException() { super("An account with this email already exists."); }
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
