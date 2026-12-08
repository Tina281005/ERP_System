package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.service.EmployeeService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class EmployeeAuthController {

    @Autowired
    private EmployeeService employeeService;

    @PostMapping("/employee/login")
    public ResponseEntity<?> login(@RequestParam String username, 
                                 @RequestParam String password,
                                 HttpSession session) {
        try {
            System.out.println("Received login request for username: " + username);
            Employee employee = employeeService.authenticateEmployee(username, password);
            
            // Store employee details in session
            session.setAttribute("employeeId", employee.getEmployeeId());
            session.setAttribute("employeeName", employee.getName());
            session.setAttribute("employeeRole", "EMPLOYEE");
            
            System.out.println("Login successful for employee: " + employee.getName());
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            System.out.println("Login failed: " + e.getMessage());
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/employee/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}
