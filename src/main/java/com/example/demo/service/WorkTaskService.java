package com.example.demo.service;

import com.example.demo.model.Employee;
import com.example.demo.model.WorkTask;
import com.example.demo.repository.WorkTaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class WorkTaskService {

    @Autowired
    private WorkTaskRepository workTaskRepository;

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private TaskAIService taskAIService;

    public WorkTask assignTask(WorkTask task) {
        try {
            // Get AI suggestion for task assignment
            Map<String, String> aiSuggestion = taskAIService.suggestEmployeeForTask(
                task.getTaskTitle(),
                task.getDescription()
            );
            
            String suggestedEmployeeId = aiSuggestion.get("employee_id");
            String reasoning = aiSuggestion.get("reasoning");
            
            // If AI suggested a valid employee, assign the task
            if (suggestedEmployeeId != null && !suggestedEmployeeId.isEmpty()) {
                Optional<Employee> employee = employeeService.getEmployeeByEmployeeId(suggestedEmployeeId);
                if (employee.isPresent()) {
                    task.setEmployee(employee.get());
                    task.setAssignedAt(LocalDateTime.now());
                    WorkTask savedTask = workTaskRepository.save(task);
                    
                    // Add AI reasoning as a property of the task
                    savedTask.setAiReasoning(reasoning);
                    return workTaskRepository.save(savedTask);
                }
            }
            
            // If AI couldn't suggest an employee, throw an exception
            throw new RuntimeException("AI could not suggest an employee: " + reasoning);
            
        } catch (Exception e) {
            throw new RuntimeException("Error in AI task assignment: " + e.getMessage());
        }
    }

    public WorkTask assignTask(WorkTask task, String employeeId) {
        Employee employee = employeeService.getEmployeeByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        task.setEmployee(employee);
        task.setAssignedAt(LocalDateTime.now());
        return workTaskRepository.save(task);
    }

    public List<WorkTask> getTasksByEmployee(String employeeId) {
        return workTaskRepository.findByEmployeeEmployeeId(employeeId);
    }

    public List<WorkTask> getAllTasks() {
        return workTaskRepository.findAll();
    }

    public List<WorkTask> getTasksByStatus(String status) {
        return workTaskRepository.findByStatus(status);
    }

    public WorkTask updateTaskStatus(Long taskId, String status) {
        WorkTask task = workTaskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found"));
        task.setStatus(status);
        if (status.equals("COMPLETED")) {
            task.setCompletedAt(LocalDateTime.now());
        }
        return workTaskRepository.save(task);
    }

    public void deleteTask(Long taskId) {
        workTaskRepository.deleteById(taskId);
    }

    public Optional<WorkTask> getTaskById(Long taskId) {
        return workTaskRepository.findById(taskId);
    }

    public WorkTask updateTask(WorkTask task) {
        return workTaskRepository.save(task);
    }

    public WorkTask saveTask(WorkTask task) {
        return workTaskRepository.save(task);
    }
} 