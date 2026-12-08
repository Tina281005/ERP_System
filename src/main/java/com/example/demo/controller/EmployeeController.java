package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.service.EmployeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.ui.Model;
import jakarta.servlet.http.HttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/employees")
@CrossOrigin(origins = "*")
public class EmployeeController {
    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private ObjectMapper objectMapper;

    @PostMapping
    public ResponseEntity<?> addEmployee(
            @RequestPart("employee") String employeeJson,
            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        try {
            // Convert JSON string to Employee object
            Employee employee = objectMapper.readValue(employeeJson, Employee.class);
            
            // Log the received data
            System.out.println("Received employee data: " + employeeJson);
            
            Employee savedEmployee = employeeService.addEmployee(employee, photo);
            
            Map<String, Object> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Employee added successfully");
            response.put("data", savedEmployee);
            
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            System.err.println("Validation error: " + e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        } catch (IOException e) {
            System.err.println("IO error: " + e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", "Error processing request: " + e.getMessage()
            ));
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", "Error adding employee: " + e.getMessage()
            ));
        }
    }

    @PutMapping("/{employeeId}")
    public ResponseEntity<?> updateEmployee(
            @PathVariable String employeeId,
            @RequestPart("employee") String employeeJson,
            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        try {
            Employee updatedEmployee = employeeService.updateEmployee(employeeId, employeeJson, photo);
            return ResponseEntity.ok(updatedEmployee);
        } catch (IOException e) {
            return ResponseEntity.badRequest().body("Error updating employee: " + e.getMessage());
        }
    }

    @DeleteMapping("/{employeeId}")
    public ResponseEntity<?> deleteEmployee(@PathVariable String employeeId) {
        try {
            employeeService.deleteEmployee(employeeId);
            return ResponseEntity.ok().body(Map.of(
                "status", "success",
                "message", "Employee deleted successfully"
            ));
        } catch (Exception e) {
            String errorMessage = e.getMessage();
            System.err.println("Error in deleteEmployee endpoint: " + errorMessage);
            e.printStackTrace();
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", errorMessage
            ));
        }
    }

    @GetMapping
    public ResponseEntity<List<Employee>> getAllEmployees() {
        return ResponseEntity.ok(employeeService.getAllEmployees());
    }

    @GetMapping("/{employeeId}")
    public ResponseEntity<Employee> getEmployeeById(@PathVariable String employeeId) {
        return employeeService.getEmployeeByEmployeeId(employeeId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/check-email/{email}")
    public ResponseEntity<Boolean> checkEmailExists(@PathVariable String email) {
        return ResponseEntity.ok(employeeService.existsByEmail(email));
    }

    @GetMapping("/check-employee-id/{employeeId}")
    public ResponseEntity<Boolean> checkEmployeeIdExists(@PathVariable String employeeId) {
        return ResponseEntity.ok(employeeService.existsByEmployeeId(employeeId));
    }

    @GetMapping("/next-id")
    public ResponseEntity<Map<String, String>> getNextEmployeeId() {
        String nextId = employeeService.generateNextEmployeeId();
        return ResponseEntity.ok(Map.of("employeeId", nextId));
    }

    @GetMapping("/payroll-dashboard")
    public String showPayrollDashboard(Model model) {
        return "payroll-dashboard";
    }

    @GetMapping("/deductions-summary")
    @ResponseBody
    public Map<String, Object> getDeductionsSummary() {
        Map<String, Object> deductions = new HashMap<>();
        
        // PF Details
        Map<String, Object> pf = new HashMap<>();
        pf.put("name", "Provident Fund (PF)");
        pf.put("percentage", 12);
        pf.put("description", "Retirement benefit scheme with employer matching");
        deductions.put("pf", pf);
        
        // Professional Tax Details
        Map<String, Object> profTax = new HashMap<>();
        profTax.put("name", "Professional Tax");
        profTax.put("amount", 200);
        profTax.put("description", "State-specific tax on income");
        deductions.put("professionalTax", profTax);
        
        // Income Tax (TDS) Details
        Map<String, Object> tds = new HashMap<>();
        tds.put("name", "Income Tax (TDS)");
        tds.put("minRate", 5);
        tds.put("maxRate", 30);
        tds.put("description", "Based on annual income slab");
        deductions.put("incomeTax", tds);
        
        // Insurance Details
        Map<String, Object> insurance = new HashMap<>();
        insurance.put("name", "Insurance Premiums");
        insurance.put("health", 500);
        insurance.put("life", 200);
        insurance.put("accident", 100);
        deductions.put("insurance", insurance);
        
        return deductions;
    }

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
        if (employee == null) {
            return "redirect:/login";
        }

        // Add employee data to model
        model.addAttribute("employee", employee);
        
        return "dashboard";
    }
}