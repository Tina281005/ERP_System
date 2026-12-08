package com.example.demo.controller;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/test")
public class TestController {

    @Autowired
    private UserRepository userRepository;
    
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @GetMapping("/admin-info")
    public Map<String, Object> getAdminInfo() {
        Map<String, Object> response = new HashMap<>();
        
        Optional<User> adminUser = userRepository.findByEmail("admin.worksphere@gmail.com");
        if (adminUser.isPresent()) {
            User admin = adminUser.get();
            response.put("found", true);
            response.put("email", admin.getEmail());
            response.put("role", admin.getRole());
            
            // Don't expose the full password, just the first few characters
            String password = admin.getPassword();
            response.put("passwordLength", password.length());
            response.put("passwordStart", password.substring(0, Math.min(10, password.length())));
            response.put("isBCrypt", password.startsWith("$2a$") || password.startsWith("$2b$") || password.startsWith("$2y$"));
        } else {
            response.put("found", false);
            response.put("message", "Admin user not found");
        }
        
        return response;
    }
    
    @PostMapping("/update-admin-password")
    public Map<String, Object> updateAdminPassword(@RequestParam String currentPassword, @RequestParam String newPassword) {
        Map<String, Object> response = new HashMap<>();
        
        Optional<User> adminUser = userRepository.findByEmail("admin.worksphere@gmail.com");
        if (adminUser.isPresent()) {
            User admin = adminUser.get();
            
            // Check if current password matches
            if (currentPassword.equals(admin.getPassword())) {
                // Update to new password (not encoded)
                admin.setPassword(newPassword);
                userRepository.save(admin);
                
                response.put("success", true);
                response.put("message", "Admin password updated successfully");
            } else {
                response.put("success", false);
                response.put("message", "Current password is incorrect");
            }
        } else {
            response.put("success", false);
            response.put("message", "Admin user not found");
        }
        
        return response;
    }
    
    @GetMapping("/fix-admin-password")
    public Map<String, Object> fixAdminPassword() {
        Map<String, Object> response = new HashMap<>();
        
        Optional<User> adminUser = userRepository.findByEmail("admin.worksphere@gmail.com");
        if (adminUser.isPresent()) {
            User admin = adminUser.get();
            
            // Set a simple password for testing
            admin.setPassword("admin123");
            userRepository.save(admin);
            
            response.put("success", true);
            response.put("message", "Admin password fixed to 'admin123'");
        } else {
            response.put("success", false);
            response.put("message", "Admin user not found");
        }
        
        return response;
    }
} 