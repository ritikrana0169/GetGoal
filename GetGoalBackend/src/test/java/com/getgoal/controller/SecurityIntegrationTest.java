package com.getgoal.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.getgoal.model.Student;
import com.getgoal.service.StudentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "spring.data.mongodb.uri=mongodb://localhost:27017/interviewprime")
@AutoConfigureMockMvc
class SecurityIntegrationTest {
    @Autowired MockMvc mvc;
    @MockBean StudentService students;

    @Test void anonymousUserCannotCallGemini() throws Exception {
        mvc.perform(get("/bot/chat").param("prompt", "hello")).andExpect(status().isUnauthorized());
        mvc.perform(post("/bot/chat").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"prompt\":\"hello\"}")).andExpect(status().isUnauthorized());
    }

    @Test void signupAndLoginRequireCsrf() throws Exception {
        mvc.perform(post("/add").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test void loginCreatesAuthenticatedSession() throws Exception {
        Student student = new Student(null, "Test", 25, "0000000000", "test@example.invalid", "hash", "Java", "beginner", true, null, null);
        when(students.loginStudent(any())).thenReturn(student);
        MockHttpSession anonymous = new MockHttpSession();
        MvcResult login = mvc.perform(post("/login").session(anonymous).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.invalid\",\"password\":\"test-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills[0]").value("Java"))
                .andExpect(jsonPath("$.level").value("beginner"))
                .andReturn();
        MockHttpSession loggedIn = (MockHttpSession) login.getRequest().getSession(false);
        org.junit.jupiter.api.Assertions.assertNotNull(loggedIn);
        org.junit.jupiter.api.Assertions.assertNotEquals(anonymous.getId(), loggedIn.getId());
        mvc.perform(get("/bot/chat").session(loggedIn).param("prompt", ""))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/bot/chat").session(loggedIn).contentType(MediaType.APPLICATION_JSON)
                .content("{\"prompt\":\"hello\"}")).andExpect(status().isForbidden());
    }
}
