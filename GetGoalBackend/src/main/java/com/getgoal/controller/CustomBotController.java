package com.getgoal.controller;

import com.getgoal.model.ChatGPTRequest;
import com.getgoal.model.ChatGptResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/bot")
public class CustomBotController {
    private final String model;
    private final String apiUrl;
    private final String apiKey;
    private final RestTemplate template;

    public CustomBotController(@Value("${gemini.model}") String model,
            @Value("${gemini.api.url}") String apiUrl,
            @Value("${gemini.api.key:}") String apiKey, RestTemplate template) {
        this.model = model;
        this.apiUrl = apiUrl;
        this.apiKey = apiKey;
        this.template = template;
    }

    @GetMapping("/chat")
    public String chat(@RequestParam("prompt") String prompt) {
        return askGemini(prompt);
    }

    @PostMapping("/chat")
    public String chat(@RequestBody ChatPrompt request) {
        return askGemini(request == null ? null : request.prompt());
    }

    public record ChatPrompt(String prompt) {}

    private String askGemini(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A prompt is required.");
        }
        if (prompt.length() > 30_000) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Prompt is too long.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Gemini API key is not configured.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        try {
            ChatGptResponse response = template.postForObject(apiUrl,
                    new HttpEntity<>(new ChatGPTRequest(model, prompt), headers), ChatGptResponse.class);
            if (response == null || response.getChoices() == null || response.getChoices().isEmpty()
                    || response.getChoices().get(0).getMessage() == null
                    || response.getChoices().get(0).getMessage().getContent() == null
                    || response.getChoices().get(0).getMessage().getContent().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini returned an empty response.");
            }
            return response.getChoices().get(0).getMessage().getContent();
        } catch (HttpClientErrorException.TooManyRequests ex) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Gemini usage limit reached. Try again later.");
        } catch (RestClientException ex) {
            // Do not forward provider error bodies, which may contain request or account details.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not reach the Gemini service.");
        }
    }
}
