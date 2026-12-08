package com.example.demo.controller;

import com.example.demo.model.LeaveRequest;
import com.example.demo.model.LeaveStatus;
import com.example.demo.model.TaskQuery;
import com.example.demo.repository.TaskQueryRepository;
import com.example.demo.service.LeaveRequestService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@Controller
public class HRController {

    @Autowired
    private LeaveRequestService leaveRequestService;

    @Autowired
    private TaskQueryRepository taskQueryRepository;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @GetMapping("/hr-dashboard")
    public String showHRDashboard(HttpSession session, Model model) {
        // Check if user is logged in and is HR
        String userType = (String) session.getAttribute("userType");
        String userEmail = (String) session.getAttribute("userEmail");
        
        if (userType == null || !userType.equals("HR")) {
            return "redirect:/login";
        }
        
        // Add dashboard data to model
        long pendingLeaveRequests = leaveRequestService.getPendingLeaveRequests().size();
        model.addAttribute("pendingLeaveRequests", pendingLeaveRequests);
        model.addAttribute("hrEmail", userEmail);
        
        return "hr-dashboard";
    }

    @GetMapping("/hr-leave-requests")
    public String showLeaveRequests(
            HttpSession session,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            Model model) {
        
        // Check if user is logged in and is HR
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("HR")) {
            return "redirect:/login";
        }
        
        List<LeaveRequest> leaveRequests;
        
        try {
            if (status != null && month != null) {
                // Filter by both status and month
                leaveRequests = leaveRequestService.getLeaveRequestsByStatusAndMonth(
                    LeaveStatus.valueOf(status), 
                    month.atDay(1)
                );
            } else if (status != null) {
                // Filter by status only
                leaveRequests = leaveRequestService.getLeaveRequestsByStatus(LeaveStatus.valueOf(status));
            } else if (month != null) {
                // Filter by month only
                leaveRequests = leaveRequestService.getLeaveRequestsByMonth(month.atDay(1));
            } else {
                // No filters, get all
                leaveRequests = leaveRequestService.getAllLeaveRequests();
            }

            long pendingCount = leaveRequestService.getPendingLeaveRequests().size();
            
            model.addAttribute("leaveRequests", leaveRequests);
            model.addAttribute("pendingLeaveRequests", pendingCount);
            model.addAttribute("leaveStatuses", LeaveStatus.values());
            model.addAttribute("selectedStatus", status);
            model.addAttribute("selectedMonth", month != null ? month.atDay(1) : null);
            
            return "hr-leave-requests";
        } catch (Exception e) {
            model.addAttribute("error", "Error loading leave requests: " + e.getMessage());
            return "hr-dashboard";
        }
    }
    
    @PostMapping("/api/hr/leave-requests/{id}/status")
    @ResponseBody
    public ResponseEntity<?> updateLeaveStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            HttpSession session) {
        
        // Check if user is logged in and is HR
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("HR")) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Unauthorized access"
            ));
        }
        
        String status = request.get("status");
        String remarks = request.get("remarks");
        
        // Validate input
        if (status == null || status.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Status is required"
            ));
        }
        
        if (remarks == null || remarks.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Remarks are required"
            ));
        }
        
        try {
            // Validate status enum
            LeaveStatus leaveStatus = LeaveStatus.valueOf(status.toUpperCase());
            
            // Get existing leave request to check current status
            LeaveRequest existingRequest = leaveRequestService.getLeaveRequestById(id);
            if (existingRequest == null) {
                return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Leave request not found"
                ));
            }
            
            // Update the leave request
            LeaveRequest updatedRequest = leaveRequestService.updateLeaveStatus(id, leaveStatus, remarks);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Leave request status updated successfully",
                "leaveRequest", updatedRequest
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Invalid status value: " + status
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Failed to update leave request status: " + e.getMessage()
            ));
        }
    }

    @GetMapping("/api/hr/leave-requests/filter")
    @ResponseBody
    public ResponseEntity<?> filterLeaveRequests(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            HttpSession session) {
        
        // Check if user is logged in and is HR
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("HR")) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Unauthorized access"
            ));
        }
        
        try {
            List<LeaveRequest> leaveRequests;
            
            if (status != null && month != null) {
                // Filter by both status and month
                leaveRequests = leaveRequestService.getLeaveRequestsByStatusAndMonth(
                    LeaveStatus.valueOf(status), 
                    month.atDay(1)
                );
            } else if (status != null) {
                // Filter by status only
                leaveRequests = leaveRequestService.getLeaveRequestsByStatus(LeaveStatus.valueOf(status));
            } else if (month != null) {
                // Filter by month only
                leaveRequests = leaveRequestService.getLeaveRequestsByMonth(month.atDay(1));
            } else {
                // No filters, get all
                leaveRequests = leaveRequestService.getAllLeaveRequests();
            }
            
            return ResponseEntity.ok(leaveRequests);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Invalid status value: " + status
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Failed to fetch leave requests: " + e.getMessage()
            ));
        }
    }

    @GetMapping("/hr-task-queries")
    public String showTaskQueries(HttpSession session, Model model) {
        // Check if user is logged in and is HR
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("HR")) {
            return "redirect:/login";
        }
        
        // Get all unresolved queries
        List<TaskQuery> unresolvedQueries = taskQueryRepository.findByResolvedFalse();
        model.addAttribute("queries", unresolvedQueries);
        
        return "hr-task-queries";
    }

    @PostMapping("/hr-task-queries/{queryId}/resolve")
    public ResponseEntity<?> resolveQuery(
            @PathVariable Long queryId,
            @RequestBody Map<String, String> request) {
        try {
            TaskQuery query = taskQueryRepository.findById(queryId)
                    .orElseThrow(() -> new RuntimeException("Query not found"));
            
            query.setResolved(true);
            query.setResponse(request.get("response"));
            taskQueryRepository.save(query);
            
            // Send WebSocket message for query resolution
            messagingTemplate.convertAndSend("/topic/task-queries", Map.of(
                "action", "resolve",
                "queryId", queryId
            ));
            
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Query resolved successfully"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @DeleteMapping("/hr-task-queries/{queryId}/delete")
    public ResponseEntity<?> deleteQuery(@PathVariable Long queryId) {
        try {
            TaskQuery query = taskQueryRepository.findById(queryId)
                    .orElseThrow(() -> new RuntimeException("Query not found"));
            
            taskQueryRepository.delete(query);
            
            // Send WebSocket message for query deletion
            messagingTemplate.convertAndSend("/topic/task-queries", Map.of(
                "action", "delete",
                "queryId", queryId
            ));
            
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Query deleted successfully"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }
}
