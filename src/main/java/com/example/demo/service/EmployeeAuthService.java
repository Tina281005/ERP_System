package com.example.demo.service;

import com.example.demo.model.Employee;
import com.example.demo.repository.EmployeeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class EmployeeAuthService {
    
    @Autowired
    private EmployeeRepository employeeRepository;

    public boolean authenticateEmployee(String email, String password) {
        Optional<Employee> employeeOpt = employeeRepository.findByEmail(email);
        if (employeeOpt.isPresent()) {
            Employee employee = employeeOpt.get();
            boolean isAuthenticated = employee.getPassword().equals(password);
            
            if (isAuthenticated) {
                // Update last login date
                employee.setLastLoginDate(LocalDateTime.now());
                employeeRepository.save(employee);
            }
            
            return isAuthenticated;
        }
        return false;
    }

    public Employee getEmployeeByEmail(String email) {
        return employeeRepository.findByEmail(email).orElse(null);
    }
}
