package com.example.demo.service;

//Checks if username exists in the database and verifies the password.

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.example.demo.model.User;
import com.example.demo.model.Employee;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.EmployeeRepository;

import java.util.Optional;

@Service
public class AdminService {

    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private EmployeeRepository employeeRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    public String authenticateUserAndGetRole(String email, String password) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (passwordEncoder.matches(password, user.getPassword())) {
                return user.getRole().toUpperCase();
            }
        }
        return null;
    }
    
    public boolean authenticateEmployee(String email, String password) {
        Optional<Employee> employeeOpt = employeeRepository.findByEmail(email);
        if (employeeOpt.isPresent()) {
            Employee employee = employeeOpt.get();
            return passwordEncoder.matches(password, employee.getPassword());
        }
        return false;
    }

    public User getAdminByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }
}
