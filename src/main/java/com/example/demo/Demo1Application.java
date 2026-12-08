package com.example.demo;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class Demo1Application {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public static void main(String[] args) {
        SpringApplication.run(Demo1Application.class, args);
    }

    @Bean
    public CommandLineRunner initUsers() {
        return args -> {
            // Delete existing users to ensure we start fresh
            userRepository.deleteAll();

            // Initialize admin user with encrypted password
            User admin = new User();
            admin.setEmail("admin.worksphere@gmail.com");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setRole("ADMIN");
            userRepository.save(admin);

            // Initialize HR user with encrypted password
            User hr = new User();
            hr.setEmail("hr.worksphere@gmail.com");
            hr.setPassword(passwordEncoder.encode("hr@123"));
            hr.setRole("HR");
            userRepository.save(hr);

            System.out.println("Admin and HR users initialized with encrypted passwords");
        };
    }
}
