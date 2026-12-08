package com.example.demo.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import jakarta.servlet.http.HttpSession;

@Controller
public class GlobalRedirectController {

    @GetMapping("/dashboard")
    public String redirectEmployeeDashboard() {
        return "redirect:/emp-portal/dashboard";
    }

    @GetMapping("/employees")
    public String redirectToEmployeeDashboard() {
        return "redirect:/employee-dashboard";
    }

    @GetMapping("/payroll")
    public String redirectToPayroll(HttpSession session) {
        String userType = (String) session.getAttribute("userType");
        
        if (userType == null) {
            return "redirect:/login";
        }
        
        if (userType.equals("EMPLOYEE")) {
            return "redirect:/emp-portal/payroll";
        } else if (userType.equals("ADMIN")) {
            return "redirect:/payroll-dashboard";
        }
        
        return "redirect:/login";
    }
} 