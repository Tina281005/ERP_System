package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.model.LeaveRequest;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.LeaveRequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

@Controller
public class AdminAttendanceController {

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private LeaveRequestService leaveRequestService;

    @GetMapping("/admin/attendance")
    public String showAttendancePage(Model model, @RequestParam(required = false) String search) {
        // Get all employees
        List<Employee> employees = employeeService.getAllEmployees();
        
        // Filter employees if search parameter is provided
        if (search != null && !search.trim().isEmpty()) {
            employees = employees.stream()
                    .filter(emp -> emp.getName().toLowerCase().contains(search.toLowerCase()))
                    .toList();
        }

        // Get current month's leave requests
        List<LeaveRequest> currentMonthLeaves = leaveRequestService.getLeaveRequestsByMonth(LocalDate.now());

        model.addAttribute("employees", employees);
        model.addAttribute("leaveRequests", currentMonthLeaves);
        model.addAttribute("search", search);

        return "admin/attendance";
    }
} 