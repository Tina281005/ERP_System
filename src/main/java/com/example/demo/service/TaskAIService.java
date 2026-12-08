package com.example.demo.service;

import com.example.demo.model.Employee;
import com.example.demo.repository.EmployeeRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TaskAIService {

    private static final Logger log = LoggerFactory.getLogger(TaskAIService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final EmployeeRepository employeeRepository;

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    public TaskAIService(EmployeeRepository employeeRepository, RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.employeeRepository = employeeRepository;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    private String callGeminiAPI(String prompt) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);
        
        Map<String, Object> requestBody = new HashMap<>();
        Map<String, Object> content = new HashMap<>();
        content.put("parts", List.of(Map.of("text", prompt)));
        
        requestBody.put("contents", List.of(content));
        requestBody.put("generationConfig", Map.of(
            "maxOutputTokens", 2048,
            "temperature", 0.7,
            "topP", 0.8,
            "topK", 40
        ));

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                apiUrl,
                request,
                String.class
            );

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new Exception("Error calling Gemini API: " + response.getStatusCode());
            }

            return response.getBody();
        } catch (Exception e) {
            throw new Exception("Error calling Gemini API: " + e.getMessage());
        }
    }

    public Map<String, String> suggestEmployeeForTask(String taskTitle, String description) throws Exception {
        List<Employee> employees = employeeRepository.findAll();
        
        StringBuilder employeeInfo = new StringBuilder();
        for (Employee emp : employees) {
            employeeInfo.append(String.format(
                "Employee ID: %s\nName: %s\nDepartment: %s\nDesignation: %s\n\n",
                emp.getEmployeeId(),
                emp.getName(),
                emp.getDepartment(),
                emp.getDesignation()
            ));
        }

        String prompt = buildTaskAssignmentPrompt(taskTitle, description, employeeInfo.toString());
        String response = callGeminiAPI(prompt);
        
        try {
            Map<String, Object> rawResult = objectMapper.readValue(response, new TypeReference<Map<String, Object>>() {});
            
            if (rawResult.containsKey("candidates")) {
                List<Map<String, Object>> candidates = (List<Map<String, Object>>) rawResult.get("candidates");
                if (!candidates.isEmpty()) {
                    Map<String, Object> firstCandidate = candidates.get(0);
                    if (firstCandidate.containsKey("content")) {
                        Map<String, Object> content = (Map<String, Object>) firstCandidate.get("content");
                        if (content.containsKey("parts")) {
                            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
                            if (!parts.isEmpty()) {
                                String jsonResponse = parts.get(0).get("text").toString().trim();
                                
                                int startIndex = jsonResponse.indexOf("{");
                                int endIndex = jsonResponse.lastIndexOf("}") + 1;
                                if (startIndex >= 0 && endIndex > startIndex) {
                                    jsonResponse = jsonResponse.substring(startIndex, endIndex);
                                }
                                
                                jsonResponse = jsonResponse.replaceAll("\\\\n", "")
                                                     .replaceAll("\\\\\"", "\"")
                                                     .replaceAll("\\\\", "")
                                                     .replaceAll("^\"|\"$", "");
                                
                                Map<String, String> result = objectMapper.readValue(
                                    jsonResponse,
                                    new TypeReference<Map<String, String>>() {}
                                );
                                
                                String employeeId = result.get("employee_id");
                                String reasoning = result.get("reasoning");
                                
                                if (employeeId == null || reasoning == null) {
                                    throw new Exception("Missing required fields in AI response");
                                }
                                
                                // Verify that the suggested employee exists
                                if (!employeeRepository.findByEmployeeId(employeeId).isPresent()) {
                                    return Map.of(
                                        "employee_id", "",
                                        "reasoning", "AI suggested an invalid employee. Please assign manually."
                                    );
                                }
                                
                                return result;
                            }
                        }
                    }
                }
            }
            
            return Map.of(
                "employee_id", "",
                "reasoning", "Could not process AI response. Please assign manually."
            );
            
        } catch (Exception e) {
            log.error("Error processing AI response: " + e.getMessage());
            return Map.of(
                "employee_id", "",
                "reasoning", "Error processing AI response: " + e.getMessage()
            );
        }
    }

    private String buildTaskAssignmentPrompt(String taskTitle, String description, String employeeInfo) {
        return "You are an AI model assisting in task assignment decisions for the company's HR module. " +
               "Your goal is to suggest the most suitable employee for a given task based on their department and designation. " +
               "Consider the following factors:\n\n" +
               "1. Task relevance to department\n" +
               "2. Employee's role and responsibilities\n" +
               "3. Technical vs. non-technical tasks\n" +
               "4. Department-specific assignments\n\n" +
               "Task Details:\n" +
               "Title: " + taskTitle + "\n" +
               "Description: " + description + "\n\n" +
               "Available Employees:\n" + employeeInfo + "\n" +
               "Return ONLY your decision in the following strict JSON format:\n" +
               "{\n" +
               "  \"employee_id\": \"ID of the most suitable employee\",\n" +
               "  \"reasoning\": \"Detailed explanation of why this employee is the best fit\"\n" +
               "}\n\n" +
               "Assignment Guidelines:\n" +
               "1. Technical Tasks:\n" +
               "   - Assign to employees in IT/Engineering departments\n" +
               "   - Match task complexity with designation level\n" +
               "2. HR Tasks:\n" +
               "   - Assign to HR department employees\n" +
               "   - Consider experience level for sensitive tasks\n" +
               "3. Financial Tasks:\n" +
               "   - Assign to Finance/Accounting department\n" +
               "   - Match with appropriate designation level\n" +
               "4. General Tasks:\n" +
               "   - Can be assigned across departments\n" +
               "   - Consider workload distribution\n";
    }
} 