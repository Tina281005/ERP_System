package com.example.demo.controller;

import com.example.demo.service.AuthService;
import com.example.demo.service.EmployeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpSession;

import java.util.HashMap;
import java.util.Map;

@Controller
public class LoginController {

    @Autowired
    private AuthService authService;

    @Autowired
    private EmployeeService employeeService;

    @GetMapping("/login")
    public String showLoginPage() {
        return "login";
    }

    @PostMapping("/authenticate")
    @ResponseBody
    public ResponseEntity<?> authenticate(
            @RequestParam String email,
            @RequestParam String password,
            HttpSession session) {
        try {
            // First try admin/HR authentication
            String userType = authService.authenticate(email, password);
            Map<String, String> response = new HashMap<>();

            if (userType != null) {
                // Store user info in session
                session.setAttribute("userEmail", email);
                session.setAttribute("userType", userType);
                
                response.put("status", "success");
                response.put("userType", userType);
                
                // Set the correct redirect paths based on user type
                if (userType.equals("ADMIN")) {
                    response.put("redirect", "/admin-dashboard");
                } else if (userType.equals("HR")) {
                    response.put("redirect", "/hr-dashboard");
                } else {
                    response.put("redirect", "/emp-portal/dashboard");
                }
                
                return ResponseEntity.ok(response);
            }

            // If admin/HR authentication fails, try employee authentication
            try {
                employeeService.authenticateEmployee(email, password);
                session.setAttribute("userEmail", email);
                session.setAttribute("userType", "EMPLOYEE");
                
                response.put("status", "success");
                response.put("userType", "EMPLOYEE");
                response.put("redirect", "/emp-portal/dashboard");
                
                return ResponseEntity.ok(response);
            } catch (Exception e) {
                // Employee authentication failed
                response.put("status", "error");
                response.put("message", "Invalid credentials");
                return ResponseEntity.badRequest().body(response);
            }
        } catch (Exception e) {
            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", "An error occurred during authentication");
            return ResponseEntity.badRequest().body(response);
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }
} 