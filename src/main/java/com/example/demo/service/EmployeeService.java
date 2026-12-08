package com.example.demo.service;

import com.example.demo.model.Employee;
import com.example.demo.model.Payroll;
import com.example.demo.repository.EmployeeRepository;
import com.example.demo.repository.PayrollRepository;
import com.example.demo.repository.LeaveRequestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.HashMap;
import java.nio.file.StandardCopyOption;

@Service
public class EmployeeService {
    @Autowired
    private EmployeeRepository employeeRepository;
    
    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // Update the upload directory to be in static/images/employees
    private final String uploadDir = "src/main/resources/static/images/employees";
    private final String photoUrlPrefix = "/images/employees/";

    public Employee addEmployee(Employee employee, MultipartFile photo) throws IOException {
        // Validate required fields
        if (employee.getName() == null || employee.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Name is required");
        }
        if (employee.getEmail() == null || employee.getEmail().trim().isEmpty()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (employee.getPassword() == null || employee.getPassword().trim().isEmpty()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (employee.getDepartment() == null || employee.getDepartment().trim().isEmpty()) {
            throw new IllegalArgumentException("Department is required");
        }
        if (employee.getDesignation() == null || employee.getDesignation().trim().isEmpty()) {
            throw new IllegalArgumentException("Designation is required");
        }
        if (employee.getDateOfJoining() == null) {
            throw new IllegalArgumentException("Date of joining is required");
        }

        // Check if email already exists
        if (employeeRepository.existsByEmail(employee.getEmail())) {
            throw new IllegalArgumentException("Email already exists");
        }

        // Generate new employee ID
        String newEmployeeId = generateNextEmployeeId();
        employee.setEmployeeId(newEmployeeId);
        
        // Encrypt password before saving
        String hashedPassword = passwordEncoder.encode(employee.getPassword());
        employee.setPassword(hashedPassword);
        
        // Handle photo upload if provided
        if (photo != null && !photo.isEmpty()) {
            String photoUrl = savePhoto(photo, newEmployeeId);
            employee.setPhotoUrl(photoUrl);
        }

        // Set initial last login date
        employee.setLastLoginDate(LocalDateTime.now());

        try {
            return employeeRepository.save(employee);
        } catch (Exception e) {
            // If there's an error saving the employee, delete the photo if it was saved
            if (employee.getPhotoUrl() != null) {
                try {
                    deletePhoto(employee.getPhotoUrl());
                } catch (Exception ex) {
                    // Log the error but don't throw it since the main operation already failed
                    System.err.println("Failed to delete photo after employee save failure: " + ex.getMessage());
                }
            }
            throw new RuntimeException("Failed to save employee: " + e.getMessage());
        }
    }

    public Employee updateEmployee(String employeeId, String employeeJson, MultipartFile photo) throws IOException {
        Employee existingEmployee = employeeRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));

        Employee updatedEmployee = objectMapper.readValue(employeeJson, Employee.class);
        
        // Preserve the ID and photo URL if not being updated
        updatedEmployee.setId(existingEmployee.getId());
        updatedEmployee.setEmployeeId(employeeId);
        
        // Handle password update
        if (updatedEmployee.getPassword() != null && !updatedEmployee.getPassword().isEmpty()) {
            updatedEmployee.setPassword(passwordEncoder.encode(updatedEmployee.getPassword()));
        } else {
            updatedEmployee.setPassword(existingEmployee.getPassword());
        }
        
        if (photo != null && !photo.isEmpty()) {
            // Delete old photo if it exists
            if (existingEmployee.getPhotoUrl() != null) {
                deletePhoto(existingEmployee.getPhotoUrl());
            }
            String photoUrl = savePhoto(photo, employeeId);
            updatedEmployee.setPhotoUrl(photoUrl);
        } else {
            updatedEmployee.setPhotoUrl(existingEmployee.getPhotoUrl());
        }

        return employeeRepository.save(updatedEmployee);
    }

    public void deleteEmployee(String employeeId) {
        Employee employee = employeeRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        
        try {
            // First delete associated leave requests
            leaveRequestRepository.deleteByEmployee_EmployeeId(employeeId);
            
            // Then delete associated payroll records
            List<Payroll> payrolls = payrollRepository.findAllByEmployee_EmployeeId(employeeId);
            if (!payrolls.isEmpty()) {
                payrollRepository.deleteAll(payrolls);
            }
            
            // Delete photo file if exists
            if (employee.getPhotoUrl() != null && !employee.getPhotoUrl().isEmpty()) {
                try {
                    deletePhoto(employee.getPhotoUrl());
                } catch (Exception e) {
                    // Log but continue if photo deletion fails
                    System.err.println("Warning: Failed to delete photo for employee " + employeeId + ": " + e.getMessage());
                }
            }
            
            // Finally delete the employee
            employeeRepository.delete(employee);
        } catch (Exception e) {
            String errorMessage = "Error deleting employee " + employeeId + ": " + e.getMessage();
            System.err.println(errorMessage);
            e.printStackTrace();
            throw new RuntimeException(errorMessage);
        }
    }

