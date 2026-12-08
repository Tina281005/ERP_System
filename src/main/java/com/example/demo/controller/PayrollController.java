package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.model.Payroll;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.PayrollService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
public class PayrollController {
    @Autowired
    private PayrollService payrollService;

    @Autowired
    private EmployeeService employeeService;

    @GetMapping("/employee/payroll-slip")
    public String showPayrollSlip(@RequestParam("id") String employeeId, Model model) {
        Employee employee = employeeService.getEmployeeByEmployeeId(employeeId)
            .orElseThrow(() -> new RuntimeException("Employee not found"));
        model.addAttribute("employee", employee);
        return "payroll-slip";
    }

    @GetMapping("/api/payrolls/employee/{employeeId}")
    @ResponseBody
    public ResponseEntity<?> getPayrollByEmployeeId(@PathVariable String employeeId) {
        try {
            Employee employee = employeeService.getEmployeeByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
            
            Optional<Payroll> payrollOpt = payrollService.getPayrollByEmployeeId(employeeId);
            if (payrollOpt.isEmpty()) {
                return ResponseEntity.status(404)
                    .body(Map.of(
                        "status", "error",
                        "message", "Payroll not found"
                    ));
            }
            
            return ResponseEntity.ok()
                .body(Map.of(
                    "status", "success",
                    "data", payrollOpt.get()
                ));
        } catch (Exception e) {
            return ResponseEntity.status(404)
                .body(Map.of(
                    "status", "error",
                    "message", e.getMessage()
                ));
        }
    }

    @GetMapping("/api/payrolls/summary")
    public ResponseEntity<Map<String, Object>> getPayrollSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate month) {
        return ResponseEntity.ok(payrollService.getPayrollSummary(month));
    }

    @PostMapping("/api/payrolls/process/{employeeId}")
    public ResponseEntity<?> processPayroll(@PathVariable String employeeId) {
        try {
            Payroll payroll = payrollService.processPayroll(employeeId);
            return ResponseEntity.ok(payroll);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error processing payroll: " + e.getMessage());
        }
    }

    @PostMapping("/api/payrolls/process-all")
    public ResponseEntity<?> processAllPayrolls() {
        try {
            List<Payroll> payrolls = payrollService.processAllPayrolls();
            return ResponseEntity.ok(payrolls);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error processing payrolls: " + e.getMessage());
        }
    }

    @PostMapping("/api/payrolls/reprocess-all")
    public ResponseEntity<?> reprocessAllPayrolls() {
        try {
            List<Payroll> payrolls = payrollService.reprocessAllPayrolls();
            return ResponseEntity.ok(payrolls);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error reprocessing payrolls: " + e.getMessage());
        }
    }

    @GetMapping("/api/payrolls/{employeeId}")
    public ResponseEntity<?> getPayrollById(@PathVariable String employeeId) {
        try {
            Optional<Payroll> payrollOpt = payrollService.getPayrollByEmployeeId(employeeId);
            if (payrollOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok(payrollOpt.get());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error fetching payroll: " + e.getMessage());
        }
    }

    @GetMapping("/api/payrolls/month/{month}")
    public ResponseEntity<List<Payroll>> getPayrollsByMonth(
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ResponseEntity.ok(payrollService.getPayrollsByMonth(month.atDay(1)));
    }

    @GetMapping("/api/payrolls/pending")
    public ResponseEntity<List<Payroll>> getPendingPayrolls() {
        return ResponseEntity.ok(payrollService.getUnprocessedPayrolls());
    }

    @GetMapping("/api/payrolls/total/{month}")
    public ResponseEntity<Double> getTotalPayrollForMonth(
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ResponseEntity.ok(payrollService.getTotalPayrollForMonth(month.atDay(1)));
    }

    @GetMapping("/api/payrolls/generate-pdf/{employeeId}")
    public ResponseEntity<?> generatePayrollPdf(@PathVariable String employeeId) {
        try {
            byte[] pdfBytes = payrollService.generatePayrollPdf(employeeId);
            return ResponseEntity.ok()
                .header("Content-Type", "application/pdf")
                .header("Content-Disposition", "attachment; filename=payroll-slip.pdf")
                .body(pdfBytes);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error generating PDF: " + e.getMessage());
        }
    }
}