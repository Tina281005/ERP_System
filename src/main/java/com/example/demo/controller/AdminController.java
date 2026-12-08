package com.example.demo.controller;

//Handles login requests and redirects

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.example.demo.service.AdminService;
import com.example.demo.model.Payroll;
import com.example.demo.model.LeaveStatus;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.LeaveRequestService;
import com.example.demo.service.PayrollService;
import org.springframework.web.bind.annotation.ResponseBody;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.example.demo.model.LeaveRequest;

@Controller
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private LeaveRequestService leaveRequestService;

    @Autowired
    private PayrollService payrollService;


    @GetMapping("/admin-dashboard")
    public String showAdminDashboard(HttpSession session, Model model) {
        // Check if user is logged in and is an admin
        String userType = (String) session.getAttribute("userType");
        String userEmail = (String) session.getAttribute("userEmail");
        
        if (userType == null || !userType.equals("ADMIN")) {
            return "redirect:/login";
        }
        
        // Add dashboard data to model
        model.addAttribute("totalEmployees", employeeService.getAllEmployees().size());
        model.addAttribute("adminEmail", userEmail);
        
        return "admin-dashboard";
    }

    @GetMapping("/api/dashboard/summary")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getDashboardSummary() {
        Map<String, Object> summary = new HashMap<>();
        
        // Get total employees count
        long totalEmployees = employeeService.getAllEmployees().size();
        
        // Get pending payroll count
        List<Payroll> pendingPayrolls = payrollService.getPendingPayrolls();
        
        // Get pending leave requests count
        long pendingLeaveRequests = leaveRequestService.getPendingLeaveRequests().size();
        
        // Get payroll summary for current month
        Map<String, Object> payrollSummary = payrollService.getPayrollSummary(LocalDate.now());
        
        summary.put("totalEmployees", totalEmployees);
        summary.put("pendingPayroll", pendingPayrolls.size());
        summary.put("pendingLeaveRequests", pendingLeaveRequests);
        summary.put("payrollSummary", payrollSummary);
        
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/employee-dashboard")
    public String showEmployees(HttpSession session, Model model) {
        // Check if user is logged in and is an admin
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("ADMIN")) {
            return "redirect:/login";
        }
        
        model.addAttribute("employees", employeeService.getAllEmployees());
        return "employee-dashboard";
    }
    
    @GetMapping("/payroll-dashboard")
    public String showPayroll(HttpSession session, Model model) {
        // Check if user is logged in and is an admin
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("ADMIN")) {
            return "redirect:/login";
        }
        
        return "payroll-dashboard";
    }
    
    @GetMapping("/reports")
    public String showReports(HttpSession session, Model model) {
        // Check if user is logged in and is an admin
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("ADMIN")) {
            return "redirect:/login";
        }
        
        return "reports";
    }
    
    @GetMapping("/settings")
    public String showSettings(HttpSession session, Model model) {
        // Check if user is logged in and is an admin
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("ADMIN")) {
            return "redirect:/login";
        }
        
        return "settings";
    }
    
    @GetMapping("/admin-leave-requests")
    public String redirectToLeaveRequests(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") java.time.YearMonth month) {
        
        String redirectUrl = "/leave-requests";
        
        if (status != null && month != null) {
            redirectUrl += "?status=" + status + "&month=" + month;
        } else if (status != null) {
            redirectUrl += "?status=" + status;
        } else if (month != null) {
            redirectUrl += "?month=" + month;
        }
        
        return "redirect:" + redirectUrl;
    }

    @GetMapping("/leave-requests")
    public String showLeaveRequests(
            HttpSession session,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") java.time.YearMonth month,
            Model model) {
        // Check if user is logged in and is an admin
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("ADMIN")) {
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
            
            return "leave-requests";
        } catch (Exception e) {
            model.addAttribute("error", "Error loading leave requests: " + e.getMessage());
            model.addAttribute("leaveRequests", List.of());
            model.addAttribute("leaveStatuses", LeaveStatus.values());
            return "leave-requests";
        }
    }

    @GetMapping("/add-employee")
    public String showAddEmployeePage() {
        return "add-employee";
    }

    @GetMapping("/edit-employee")
    public String showEditEmployeePage(@RequestParam("id") Long id, Model model) {
        model.addAttribute("employeeId", id);
        return "edit-employee";
    }

    @GetMapping("/employee/{id}")
    public String showEmployeeDetails(@PathVariable Long id, Model model) {
        model.addAttribute("employeeId", id);
        return "employee-details";
    }
    
    @GetMapping("/process-payroll")
    public String showProcessPayrollPage(@RequestParam("employeeId") Long employeeId, Model model) {
        model.addAttribute("employeeId", employeeId);
        return "process-payroll"; // Ensure process-payroll.html is in templates
    }
    
    @GetMapping("/payroll-slip")
    public String showPayrollSlipPage() {
        return "payroll-slip"; // This should match the filename: payroll-slip.html in templates
    }

    @GetMapping("/view-employee")
    public String showViewEmployeePage(@RequestParam("id") String id, Model model) {
        model.addAttribute("employeeId", id);
        return "view-employee";
    }
}
