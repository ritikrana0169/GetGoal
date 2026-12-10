package com.getgoal.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

class CustomBotControllerTest {
    private static final String URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
    private final RestTemplate client = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();

    @Test void sendsPromptToGeminiAndReturnsAnswer() {
        server.expect(once(), requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(content().json("{\"model\":\"gemini-3.5-flash-lite\",\"messages\":[{\"role\":\"user\",\"content\":\"Ask a question\"}]}"))
                .andRespond(withSuccess("{\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"What is Java?\"}}]}", MediaType.APPLICATION_JSON));
        assertEquals("What is Java?", controller("test-key").chat("Ask a question"));
        server.verify();
    }

    @Test void missingKeyFailsWithoutCallingProvider() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> controller("").chat("Hello"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        server.verify();
    }

    @Test void usageLimitIsReportedWithoutExposingProviderBody() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("private provider detail"));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> controller("test-key").chat("Hello"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertFalse(ex.getReason().contains("private provider detail"));
        server.verify();
    }

    @Test void emptyProviderResponseReturnsGatewayError() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> controller("test-key").chat("Hello"));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        server.verify();
    }

    @Test void postEndpointAcceptsPromptBody() throws Exception {
        server.expect(requestTo(URL))
                .andExpect(content().json("{\"model\":\"gemini-3.5-flash-lite\",\"messages\":[{\"role\":\"user\",\"content\":\"Ask something new\"}]}"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"What is inheritance?\"}}]}", MediaType.APPLICATION_JSON));
        MockMvcBuilders.standaloneSetup(controller("test-key")).build()
                .perform(post("/bot/chat").contentType(MediaType.APPLICATION_JSON).content("{\"prompt\":\"Ask something new\"}"))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string("What is inheritance?"));
        server.verify();
    }

    private CustomBotController controller(String key) {
        return new CustomBotController("gemini-3.5-flash-lite", URL, key, client);
    }
}
