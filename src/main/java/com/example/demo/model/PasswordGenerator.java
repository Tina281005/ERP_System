package com.example.demo.model;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordGenerator {
    private static final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public static String generateEncryptedPassword(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    public static void main(String[] args) {
        // Example usage
        String password = "siddharth@123";
        String encryptedPassword = generateEncryptedPassword(password);
        System.out.println("Original Password: " + password);
        System.out.println("Encrypted Password: " + encryptedPassword);
    }
} 