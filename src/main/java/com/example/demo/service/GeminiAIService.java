package com.example.demo.service;

import com.example.demo.model.Employee;
import com.example.demo.model.LeaveRequest;
import com.example.demo.model.LeaveStatus;
import com.example.demo.repository.LeaveRequestRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class GeminiAIService {

    private static final Logger log = LoggerFactory.getLogger(GeminiAIService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final LeaveRequestRepository leaveRequestRepository;

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url:https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash-thinking-exp-01-21:generateContent}")
    private String apiUrl;

    @Value("${gemini.api.model:gemini-pro}")
    private String model;

    @Value("${gemini.api.safety.enabled:true}")
    private boolean safetyEnabled = true;

    public GeminiAIService(LeaveRequestRepository leaveRequestRepository, RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    private String callGeminiAPI(String prompt) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);

        String resolvedUrl = apiUrl.replace("${gemini.api.model}", model);
        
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
                throw new Exception("Error calling Gemini API: " + response.getStatusCode() + 
                    "\nResponse: " + response.getBody());
            }

            return response.getBody();
        } catch (Exception e) {
            throw new Exception("Error calling Gemini API: " + e.getMessage());
        }
    }

    public Map<String, String> processLeaveRequest(String prompt) throws Exception {
        String response = callGeminiAPI(prompt);
        
        try {
            log.debug("Raw AI response: " + response);
            
            // Try to parse the response as JSON
            Map<String, Object> rawResult = objectMapper.readValue(response, new TypeReference<Map<String, Object>>() {});
            
            // Check if the response has a candidates array
            if (rawResult.containsKey("candidates")) {
                List<Map<String, Object>> candidates = (List<Map<String, Object>>) rawResult.get("candidates");
                if (!candidates.isEmpty()) {
                    Map<String, Object> firstCandidate = candidates.get(0);
                    if (firstCandidate.containsKey("content")) {
                        Map<String, Object> content = (Map<String, Object>) firstCandidate.get("content");
                        if (content.containsKey("parts")) {
                            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
                            if (!parts.isEmpty() && parts.get(0).containsKey("text")) {
                                String jsonResponse = parts.get(0).get("text").toString().trim();
                                
                                // Remove markdown code blocks
                                jsonResponse = jsonResponse.replaceAll("```json\\s*", "")
                                                        .replaceAll("```\\s*", "")
                                                        .trim();
                                
                                // Extract the JSON string from the text response
                                int startIndex = jsonResponse.indexOf("{");
                                int endIndex = jsonResponse.lastIndexOf("}") + 1;
                                if (startIndex >= 0 && endIndex > startIndex) {
                                    jsonResponse = jsonResponse.substring(startIndex, endIndex);
                                }
                                
                                log.debug("Cleaned JSON response: " + jsonResponse);
                                
                                try {
                                    // Parse the cleaned JSON string
                                    Map<String, String> result = objectMapper.readValue(
                                        jsonResponse,
                                        new TypeReference<Map<String, String>>() {}
                                    );
                                    
                                    // Validate required fields
                                    String status = result.get("leave_status");
                                    String remarks = result.get("remarks");
                                    
                                    if (status == null || remarks == null) {
                                        throw new Exception("Missing required fields in AI response: " + jsonResponse);
                                    }
                                    
                                    // Validate and normalize status value
                                    status = status.toUpperCase();
                                    if (!status.equals("APPROVED") && !status.equals("REJECTED") && !status.equals("PENDING")) {
                                        status = "PENDING";
                                        remarks = "AI provided invalid status. Original response: " + remarks;
                                    }
                                    
                                    return Map.of(
                                        "leave_status", status,
                                        "remarks", remarks
                                    );
                                } catch (Exception e) {
                                    log.error("Error parsing JSON response: " + e.getMessage());
                                    throw e;
                                }
                            }
                        }
                    }
                }
            }
            
            // If we couldn't parse the expected structure, return a default response
            return Map.of(
                "leave_status", "PENDING",
                "remarks", "Could not process AI response structure. Will require manual review."
            );
        } catch (JsonProcessingException e) {
            // If parsing fails, try to extract status and remarks from the raw response
            String status = "PENDING";
            String remarks = "AI response could not be parsed. Raw response: " + response;
            
            // Try to extract status from the response
            if (response != null && !response.isEmpty()) {
                response = response.toLowerCase();
                if (response.contains("approved")) {
                    status = "APPROVED";
                } else if (response.contains("rejected")) {
                    status = "REJECTED";
                }
            }
            
            return Map.of(
                "leave_status", status,
                "remarks", remarks
            );
        } catch (Exception e) {
            // For other exceptions, return default values with error message
            return Map.of(
                "leave_status", "PENDING",
                "remarks", "Error processing AI response: " + e.getMessage() + ". Response: " + response
            );
        }
    }

    public Map<String, String> processLeaveRequest(LeaveRequest leaveRequest) throws Exception {
        if (leaveRequest == null || leaveRequest.getEmployee() == null) {
            throw new IllegalArgumentException("Leave request must be associated with an employee.");
        }

        Employee employee = leaveRequest.getEmployee();
        String employeeId = employee.getEmployeeId();

        // Get leave history
        List<LeaveRequest> leaveHistory = leaveRequestRepository.findByEmployee_EmployeeId(employeeId);
        int totalLeavesTaken = calculateTotalLeavesTaken(leaveHistory);
        int requestedDays = leaveRequest.getNumberOfDays();

        // Prepare prompt for Gemini
        String prompt = buildGeminiPrompt(
                employeeId,
                leaveRequest.getReason(),
                totalLeavesTaken,
                requestedDays
        );

        log.info("Processing leave request for employee {} with prompt.", employeeId);

        // Call Gemini API
        String response = callGeminiAPI(prompt);
        
        try {
            log.debug("Raw AI response: " + response);
            
            // Try to parse the response as JSON
            Map<String, Object> rawResult = objectMapper.readValue(response, new TypeReference<Map<String, Object>>() {});
            
            // Check if the response has a candidates array
            if (rawResult.containsKey("candidates")) {
                List<Map<String, Object>> candidates = (List<Map<String, Object>>) rawResult.get("candidates");
                if (!candidates.isEmpty()) {
                    Map<String, Object> firstCandidate = candidates.get(0);
                    if (firstCandidate.containsKey("content")) {
                        Map<String, Object> content = (Map<String, Object>) firstCandidate.get("content");
                        if (content.containsKey("parts")) {
                            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
                            if (!parts.isEmpty() && parts.get(0).containsKey("text")) {
                                String jsonResponse = parts.get(0).get("text").toString().trim();
                                
                                // Remove markdown code blocks
                                jsonResponse = jsonResponse.replaceAll("```json\\s*", "")
                                                        .replaceAll("```\\s*", "")
                                                        .trim();
                                
                                // Extract the JSON string from the text response
                                int startIndex = jsonResponse.indexOf("{");
                                int endIndex = jsonResponse.lastIndexOf("}") + 1;
                                if (startIndex >= 0 && endIndex > startIndex) {
                                    jsonResponse = jsonResponse.substring(startIndex, endIndex);
                                }
                                
                                log.debug("Cleaned JSON response: " + jsonResponse);
                                
                                try {
                                    // Parse the cleaned JSON string
                                    Map<String, String> result = objectMapper.readValue(
                                        jsonResponse,
                                        new TypeReference<Map<String, String>>() {}
                                    );
                                    
                                    // Validate required fields
                                    String status = result.get("leave_status");
                                    String remarks = result.get("remarks");
                                    
                                    if (status == null || remarks == null) {
                                        throw new Exception("Missing required fields in AI response: " + jsonResponse);
                                    }
                                    
                                    // Validate and normalize status value
                                    status = status.toUpperCase();
                                    if (!status.equals("APPROVED") && !status.equals("REJECTED") && !status.equals("PENDING")) {
                                        status = "PENDING";
                                        remarks = "AI provided invalid status. Original response: " + remarks;
                                    }
                                    
                                    // Update the leave request with AI status
                                    leaveRequest.setAiStatus(LeaveStatus.valueOf(status));
                                    leaveRequest.setAiRemarks(remarks);
                                    leaveRequestRepository.save(leaveRequest);
                                    
                                    return Map.of(
                                        "leave_status", status,
                                        "remarks", remarks
                                    );
                                } catch (Exception e) {
                                    log.error("Error parsing JSON response: " + e.getMessage());
                                    leaveRequest.setAiStatus(LeaveStatus.PENDING);
                                    leaveRequest.setAiRemarks("Error parsing AI response: " + e.getMessage());
                                    leaveRequestRepository.save(leaveRequest);
                                    throw e;
                                }
                            }
                        }
                    }
                }
            }
            
            // If we couldn't parse the expected structure, set default values and return
            leaveRequest.setAiStatus(LeaveStatus.PENDING);
            leaveRequest.setAiRemarks("Could not process AI response structure. Will require manual review.");
            leaveRequestRepository.save(leaveRequest);
            
            return Map.of(
                "leave_status", "PENDING",
                "remarks", "Could not process AI response structure. Will require manual review."
            );
        } catch (JsonProcessingException e) {
            // If parsing fails, try to extract status and remarks from the raw response
            String status = "PENDING";
            String remarks = "AI response could not be parsed. Raw response: " + response;
            
            // Try to extract status from the response
            if (response != null && !response.isEmpty()) {
                response = response.toLowerCase();
                if (response.contains("approved")) {
                    status = "APPROVED";
                } else if (response.contains("rejected")) {
                    status = "REJECTED";
                }
            }
            
            // Update the leave request with extracted status
            leaveRequest.setAiStatus(LeaveStatus.valueOf(status));
            leaveRequest.setAiRemarks(remarks);
            leaveRequestRepository.save(leaveRequest);
            
            return Map.of(
                "leave_status", status,
                "remarks", remarks
            );
        } catch (Exception e) {
            // For other exceptions, set default values and return
            leaveRequest.setAiStatus(LeaveStatus.PENDING);
            leaveRequest.setAiRemarks("Error processing AI response: " + e.getMessage());
            leaveRequestRepository.save(leaveRequest);
            
            return Map.of(
                "leave_status", "PENDING",
                "remarks", "Error processing AI response: " + e.getMessage() + ". Response: " + response
            );
        }
    }

    private String buildGeminiPrompt(String employeeId, String reason, int totalLeavesTaken, int requestedDays) {
        return "You are an AI model assisting in leave request decision-making for the company's HR module. " +
               "Your goal is to provide recommendations to approve, disapprove, or keep leave requests pending based on reason validity, " +
               "leave history, and company policies. All responses must be in a strictly professional tone, avoiding casual language " +
               "such as 'Thank you,' 'Please take care,' or 'get well soon.' Use formal phrasing like 'The leave request is approved,' " +
               "'The leave request is rejected,' or 'The leave request requires further review.'\n\n" +
               "Please analyze the following leave request:\n\n" +
               "Employee ID: " + employeeId + "\n" +
               "Reason: \"" + reason + "\"\n" +
               "Total Leaves Taken: " + totalLeavesTaken + " this year\n" +
               "Leave Request: " + requestedDays + " days\n\n" +
               "Return ONLY your decision in the following strict JSON format (do NOT include any other text, comments, or markdown formatting like ```json):\n" + 
               "{\n" +
               "  \"employee_id\": \"" + employeeId + "\",\n" +
               "  \"leave_status\": \"Approved/Pending/Rejected\",\n" + // Use only these exact strings
               "  \"remarks\": \"Formal justification for the decision\"\n" +
               "}\n\n" +
               "Decision Criteria:\n" +
               "1. Valid Reasons (Approval):\n" +
               "   - Medical Emergencies: Severe illness, surgery, hospitalization.\n" +
               "   - Family Functions: Marriage (self, immediate family), childbirth.\n" +
               "   - Personal Emergencies: Death in the family, sudden legal issues.\n" +
               "   - Maternity/Paternity Leave: Parental leave requests (as per policy).\n" +
               "   - Official Work Leave: Offsite training, business travel.\n" +
               "   Example remark: 'The leave request is approved due to a valid medical emergency.'\n\n" +
               "2. Vague or Invalid Reasons (Rejection):\n" +
               "   - 'Not feeling like working'\n" +
               "   - 'Just need a break'\n" +
               "   - 'Going on a trip with friends' (unless annual leave balance allows)\n" +
               "   - 'No specific reason given'\n" +
               "   - Frequent vague requests without justification.\n" +
               "   Example remark: 'The leave request is rejected due to an insufficient reason provided.'\n\n" +
               "3. Leave History Rules (Automatic Rejection):\n" +
               "   - Leave Exceeded: If total leave limit is crossed for the year (24 days).\n" +
               "   - Frequent Leave Requests: If an employee has already taken leaves multiple times in a short period.\n" +
               "   Example remark: 'The leave request is rejected as the annual leave limit of 24 days has been exceeded.'\n\n" +
               "4. Pending Criteria (Further Review):\n" +
               "   - Borderline Cases: Leave reasons that are unclear but could be valid.\n" +
               "   - Incomplete Information: If necessary details (medical proof, family function details) are missing.\n" +
               "   - Past Leave Behavior: If the employee has taken too many leaves recently but reason seems somewhat valid.\n" +
               "   Example remark: 'The leave request is pending further review due to incomplete documentation.'";
    }

    private int calculateTotalLeavesTaken(List<LeaveRequest> leaveHistory) {
        if (leaveHistory == null || leaveHistory.isEmpty()) {
            return 0;
        }
        
        int totalDays = 0;
        LocalDate now = LocalDate.now();
        int currentYear = now.getYear();

        for (LeaveRequest leave : leaveHistory) {
            // Only count approved leaves from the current year
            if (leave.getStatus() == LeaveStatus.APPROVED &&
                leave.getStartDate() != null &&
                leave.getStartDate().getYear() == currentYear) {
                totalDays += leave.getNumberOfDays();
            }
        }
        return totalDays;
    }
}