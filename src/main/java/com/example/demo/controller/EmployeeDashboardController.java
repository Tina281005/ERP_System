package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.service.EmployeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/employee")
public class EmployeeDashboardController {

    @Autowired
    private EmployeeService employeeService;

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
            model.addAttribute("employee", employee);
        }
        
        return "employee-dashboard";
    }
    
    @GetMapping("/payroll-dashboard")
    public String showPayrollDashboard(HttpSession session) {
        // Check if user is logged in and is an employee
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null || !userType.equals("EMPLOYEE")) {
            return "redirect:/login";
        }
        
        return "payroll-dashboard";
    }
} 