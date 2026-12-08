package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import jakarta.validation.constraints.PositiveOrZero;

@Entity
@Table(name = "payrolls")
public class Payroll {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "employee_id")
    private Employee employee;

    private LocalDate month;
    private boolean processed;

    // Salary Components
    private double basicSalary;
    private double hra;
    private double specialAllowance;
    private double grossSalary;

    // Deductions
    private double pf;
    private double tax;
    
    @Column(nullable = false)
    @PositiveOrZero(message = "Net salary cannot be negative")
    private double netSalary;

    // Employer Contributions
    private double employerPf;
    private double healthInsurance;
    private double totalCtc;

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public LocalDate getMonth() {
        return month;
    }

    public void setMonth(LocalDate month) {
        this.month = month;
    }

    public boolean isProcessed() {
        return processed;
    }

    public void setProcessed(boolean processed) {
        this.processed = processed;
    }

    public double getBasicSalary() {
        return basicSalary;
    }

    public void setBasicSalary(double basicSalary) {
        this.basicSalary = basicSalary;
    }

    public double getHra() {
        return hra;
    }

    public void setHra(double hra) {
        this.hra = hra;
    }

    public double getSpecialAllowance() {
        return specialAllowance;
    }

    public void setSpecialAllowance(double specialAllowance) {
        this.specialAllowance = specialAllowance;
    }

    public double getGrossSalary() {
        return grossSalary;
    }

    public void setGrossSalary(double grossSalary) {
        this.grossSalary = grossSalary;
    }

    public double getPf() {
        return pf;
    }

    public void setPf(double pf) {
        this.pf = pf;
    }

    public double getTax() {
        return tax;
    }

    public void setTax(double tax) {
        this.tax = tax;
    }

    public double getNetSalary() {
        return netSalary;
    }

    public void setNetSalary(double netSalary) {
        this.netSalary = Math.max(netSalary, 0);
    }

    public double getEmployerPf() {
        return employerPf;
    }

    public void setEmployerPf(double employerPf) {
        this.employerPf = employerPf;
    }

    public double getHealthInsurance() {
        return healthInsurance;
    }

    public void setHealthInsurance(double healthInsurance) {
        this.healthInsurance = healthInsurance;
    }

    public double getTotalCtc() {
        return totalCtc;
    }

    public void setTotalCtc(double totalCtc) {
        this.totalCtc = totalCtc;
    }
}