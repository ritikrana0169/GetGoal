package com.getgoal.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.getgoal.model.Student;
import com.getgoal.repository.StudentRepo;
import com.getgoal.temp.LoginCredentials;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class StudentServiceTest {
    private final StudentRepo repo = mock(StudentRepo.class);
    private final StudentService service = new StudentService(repo);

    private Student student() {
        return new Student(null, "Ritik", 25, "1234567890", "Ritik@Example.com", "Password123", "Java", "beginner", true, null, null);
    }

    @Test void registrationNormalizesEmailAndHashesPassword() {
        service.saveStudent(student());
        ArgumentCaptor<Student> saved = ArgumentCaptor.forClass(Student.class);
        verify(repo).save(saved.capture());
        assertEquals("ritik@example.com", saved.getValue().getEmail());
        assertTrue(PasswordHasher.isHashed(saved.getValue().getPassword()));
        assertTrue(PasswordHasher.matches("Password123", saved.getValue().getPassword()));
    }

    @Test void rejectsDuplicateEmail() {
        when(repo.findByEmailIgnoreCase("ritik@example.com")).thenReturn(student());
        assertThrows(StudentService.DuplicateEmailException.class, () -> service.saveStudent(student()));
        verify(repo, never()).save(any());
    }

    @Test void legacyPasswordIsCaseSensitiveAndUpgradedAfterLogin() {
        Student legacy = student();
        when(repo.findByEmailIgnoreCase("Ritik@Example.com")).thenReturn(legacy);
        assertNull(service.loginStudent(new LoginCredentials("Ritik@Example.com", "password123")));
        verify(repo, never()).save(any());
        assertNotNull(service.loginStudent(new LoginCredentials("Ritik@Example.com", "Password123")));
        assertTrue(PasswordHasher.isHashed(legacy.getPassword()));
        verify(repo).save(legacy);
    }

    @Test void rejectsInvalidDetails() {
        Student student = student();
        student.setPassword("short");
        assertThrows(IllegalArgumentException.class, () -> service.saveStudent(student));
        verify(repo, never()).save(any());
    }

    @Test void acceptsNonTechnicalRoleWithoutAgeOrMobileAndNormalizesSkills() {
        Student student = new Student();
        student.setName("  Ritik  ");
        student.setEmail("hr@example.com");
        student.setPassword("Password123");
        student.setRole("  HR Manager  ");
        student.setSkills(List.of(" Recruitment ", "", "Conflict resolution"));
        student.setLevel("intermediate");
        service.saveStudent(student);
        assertEquals("HR Manager", student.getRole());
        assertEquals(List.of("Recruitment", "Conflict resolution"), student.getSkills());
        assertNull(student.getAge());
        assertNull(student.getMobile());
        verify(repo).save(student);
    }

    @Test void skillsAreOptionalButRoleIsRequiredForNewProfiles() {
        Student student = student();
        student.setTech(null);
        student.setRole("Sales Manager");
        service.saveStudent(student);
        assertNull(student.getSkills());
        student.setRole(null);
        assertThrows(IllegalArgumentException.class, () -> service.saveStudent(student));
    }
}
