package com.example.demo.service;

import com.example.demo.model.LeaveRequest;
import com.example.demo.model.LeaveStatus;
import com.example.demo.repository.LeaveRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;

@Service
public class LeaveRequestService {
    
    @Autowired
    private LeaveRequestRepository leaveRequestRepository;
    
    @Autowired
    private GeminiAIService geminiAIService;

    private static final int TOTAL_LEAVE_DAYS = 24; // 2 days per month

    private static final Logger logger = Logger.getLogger(LeaveRequestService.class.getName());

    public List<LeaveRequest> getLeaveRequests(String employeeId) {
        List<LeaveRequest> requests = leaveRequestRepository.findByEmployee_EmployeeId(employeeId);
        processPendingRequests(requests);
        return requests;
    }

    public List<LeaveRequest> getRecentLeaveRequests(String employeeId) {
        List<LeaveRequest> requests = leaveRequestRepository.findByEmployee_EmployeeIdOrderByStartDateDesc(employeeId);
        processPendingRequests(requests);
        return requests;
    }

    /**
     * Processes pending leave requests using Gemini AI
     * @param requests List of leave requests to process
     */
    public void processPendingRequests(List<LeaveRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return;
        }

        for (LeaveRequest request : requests) {
            if (request.getStatus().equals(LeaveStatus.PENDING)) {
                try {
                    Map<String, String> aiDecision = geminiAIService.processLeaveRequest(request);
                    
                    if (aiDecision != null) {
                        String status = aiDecision.get("leave_status");
                        String remarks = aiDecision.get("remarks");
                        
                        if (status != null && remarks != null) {
                            try {
                                LeaveStatus aiStatus = LeaveStatus.valueOf(status.toUpperCase());
                                request.setAiStatus(aiStatus);
                                request.setStatus(LeaveStatus.PENDING);
                                request.setAiRemarks(remarks);
                                leaveRequestRepository.save(request);
                            } catch (Exception e) {
                                request.setAiStatus(LeaveStatus.PENDING);
                                request.setStatus(LeaveStatus.PENDING);
                                request.setAiRemarks("Invalid AI decision format: " + e.getMessage());
                                leaveRequestRepository.save(request);
                            }
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Error processing leave request with AI: " + e.getMessage());
                    request.setAiStatus(LeaveStatus.PENDING);
                    request.setStatus(LeaveStatus.PENDING);
                    request.setAiRemarks("Error processing with AI: " + e.getMessage());
                    leaveRequestRepository.save(request);
                }
            }
        }
    }

    /**
     * Processes a single leave request using Gemini AI
     * @param request The leave request to process
     * @return The processed leave request
     */
    public LeaveRequest processLeaveRequest(LeaveRequest request) {
        if (request.getStatus().equals(LeaveStatus.PENDING)) {
            try {
                Map<String, String> aiDecision = geminiAIService.processLeaveRequest(request);
                
                if (aiDecision != null) {
                    String status = aiDecision.get("leave_status");
                    String remarks = aiDecision.get("remarks");
                    
                    if (status != null && remarks != null) {
                        try {
                            LeaveStatus aiStatus = LeaveStatus.valueOf(status.toUpperCase());
                            request.setAiStatus(aiStatus);
                            request.setStatus(LeaveStatus.PENDING);
                            request.setAiRemarks(remarks);
                            return leaveRequestRepository.save(request);
                        } catch (Exception e) {
                            request.setAiStatus(LeaveStatus.PENDING);
                            request.setStatus(LeaveStatus.PENDING);
                            request.setAiRemarks("Invalid AI decision format: " + e.getMessage());
                            return leaveRequestRepository.save(request);
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("Error processing leave request with AI: " + e.getMessage());
                request.setAiStatus(LeaveStatus.PENDING);
                request.setStatus(LeaveStatus.PENDING);
                request.setAiRemarks("Error processing with AI: " + e.getMessage());
                return leaveRequestRepository.save(request);
            }
        }
        return request;
    }

    public LeaveRequest submitLeaveRequest(LeaveRequest leaveRequest) {
        try {
            // Validate leave dates
            LocalDate today = LocalDate.now();
            if (leaveRequest.getStartDate().isBefore(today)) {
                throw new RuntimeException("Leave start date cannot be in the past");
            }
            
            if (leaveRequest.getEndDate().isBefore(leaveRequest.getStartDate())) {
                throw new RuntimeException("End date cannot be before start date");
            }

            // Check if employee exists and set the relationship
            if (leaveRequest.getEmployee() == null || leaveRequest.getEmployee().getEmployeeId() == null) {
                throw new RuntimeException("Employee information is missing");
            }

            // Calculate number of days excluding weekends
            long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(leaveRequest.getStartDate(), leaveRequest.getEndDate()) + 1;
            int numberOfDays = 0;
            for (int i = 0; i < daysBetween; i++) {
                LocalDate currentDate = leaveRequest.getStartDate().plusDays(i);
                // Count only weekdays (Monday to Friday)
                if (currentDate.getDayOfWeek().getValue() >= 1 && currentDate.getDayOfWeek().getValue() <= 5) {
                    numberOfDays++;
                }
            }
            
            leaveRequest.setNumberOfDays(numberOfDays);

            // Check leave balance
            int leaveBalance = getLeaveBalance(leaveRequest.getEmployee().getEmployeeId());
            if (numberOfDays > leaveBalance) {
                throw new RuntimeException("Insufficient leave balance. Available: " + leaveBalance + " days");
            }

            // Set initial status
            leaveRequest.setStatus(LeaveStatus.PENDING);
            leaveRequest.setAiStatus(LeaveStatus.PENDING); // Set initial AI status
            
            // Set request date
            leaveRequest.setRequestDate(today);
            
            // Save the leave request first to get an ID
            LeaveRequest savedRequest = leaveRequestRepository.save(leaveRequest);
            
            try {
                // Process with Gemini AI
                String prompt = String.format(
                    "Please analyze this leave request:\n" +
                    "Employee ID: %s\n" +
                    "Leave Type: %s\n" +
                    "Start Date: %s\n" +
                    "End Date: %s\n" +
                    "Reason: %s\n" +
                    "Number of Days: %d\n" +
                    "\n" +
                    "Please provide your decision in JSON format:\n" +
                    "{\n" +
                    "  \"leave_status\": \"APPROVED\" or \"REJECTED\",\n" +
                    "  \"remarks\": \"Your detailed reasoning\"\n" +
                    "}",
                    savedRequest.getEmployee().getEmployeeId(),
                    savedRequest.getLeaveType(),
                    savedRequest.getStartDate().toString(),
                    savedRequest.getEndDate().toString(),
                    savedRequest.getReason(),
                    savedRequest.getNumberOfDays()
                );

                // Process the prompt with Gemini AI
                Map<String, String> aiDecision = geminiAIService.processLeaveRequest(prompt);
                
                if (aiDecision != null) {
                    String status = aiDecision.get("leave_status");
                    String remarks = aiDecision.get("remarks");
                    
                    if (status != null && remarks != null) {
                        try {
                            LeaveStatus aiStatus = LeaveStatus.valueOf(status.toUpperCase());
                            savedRequest.setAiStatus(aiStatus);
                            savedRequest.setStatus(LeaveStatus.PENDING); // Keep main status as PENDING
                            savedRequest.setAiRemarks(remarks);
                        } catch (Exception e) {
                            savedRequest.setAiStatus(LeaveStatus.PENDING);
                            savedRequest.setStatus(LeaveStatus.PENDING);
                            savedRequest.setAiRemarks("Invalid AI decision format: " + e.getMessage());
                        }
                    } else {
                        savedRequest.setAiStatus(LeaveStatus.PENDING);
                        savedRequest.setStatus(LeaveStatus.PENDING);
                        savedRequest.setAiRemarks("AI response missing required fields");
                    }
                }
                
                // Save the updated request
                return leaveRequestRepository.save(savedRequest);
                
            } catch (Exception e) {
                System.err.println("Error processing AI decision for request ID: " + savedRequest.getId());
                e.printStackTrace();
                
                // Set default values if AI processing fails
                savedRequest.setAiStatus(LeaveStatus.PENDING);
                savedRequest.setStatus(LeaveStatus.PENDING);
                savedRequest.setAiRemarks("AI processing failed: " + e.getMessage());
                return leaveRequestRepository.save(savedRequest);
            }
            
        } catch (Exception e) {
            throw new RuntimeException("Failed to submit leave request: " + e.getMessage());
        }
    }

    public int getLeaveBalance(String employeeId) {
        List<LeaveRequest> approvedLeaves = leaveRequestRepository.findByEmployee_EmployeeIdAndStatus(employeeId, LeaveStatus.APPROVED);
        
        // Calculate used leave days
        int usedDays = approvedLeaves.stream()
                .mapToInt(leave -> {
                    long days = leave.getStartDate().until(leave.getEndDate()).getDays() + 1;
                    return (int) days;
                })
                .sum();

        // Calculate pro-rated leave balance based on current month
        int monthsPassed = LocalDate.now().getMonthValue();
        int proRatedLeaves = (TOTAL_LEAVE_DAYS * monthsPassed) / 12;

        return Math.max(0, proRatedLeaves - usedDays);
    }

    public List<LeaveRequest> getPendingLeaveRequests() {
        return leaveRequestRepository.findByStatus(LeaveStatus.PENDING);
    }

    public LeaveRequest updateLeaveStatus(Long leaveId, LeaveStatus status, String remarks) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() -> new RuntimeException("Leave request not found"));
        
        leaveRequest.setStatus(status);
        leaveRequest.setAdminRemarks(remarks);
        
        return leaveRequestRepository.save(leaveRequest);
    }
    
    /**
     * Updates leave status with override option for admin
     */
    public LeaveRequest updateLeaveStatusWithOverride(Long leaveId, LeaveStatus status, String remarks, boolean isOverride) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() -> new RuntimeException("Leave request not found"));
        
        leaveRequest.setStatus(status);
        
        if (isOverride) {
            // Mark that admin overrode the AI decision
            leaveRequest.setAdminRemarks("OVERRIDE: " + remarks);
        } else {
            leaveRequest.setAdminRemarks(remarks);
        }
        
        return leaveRequestRepository.save(leaveRequest);
    }