    public List<Employee> getAllEmployees() {
        return employeeRepository.findAll();
    }

    public Optional<Employee> getEmployeeByEmployeeId(String employeeId) {
        return employeeRepository.findByEmployeeId(employeeId);
    }

    public String generateNextEmployeeId() {
        // Get the last employee to determine the next number
        Employee lastEmployee = employeeRepository.findTopByOrderByIdDesc();
        int nextNumber = 1;
        
        if (lastEmployee != null && lastEmployee.getEmployeeId() != null) {
            String lastId = lastEmployee.getEmployeeId();
            if (lastId.startsWith("25")) {
                try {
                    nextNumber = Integer.parseInt(lastId.substring(2)) + 1;
                } catch (NumberFormatException e) {
                    // If parsing fails, start from 1
                    nextNumber = 1;
                }
            }
        }
        
        return String.format("25%02d", nextNumber);
    }

    private String savePhoto(MultipartFile photo, String employeeId) throws IOException {
        // Create upload directory if it doesn't exist
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        // Generate filename using employee ID and original file extension
        String originalFilename = photo.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        } else {
            extension = ".jpg";
        }
        
        // Create a URL-safe filename that's compatible with both old and new formats
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        String filename = employeeId + "_" + uuid + extension;
        filename = filename.replaceAll("[^a-zA-Z0-9.-]", "_");
        
        Path filePath = uploadPath.resolve(filename);

        // Save file
        Files.copy(photo.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        return filename;
    }

    private void deletePhoto(String photoUrl) {
        try {
            if (photoUrl != null && !photoUrl.isEmpty()) {
                Path photoPath = Paths.get(uploadDir, photoUrl);
                Files.deleteIfExists(photoPath);
            }
        } catch (IOException e) {
            // Log error but don't throw exception
            System.err.println("Error deleting photo file: " + e.getMessage());
        }
    }

    public boolean existsByEmail(String email) {
        return employeeRepository.existsByEmail(email);
    }

    public boolean existsByEmployeeId(String employeeId) {
        return employeeRepository.existsByEmployeeId(employeeId);
    }

    public Employee authenticateEmployee(String email, String password) {
        System.out.println("Attempting to authenticate employee with email: " + email);
        
        Employee employee = employeeRepository.findByEmail(email)
                .orElseThrow(() -> {
                    System.out.println("Employee not found with email: " + email);
                    return new RuntimeException("Invalid email or password");
                });
        
        System.out.println("Found employee: " + employee.getName());
        System.out.println("Stored password hash: " + employee.getPassword());
        System.out.println("Attempting to match password...");
        
        if (!passwordEncoder.matches(password, employee.getPassword())) {
            System.out.println("Password mismatch");
            throw new RuntimeException("Invalid email or password");
        }

        System.out.println("Password matched successfully");
        
        // Update last login time
        employee.setLastLoginDate(LocalDateTime.now());
        return employeeRepository.save(employee);
    }

    public Employee changePassword(String employeeId, String currentPassword, String newPassword) {
        Employee employee = employeeRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        
        if (!passwordEncoder.matches(currentPassword, employee.getPassword())) {
            throw new RuntimeException("Current password is incorrect");
        }
        
        employee.setPassword(passwordEncoder.encode(newPassword));
        return employeeRepository.save(employee);
    }

    public Map<String, Integer> getEmployeeDistributionByDepartment() {
        List<Employee> employees = employeeRepository.findAll();
        Map<String, Integer> distribution = new HashMap<>();
        
        // Initialize departments
        distribution.put("IT", 0);
        distribution.put("HR", 0);
        distribution.put("Finance", 0);
        distribution.put("Operations", 0);
        distribution.put("Marketing", 0);
        
        // Count employees in each department
        for (Employee employee : employees) {
            String department = employee.getDepartment();
            if (department != null && distribution.containsKey(department)) {
                distribution.put(department, distribution.get(department) + 1);
            }
        }
        
        return distribution;
    }

    public Employee findByEmail(String email) {
        return employeeRepository.findByEmail(email).orElse(null);
    }

    @Transactional(readOnly = true)
    public Optional<Employee> getEmployeeById(Long employeeId) {
        return employeeRepository.findById(employeeId);
    }
} 