package com.getgoal.controller;

import java.util.Map;
import java.util.List;
import java.util.Arrays;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import com.getgoal.model.Student;
import com.getgoal.service.StudentService;
import com.getgoal.temp.LoginCredentials;

@RestController
public class StudentController {
    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping("/add")
    public ResponseEntity<Map<String, String>> saveStudentHandler(@RequestBody Student student) {
        try {
            studentService.saveStudent(student);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Account created."));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (StudentService.DuplicateEmailException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<StudentProfile> loginStudentHandler(@RequestBody LoginCredentials credentials, HttpServletRequest request, HttpServletResponse response) {
        Student student = studentService.loginStudent(credentials);
        if (student == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        // Replace the anonymous session and persist the authenticated security context.
        if (request.getSession(false) != null) request.getSession(false).invalidate();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(student.getEmail(), null, List.of()));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        List<String> skills = student.getSkills();
        if (skills == null && student.getTech() != null) {
            skills = Arrays.stream(student.getTech().split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
        }
        return ResponseEntity.ok(new StudentProfile(student.getName(), student.getTech(), student.getLevel(),
                student.getRole(), skills == null ? List.of() : skills));
    }

    public record StudentProfile(String name, String tech, String level, String role, List<String> skills) {}
}