    public List<LeaveRequest> getAllLeaveRequests() {
        return leaveRequestRepository.findAll();
    }

    public List<LeaveRequest> getLeaveRequestsByStatus(LeaveStatus status) {
        return leaveRequestRepository.findByStatus(status);
    }

    public List<LeaveRequest> getLeaveRequestsByMonth(LocalDate date) {
        LocalDate startOfMonth = date.withDayOfMonth(1);
        LocalDate endOfMonth = date.withDayOfMonth(date.lengthOfMonth());
        return leaveRequestRepository.findByStartDateBetweenOrEndDateBetween(
            startOfMonth, endOfMonth, startOfMonth, endOfMonth);
    }

    public List<LeaveRequest> getLeaveRequestsByStatusAndMonth(LeaveStatus status, LocalDate date) {
        LocalDate startOfMonth = date.withDayOfMonth(1);
        LocalDate endOfMonth = date.withDayOfMonth(date.lengthOfMonth());
        return leaveRequestRepository.findByStatusAndStartDateBetweenOrStatusAndEndDateBetween(
            status, startOfMonth, endOfMonth, status, startOfMonth, endOfMonth);
    }
    
    public LeaveRequest getLeaveRequestById(Long id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Leave request not found with id: " + id));
    }

    public void deleteLeaveRequest(Long id) {
        leaveRequestRepository.deleteById(id);
    }

    public int getPendingLeaveCount(String employeeId) {
        return leaveRequestRepository.countByEmployee_EmployeeIdAndStatus(employeeId, LeaveStatus.PENDING);
    }

    public int getApprovedLeaveCount(String employeeId) {
        return leaveRequestRepository.countByEmployee_EmployeeIdAndStatus(employeeId, LeaveStatus.APPROVED);
    }

    public int getRejectedLeaveCount(String employeeId) {
        return leaveRequestRepository.countByEmployee_EmployeeIdAndStatus(employeeId, LeaveStatus.REJECTED);
    }

    public List<LeaveRequest> getLeaveRequestsByEmployeeId(String employeeId) {
        return leaveRequestRepository.findByEmployee_EmployeeIdOrderByStartDateDesc(employeeId);
    }
}