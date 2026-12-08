package com.example.demo.model;

import jakarta.persistence.*;

@Entity
@Table(name = "employee_auth") // ✅ Changed table name to separate from 'employees'
public class EmployeeAuth {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String username;  // ✅ Added username field
    private String email;
    private String department;
    private String password; // Stores hashed password
    private boolean processed = false; // Default value

    // Default Constructor
    public EmployeeAuth() {}

    // Parameterized Constructor
    public EmployeeAuth(String name, String username, String email, String department, String password) {
        this.name = name;
        this.username = username;
        this.email = email;
        this.department = department;
        this.password = password;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; } // ✅ Added getter and setter for username

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public boolean isProcessed() { return processed; }
    public void setProcessed(boolean processed) { this.processed = processed; }
}
