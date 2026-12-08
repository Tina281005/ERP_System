package com.example.demo.controller;

import com.example.demo.model.WorkTask;
import com.example.demo.model.Employee;
import com.example.demo.service.WorkTaskService;
import com.example.demo.service.EmployeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Controller
public class WorkTaskController {

    @Autowired
    private WorkTaskService workTaskService;

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @GetMapping("/assign-work")
    public String showAssignWorkPage(Model model) {
        return "assign-work";
    }

    @GetMapping("/tasks")
    public String showTasksPage(Model model) {
        return "admin/assigned-tasks";
    }

    @GetMapping("/my-tasks")
    public String showMyTasksPage(Model model) {
        return "emp-portal/my-tasks";
    }

    @GetMapping("/all-tasks")
    public String showAllTasksPage(Model model) {
        return "all-tasks";
    }

    @GetMapping("/tasks/{taskId}")
    public String viewTaskDetails(@PathVariable Long taskId, Model model) {
        WorkTask task = workTaskService.getTaskById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found"));
        model.addAttribute("task", task);
        return "admin/task-details";
    }

    @GetMapping("/tasks/{taskId}/edit")
    public String editTask(@PathVariable Long taskId, Model model) {
        WorkTask task = workTaskService.getTaskById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found"));
        model.addAttribute("task", task);
        return "admin/edit-task";
    }
} 