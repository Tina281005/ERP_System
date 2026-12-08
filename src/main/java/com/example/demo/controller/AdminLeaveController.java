package com.example.demo.controller;

import com.example.demo.model.LeaveRequest;
import com.example.demo.model.LeaveStatus;
import com.example.demo.service.LeaveRequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Controller
@RequestMapping("/api/leave-requests")
public class AdminLeaveController {

    @Autowired
    private LeaveRequestService leaveRequestService;

    @PostMapping("/{id}/status")
    @ResponseBody
    public ResponseEntity<?> updateLeaveStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> request) {
        
        String status = request.get("status");
        String remarks = request.get("remarks");
        boolean isOverride = Boolean.parseBoolean(request.getOrDefault("override", "false"));
        
        try {
            LeaveStatus leaveStatus = LeaveStatus.valueOf(status);
            LeaveRequest updatedRequest;
            
            if (isOverride) {
                updatedRequest = leaveRequestService.updateLeaveStatusWithOverride(id, leaveStatus, remarks, true);
            } else {
                updatedRequest = leaveRequestService.updateLeaveStatus(id, leaveStatus, remarks);
            }
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Leave request status updated successfully",
                "leaveRequest", updatedRequest
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Failed to update leave request status: " + e.getMessage()
            ));
        }
    }
    
    @GetMapping("/{id}")
    @ResponseBody
    public ResponseEntity<?> getLeaveRequestDetails(@PathVariable Long id) {
        try {
            LeaveRequest leaveRequest = leaveRequestService.getLeaveRequestById(id);
            return ResponseEntity.ok(leaveRequest);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Failed to retrieve leave request: " + e.getMessage()
            ));
        }
    }
} 