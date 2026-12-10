package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.model.LeaveRequest;
import com.example.demo.model.Payroll;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.LeaveRequestService;
import com.example.demo.service.PayrollService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/emp-portal")
public class EmpPortalController {
    
    @Autowired
    private EmployeeService employeeService;
    
    @Autowired
    private LeaveRequestService leaveRequestService;
    
    @Autowired
    private PayrollService payrollService;

    @GetMapping("/dashboard")
    public String showDashboard(HttpSession session, Model model) {
        // Check if user is logged in and is an employee
        String userType = (String) session.getAttribute("userType");
        String userEmail = (String) session.getAttribute("userEmail");
        
        if (userType == null || !userType.equals("EMPLOYEE")) {
            return "redirect:/login";
        }
        
        // Get employee details
        Employee employee = employeeService.findByEmail(userEmail);
        if (employee != null) {
            String employeeId = employee.getEmployeeId();
            session.setAttribute("employeeId", employeeId);
            model.addAttribute("employee", employee);
            model.addAttribute("leaveBalance", leaveRequestService.getLeaveBalance(employeeId));
            model.addAttribute("pendingLeaves", leaveRequestService.getPendingLeaveCount(employeeId));
            model.addAttribute("recentLeaves", leaveRequestService.getRecentLeaveRequests(employeeId));
            model.addAttribute("recentPayrolls", payrollService.getRecentPayrolls(employeeId));
        }
        
        return "emp-portal/dashboard";
    }

    @GetMapping("/leave")
    public String showLeave(HttpSession session, Model model) {
        // Check if user is logged in and is an employee
        String userType = (String) session.getAttribute("userType");
        String employeeId = (String) session.getAttribute("employeeId");
        
        if (userType == null || !userType.equals("EMPLOYEE") || employeeId == null) {
            return "redirect:/login";
        }
        
        // Get employee details
        Employee employee = employeeService.getEmployeeByEmployeeId(employeeId).orElse(null);
        if (employee != null) {
            model.addAttribute("employee", employee);
            model.addAttribute("leaveBalance", leaveRequestService.getLeaveBalance(employeeId));
            model.addAttribute("pendingLeaves", leaveRequestService.getPendingLeaveCount(employeeId));
            model.addAttribute("approvedLeaves", leaveRequestService.getApprovedLeaveCount(employeeId));
            model.addAttribute("rejectedLeaves", leaveRequestService.getRejectedLeaveCount(employeeId));
            model.addAttribute("leaveRequests", leaveRequestService.getRecentLeaveRequests(employeeId));
        }
        
        return "emp-portal/leave";
    }

    @PostMapping("/leave/apply")
    public ResponseEntity<?> applyLeave(@RequestBody LeaveRequest leaveRequest, HttpSession session) {
        String employeeId = (String) session.getAttribute("employeeId");
        if (employeeId == null) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", "Not authenticated"
            ));
        }

        try {
            Employee employee = employeeService.getEmployeeByEmployeeId(employeeId)
                    .orElseThrow(() -> new RuntimeException("Employee not found"));
            leaveRequest.setEmployee(employee);
            
            // Validate leave request dates
            if (leaveRequest.getStartDate() == null || leaveRequest.getEndDate() == null) {
                throw new RuntimeException("Start date and end date are required");
            }
            
            if (leaveRequest.getStartDate().isBefore(LocalDate.now())) {
                throw new RuntimeException("Start date cannot be in the past");
            }
            
            if (leaveRequest.getEndDate().isBefore(leaveRequest.getStartDate())) {
                throw new RuntimeException("End date cannot be before start date");
            }
            
            // Validate leave type
            if (leaveRequest.getLeaveType() == null || leaveRequest.getLeaveType().isEmpty()) {
                throw new RuntimeException("Leave type is required");
            }
            
            // Validate reason
            if (leaveRequest.getReason() == null || leaveRequest.getReason().trim().isEmpty()) {
                throw new RuntimeException("Reason is required");
            }
            
            LeaveRequest savedRequest = leaveRequestService.submitLeaveRequest(leaveRequest);
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Leave request submitted successfully",
                "data", savedRequest
            ));
        } catch (Exception e) {
            System.err.println("Error submitting leave request: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @DeleteMapping("/leave/{id}")
    public ResponseEntity<?> deleteLeaveRequest(@PathVariable Long id, HttpSession session) {
        String employeeId = (String) session.getAttribute("employeeId");
        if (employeeId == null) {
            return ResponseEntity.badRequest().body("Not authenticated");
        }

        try {
            LeaveRequest leaveRequest = leaveRequestService.getLeaveRequestById(id);
            if (leaveRequest == null || !leaveRequest.getEmployee().getEmployeeId().equals(employeeId)) {
                return ResponseEntity.notFound().build();
            }

            leaveRequestService.deleteLeaveRequest(id);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/payroll")
    public String showPayroll(HttpSession session, Model model) {
        // Check if user is logged in and is an employee
        String userType = (String) session.getAttribute("userType");
        String employeeId = (String) session.getAttribute("employeeId");
        
        if (userType == null || !userType.equals("EMPLOYEE") || employeeId == null) {
            return "redirect:/login";
        }
        
        // Get employee details
        Employee employee = employeeService.getEmployeeByEmployeeId(employeeId).orElse(null);
        if (employee != null) {
            double totalEarnings = payrollService.getTotalEarnings(employeeId);
            double totalDeductions = payrollService.getTotalDeductions(employeeId);

            model.addAttribute("employee", employee);
            model.addAttribute("totalEarnings", totalEarnings);
            model.addAttribute("totalDeductions", totalDeductions);
            // Values used by the payroll page summary cards
            model.addAttribute("grossSalary", totalEarnings);
            model.addAttribute("netSalary", Math.max(totalEarnings - totalDeductions, 0.0));
            model.addAttribute("months", payrollService.getAvailableMonths(employeeId));
            model.addAttribute("payrolls", payrollService.getRecentPayrolls(employeeId));
        }
        
        return "emp-portal/payroll";
    }

    @GetMapping("/payroll/download/{id}")
    public ResponseEntity<byte[]> downloadPayrollSlip(@PathVariable Long id, HttpSession session) {
        String employeeId = (String) session.getAttribute("employeeId");
        if (employeeId == null) {
            return ResponseEntity.badRequest().build();
        }

        try {
            byte[] pdfContent = payrollService.generatePayrollPdf(employeeId);
            return ResponseEntity.ok()
                    .header("Content-Type", "application/pdf")
                    .header("Content-Disposition", "attachment; filename=payroll-slip.pdf")
                    .body(pdfContent);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/profile")
    public String showProfile(HttpSession session, Model model) {
        // Check if user is logged in and is an employee
        String userType = (String) session.getAttribute("userType");
        String employeeId = (String) session.getAttribute("employeeId");
        
        if (userType == null || !userType.equals("EMPLOYEE") || employeeId == null) {
            return "redirect:/login";
        }
        
        // Get employee details
        Employee employee = employeeService.getEmployeeByEmployeeId(employeeId).orElse(null);
        if (employee != null) {
            model.addAttribute("employee", employee);
        }
        
        return "emp-portal/profile";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> request, HttpSession session) {
        String employeeId = (String) session.getAttribute("employeeId");
        if (employeeId == null) {
            return ResponseEntity.badRequest().body("Not authenticated");
        }

        try {
            String currentPassword = request.get("currentPassword");
            String newPassword = request.get("newPassword");
            
            if (currentPassword == null || newPassword == null) {
                return ResponseEntity.badRequest().body("Missing required fields");
            }
            
            employeeService.changePassword(employeeId, currentPassword, newPassword);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}