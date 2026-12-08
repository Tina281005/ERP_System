package com.example.demo;

import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

public class GeminiAPIService {
    private static final String API_URL = "https://generativelanguage.googleapis.com/v1beta/models";
    private static final String API_KEY = System.getenv().getOrDefault("GEMINI_API_KEY", "");

    public String getGeminiModels() {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + API_KEY);

        HttpEntity<String> entity = new HttpEntity<>(headers);
        ResponseEntity<String> response = restTemplate.exchange(API_URL, HttpMethod.GET, entity, String.class);

        return response.getBody();
    }
}
