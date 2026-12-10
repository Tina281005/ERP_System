package com.example.demo.service;

import com.example.demo.model.Employee;
import com.example.demo.model.Payroll;
import com.example.demo.repository.PayrollRepository;
import com.example.demo.repository.EmployeeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.io.ByteArrayOutputStream;
import com.itextpdf.text.Document;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.Font;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;

@Service
public class PayrollService {
    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private EmployeeService employeeService;

    public Optional<Payroll> getPayrollByEmployeeId(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            return Optional.empty();
        }
        return payrollRepository.findByEmployeeId(employee.get().getId());
    }

    public Optional<Payroll> getPayrollByEmployeeIdAndMonth(String employeeId, LocalDate month) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            return Optional.empty();
        }
        return payrollRepository.findByEmployeeIdAndMonth(employee.get().getId(), month);
    }

    public List<Payroll> getPayrollsByMonth(LocalDate month) {
        return payrollRepository.findByMonth(month);
    }

    public List<Payroll> getUnprocessedPayrolls() {
        return payrollRepository.findByProcessedFalse();
    }

    public Payroll processPayroll(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new IllegalArgumentException("Employee not found");
        }
        return processPayroll(employee.get());
    }

    private Payroll processPayroll(Employee employee) {
        // Use the first day of the current month
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        
        // Check if payroll already exists for this month
        Optional<Payroll> existingPayroll = payrollRepository.findByEmployeeIdAndMonth(employee.getId(), currentMonth);
        if (existingPayroll.isPresent()) {
            Payroll payroll = existingPayroll.get();
            // Recalculate the payroll to ensure correct values
            calculatePayrollComponents(payroll, employee);
            payroll.setProcessed(true);
            return payrollRepository.save(payroll);
        }
        
        // Create new payroll
        Payroll payroll = new Payroll();
        payroll.setEmployee(employee);
        payroll.setMonth(currentMonth);
        payroll.setProcessed(true);
        
        // Calculate all payroll components
        calculatePayrollComponents(payroll, employee);
        
        return payrollRepository.save(payroll);
    }

    private void calculatePayrollComponents(Payroll payroll, Employee employee) {
        // Calculate salary components
        double annualSalary = employee.getAnnualSalary();
        double monthlySalary = annualSalary / 12;

        // Basic Salary (50% of monthly salary)
        double basicSalary = monthlySalary * 0.5;
        payroll.setBasicSalary(basicSalary);

        // HRA (30% of monthly salary)
        double hra = monthlySalary * 0.3;
        payroll.setHra(hra);

        // Special Allowance (20% of monthly salary)
        double specialAllowance = monthlySalary * 0.2;
        payroll.setSpecialAllowance(specialAllowance);

        // Gross Salary
        double grossSalary = basicSalary + hra + specialAllowance;
        payroll.setGrossSalary(grossSalary);

        // PF (12% of basic salary)
        double pf = basicSalary * 0.12;
        
        // Tax calculation based on annual income
        double tax = calculateTax(annualSalary) / 12; // Convert annual tax to monthly

        // Calculate total deductions
        double totalDeductions = pf + tax;

        // Ensure deductions don't exceed 50% of gross salary
        if (totalDeductions > (grossSalary * 0.5)) {
            double maxDeductions = grossSalary * 0.5;
            // Adjust deductions proportionally
            double ratio = maxDeductions / totalDeductions;
            pf *= ratio;
            tax *= ratio;
            totalDeductions = maxDeductions;
        }

        payroll.setPf(pf);
        payroll.setTax(tax);

        // Net Salary (cannot be negative)
        double netSalary = grossSalary - totalDeductions;
        payroll.setNetSalary(Math.max(netSalary, 0));

        // Employer Contributions
        double employerPf = basicSalary * 0.12;
        payroll.setEmployerPf(employerPf);
        
        double healthInsurance = 5000.0;
        payroll.setHealthInsurance(healthInsurance);
        
        double totalCtc = grossSalary + employerPf + healthInsurance;
        payroll.setTotalCtc(totalCtc);
    }

    private double calculateTax(double annualIncome) {
        // Monthly tax calculation
        if (annualIncome <= 400000) {
            return 0;
        } else if (annualIncome <= 800000) {
            return (annualIncome - 400000) * 0.05;
        } else if (annualIncome <= 1200000) {
            return 20000 + (annualIncome - 800000) * 0.10;
        } else if (annualIncome <= 1600000) {
            return 60000 + (annualIncome - 1200000) * 0.15;
        } else if (annualIncome <= 2000000) {
            return 120000 + (annualIncome - 1600000) * 0.20;
        } else if (annualIncome <= 2400000) {
            return 200000 + (annualIncome - 2000000) * 0.25;
        } else {
            return 300000 + (annualIncome - 2400000) * 0.30;
        }
    }

    public Payroll getPayroll(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new RuntimeException("Employee not found");
        }
        
        // Get the current month's payroll
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        Optional<Payroll> existingPayroll = payrollRepository.findByEmployeeIdAndMonth(employee.get().getId(), currentMonth);
        
        if (existingPayroll.isPresent()) {
            return existingPayroll.get();
        }
        
        // If no payroll exists, create a new one
        Payroll payroll = new Payroll();
        payroll.setEmployee(employee.get());
        payroll.setMonth(currentMonth);
        payroll.setProcessed(true);
        
        // Calculate all payroll components
        calculatePayrollComponents(payroll, employee.get());
        
        return payrollRepository.save(payroll);
    }

    public List<Payroll> getPendingPayrolls() {
        return payrollRepository.findByProcessedFalse();
    }

    public double getTotalPayrollForMonth(LocalDate month) {
        List<Payroll> payrolls = payrollRepository.findByMonth(month);
        return payrolls.stream()
                .mapToDouble(Payroll::getNetSalary)
                .sum();
    }

    public byte[] generatePayrollPdf(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new IllegalArgumentException("Employee not found");
        }
        return generatePayrollPdf(employee.get());
    }

    private byte[] generatePayrollPdf(Employee employee) {
        try {
            Optional<Payroll> payroll = getPayrollByEmployeeId(employee.getEmployeeId());
            if (payroll.isEmpty()) {
                throw new RuntimeException("Payroll not found");
            }

            // Create PDF document
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, baos);
            document.open();

            // Add company logo/header
            document.add(new Paragraph("Worksphere", FontFactory.getFont(FontFactory.HELVETICA, 20, Font.BOLD)));
            document.add(new Paragraph("Payroll Slip", FontFactory.getFont(FontFactory.HELVETICA, 16, Font.BOLD)));
            document.add(new Paragraph("For the month of " + 
                payroll.get().getMonth().format(DateTimeFormatter.ofPattern("MMMM yyyy")), 
                FontFactory.getFont(FontFactory.HELVETICA, 12)));
            document.add(Chunk.NEWLINE);

            // Employee Details Section
            PdfPTable employeeDetails = new PdfPTable(2);
            employeeDetails.setWidthPercentage(100);
            employeeDetails.setSpacingBefore(10f);
            employeeDetails.setSpacingAfter(10f);

            addTableCell(employeeDetails, "Employee ID:", employee.getEmployeeId());
            addTableCell(employeeDetails, "Employee Name:", employee.getName());
            addTableCell(employeeDetails, "Designation:", employee.getDesignation());
            addTableCell(employeeDetails, "Department:", employee.getDepartment());
            document.add(employeeDetails);

            // Salary Details Section
            document.add(new Paragraph("Salary Details", FontFactory.getFont(FontFactory.HELVETICA, 14, Font.BOLD)));
            document.add(Chunk.NEWLINE);

            PdfPTable salaryDetails = new PdfPTable(2);
            salaryDetails.setWidthPercentage(100);
            salaryDetails.setSpacingBefore(10f);
            salaryDetails.setSpacingAfter(10f);

            // Earnings
            addTableCell(salaryDetails, "Basic Salary:", formatCurrency(payroll.get().getBasicSalary()));
            addTableCell(salaryDetails, "HRA:", formatCurrency(payroll.get().getHra()));
            addTableCell(salaryDetails, "Special Allowance:", formatCurrency(payroll.get().getSpecialAllowance()));
            addTableCell(salaryDetails, "Gross Salary:", formatCurrency(payroll.get().getGrossSalary()));
            
            // Deductions
            document.add(salaryDetails);
            document.add(new Paragraph("Deductions", FontFactory.getFont(FontFactory.HELVETICA, 14, Font.BOLD)));
            document.add(Chunk.NEWLINE);

            PdfPTable deductions = new PdfPTable(2);
            deductions.setWidthPercentage(100);
            deductions.setSpacingBefore(10f);
            deductions.setSpacingAfter(10f);

            addTableCell(deductions, "PF:", formatCurrency(payroll.get().getPf()));
            addTableCell(deductions, "Tax:", formatCurrency(payroll.get().getTax()));
            addTableCell(deductions, "Total Deductions:", formatCurrency(payroll.get().getPf() + payroll.get().getTax()));
            document.add(deductions);

            // Net Salary
            document.add(Chunk.NEWLINE);
            PdfPTable netSalary = new PdfPTable(2);
            netSalary.setWidthPercentage(100);
            netSalary.setSpacingBefore(10f);
            netSalary.setSpacingAfter(10f);

            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA, 12, Font.BOLD);
            PdfPCell netSalaryLabel = new PdfPCell(new Phrase("Net Salary:", boldFont));
            PdfPCell netSalaryValue = new PdfPCell(new Phrase(formatCurrency(payroll.get().getNetSalary()), boldFont));
            netSalaryLabel.setBorder(Rectangle.TOP);
            netSalaryValue.setBorder(Rectangle.TOP);
            netSalary.addCell(netSalaryLabel);
            netSalary.addCell(netSalaryValue);
            document.add(netSalary);

            // Footer
            document.add(Chunk.NEWLINE);
            document.add(new Paragraph("This is a computer-generated document. No signature is required.", 
                FontFactory.getFont(FontFactory.HELVETICA, 10, Font.ITALIC)));
            document.add(new Paragraph("Generated on: " + 
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss")), 
                FontFactory.getFont(FontFactory.HELVETICA, 10)));

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate payroll PDF", e);
        }
    }

    private void addTableCell(PdfPTable table, String label, String value) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, FontFactory.getFont(FontFactory.HELVETICA, 12)));
        PdfPCell valueCell = new PdfPCell(new Phrase(value, FontFactory.getFont(FontFactory.HELVETICA, 12)));
        labelCell.setBorder(Rectangle.NO_BORDER);
        valueCell.setBorder(Rectangle.NO_BORDER);
        table.addCell(labelCell);
        table.addCell(valueCell);
    }

    private String formatCurrency(double amount) {
        return String.format("₹%.2f", amount);
    }

    public Map<String, Object> getPayrollSummary(LocalDate month) {
        List<Payroll> payrolls = payrollRepository.findByMonth(month);
        long totalEmployees = employeeRepository.count();
        long processedPayrolls = payrolls.stream().filter(Payroll::isProcessed).count();
        
        if (payrolls.isEmpty()) {
            List<Employee> employees = employeeRepository.findAll();
            payrolls = employees.stream()
                    .map(this::processPayroll)
                    .toList();
            processedPayrolls = payrolls.stream().filter(Payroll::isProcessed).count();
        }
        
        long pendingPayrolls = totalEmployees - processedPayrolls;
        double totalPayrollAmount = payrolls.stream()
                .filter(Payroll::isProcessed)
                .mapToDouble(Payroll::getNetSalary)
                .sum();

        return Map.of(
            "totalEmployees", totalEmployees,
            "processedPayrolls", processedPayrolls,
            "pendingPayrolls", pendingPayrolls,
            "totalPayrollAmount", totalPayrollAmount
        );
    }

    public List<Payroll> processAllPayrolls() {
        List<Employee> employees = employeeRepository.findAll();
        return employees.stream()
                .map(this::processPayroll)
                .toList();
    }

    public List<Payroll> reprocessAllPayrolls() {
        List<Payroll> allPayrolls = payrollRepository.findAll();
        return allPayrolls.stream()
                .map(payroll -> {
                    calculatePayrollComponents(payroll, payroll.getEmployee());
                    return payrollRepository.save(payroll);
                })
                .toList();
    }

    public List<Payroll> getRecentPayrolls(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new RuntimeException("Employee not found");
        }
        return payrollRepository.findByEmployeeIdOrderByMonthDesc(employee.get().getId());
    }

    public double getTotalDeductions(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new RuntimeException("Employee not found");
        }
        Double total = payrollRepository.getTotalDeductionsByEmployeeId(employee.get().getId());
        return total != null ? total : 0.0;
    }

    public double getTotalEarnings(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new RuntimeException("Employee not found");
        }
        Double total = payrollRepository.getTotalEarningsByEmployeeId(employee.get().getId());
        return total != null ? total : 0.0;
    }

    public List<LocalDate> getAvailableMonths(String employeeId) {
        Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(employeeId);
        if (employee.isEmpty()) {
            throw new RuntimeException("Employee not found");
        }
        return payrollRepository.findDistinctMonthsByEmployeeId(employee.get().getId());
    }

    public double calculateTotalMonthlyPayroll() {
        List<Employee> employees = employeeRepository.findAll();
        return employees.stream()
                .mapToDouble(Employee::getAnnualSalary)
                .sum() / 12.0;
    }

    public Map<String, Integer> getSalaryDistribution() {
        List<Employee> employees = employeeRepository.findAll();
        Map<String, Integer> distribution = new HashMap<>();
        
        distribution.put("0-3L", 0);
        distribution.put("3-6L", 0);
        distribution.put("6-9L", 0);
        distribution.put("9-12L", 0);
        distribution.put("12L+", 0);
        
        for (Employee employee : employees) {
            double salary = employee.getAnnualSalary();
            if (salary < 300000) {
                distribution.put("0-3L", distribution.get("0-3L") + 1);
            } else if (salary < 600000) {
                distribution.put("3-6L", distribution.get("3-6L") + 1);
            } else if (salary < 900000) {
                distribution.put("6-9L", distribution.get("6-9L") + 1);
            } else if (salary < 1200000) {
                distribution.put("9-12L", distribution.get("9-12L") + 1);
            } else {
                distribution.put("12L+", distribution.get("12L+") + 1);
            }
        }
        
        return distribution;
    }

    public Optional<Payroll> findById(Long id) {
        return payrollRepository.findById(id);
    }

    public Payroll savePayroll(Payroll payroll) {
        return payrollRepository.save(payroll);
    }

    public List<Payroll> findAll() {
        return payrollRepository.findAll();
    }

    public void deleteById(Long id) {
        payrollRepository.deleteById(id);
    }
}