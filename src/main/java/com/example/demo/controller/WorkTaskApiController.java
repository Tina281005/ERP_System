package com.example.demo.controller;

import com.example.demo.model.WorkTask;
import com.example.demo.model.Employee;
import com.example.demo.model.TaskQuery;
import com.example.demo.model.TaskCompletion;
import com.example.demo.service.WorkTaskService;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.TaskAIService;
import com.example.demo.service.FileStorageService;
import com.example.demo.repository.TaskQueryRepository;
import com.example.demo.repository.TaskCompletionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
public class WorkTaskApiController {

    @Autowired
    private WorkTaskService workTaskService;

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private TaskAIService taskAIService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private TaskQueryRepository taskQueryRepository;

    @Autowired
    private TaskCompletionRepository taskCompletionRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @GetMapping
    public List<WorkTask> getAllTasks() {
        return workTaskService.getAllTasks();
    }

    @PostMapping
    public ResponseEntity<?> createTask(@RequestBody Map<String, Object> request) {
        try {
            WorkTask task = new WorkTask();
            String taskTitle = (String) request.get("taskTitle");
            String description = (String) request.get("description");
            
            task.setTaskTitle(taskTitle);
            task.setDescription(description);
            task.setDueDate(java.time.LocalDate.parse((String) request.get("dueDate")));
            task.setPriority((String) request.get("priority"));
            task.setStatus("PENDING");

            // Get initial employeeId from request
            String employeeId = (String) request.get("employeeId");
            
            // Use AI to suggest an employee if none was selected
            if (employeeId == null || employeeId.isEmpty()) {
                Map<String, String> aiSuggestion = taskAIService.suggestEmployeeForTask(taskTitle, description);
                String aiEmployeeId = aiSuggestion.get("employee_id");
                task.setAiReasoning(aiSuggestion.get("reasoning"));
                
                if (aiEmployeeId == null || aiEmployeeId.isEmpty()) {
                    return ResponseEntity.badRequest().body(Map.of(
                        "status", "error",
                        "message", "AI could not suggest an employee: " + aiSuggestion.get("reasoning")
                    ));
                }
                
                employeeId = aiEmployeeId;
            }

            // At this point, we should have a valid employeeId either from user selection or AI
            final String finalEmployeeId = employeeId;
            Employee employee = employeeService.getEmployeeByEmployeeId(finalEmployeeId)
                    .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + finalEmployeeId));
            task.setEmployee(employee);

            WorkTask savedTask = workTaskService.saveTask(task);
            
            // Send real-time update
            messagingTemplate.convertAndSend("/topic/tasks", savedTask);
            
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Task created successfully" + (task.getAiReasoning() != null ? " (AI assigned)" : ""),
                "data", savedTask
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @PostMapping("/{taskId}/query")
    public ResponseEntity<?> submitQuery(
            @PathVariable Long taskId,
            @RequestBody Map<String, String> request) {
        try {
            WorkTask task = workTaskService.getTaskById(taskId)
                    .orElseThrow(() -> new RuntimeException("Task not found"));

            // Create query using the constructor
            TaskQuery query = new TaskQuery(task, request.get("queryText"));
            
            // Save the query
            TaskQuery savedQuery = taskQueryRepository.save(query);

            // Send real-time update for new query
            messagingTemplate.convertAndSend("/topic/task-queries", Map.of(
                "action", "new",
                "query", savedQuery
            ));

            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Query submitted successfully",
                "data", savedQuery
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @PostMapping("/{taskId}/complete")
    public ResponseEntity<?> completeTask(
            @PathVariable Long taskId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "notes", required = false) String notes) {
        try {
            WorkTask task = workTaskService.getTaskById(taskId)
                    .orElseThrow(() -> new RuntimeException("Task not found"));

            if (!task.getStatus().equals("IN_PROGRESS")) {
                return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Task must be in progress to be completed"
                ));
            }

            // Store the proof file
            String fileName = fileStorageService.storeFile(file, taskId);

            // Create task completion record using the constructor
            TaskCompletion completion = new TaskCompletion(task, fileName, notes);
            taskCompletionRepository.save(completion);

            // Update task status to COMPLETED
            task.setStatus("COMPLETED");
            task.setCompletedAt(java.time.LocalDateTime.now());
            workTaskService.saveTask(task);

            // Send real-time update
            messagingTemplate.convertAndSend("/topic/tasks", task);

            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Task completed successfully"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", "Error processing task completion: " + e.getMessage()
            ));
        }
    }

    @PutMapping("/{taskId}/status")
    public ResponseEntity<?> updateTaskStatus(
            @PathVariable Long taskId,
            @RequestBody Map<String, String> request) {
        try {
            String status = request.get("status");
            if (status == null || status.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Status is required"
                ));
            }

            WorkTask updatedTask = workTaskService.updateTaskStatus(taskId, status);
            
            // Send real-time update
            messagingTemplate.convertAndSend("/topic/tasks", updatedTask);

            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Task status updated successfully",
                "data", updatedTask
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @PutMapping("/{taskId}")
    public ResponseEntity<?> updateTask(
            @PathVariable Long taskId,
            @RequestBody Map<String, Object> request) {
        try {
            WorkTask task = workTaskService.getTaskById(taskId)
                    .orElseThrow(() -> new RuntimeException("Task not found"));

            // Update task fields
            if (request.containsKey("taskTitle")) {
                task.setTaskTitle((String) request.get("taskTitle"));
            }
            if (request.containsKey("description")) {
                task.setDescription((String) request.get("description"));
            }
            if (request.containsKey("dueDate")) {
                task.setDueDate(java.time.LocalDate.parse((String) request.get("dueDate")));
            }
            if (request.containsKey("priority")) {
                task.setPriority((String) request.get("priority"));
            }
            if (request.containsKey("status")) {
                task.setStatus((String) request.get("status"));
                if (task.getStatus().equals("COMPLETED")) {
                    task.setCompletedAt(java.time.LocalDateTime.now());
                }
            }
            if (request.containsKey("employeeId")) {
                String employeeId = (String) request.get("employeeId");
                Employee employee = employeeService.getEmployeeByEmployeeId(employeeId)
                        .orElseThrow(() -> new RuntimeException("Employee not found"));
                task.setEmployee(employee);
            }

            WorkTask updatedTask = workTaskService.updateTask(task);
            
            // Send real-time update
            messagingTemplate.convertAndSend("/topic/tasks", updatedTask);

            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Task updated successfully",
                "data", updatedTask
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<?> deleteTask(@PathVariable Long taskId) {
        try {
            workTaskService.deleteTask(taskId);
            
            // Send real-time update for task deletion
            messagingTemplate.convertAndSend("/topic/tasks/delete", taskId);

            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Task deleted successfully"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<WorkTask>> getEmployeeTasks(@PathVariable String employeeId) {
        return ResponseEntity.ok(workTaskService.getTasksByEmployee(employeeId));
    }
} 