package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_completions")
public class TaskCompletion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "task_id", nullable = false)
    private WorkTask task;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    private String proofFilePath;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    @Column(nullable = false)
    private boolean approved;

    public TaskCompletion() {
        this.submittedAt = LocalDateTime.now();
        this.approved = false;
    }

    public TaskCompletion(WorkTask task, String proofFilePath, String notes) {
        this.task = task;
        this.proofFilePath = proofFilePath;
        this.notes = notes;
        this.submittedAt = LocalDateTime.now();
        this.approved = false;
    }

    @PrePersist
    protected void onCreate() {
        if (submittedAt == null) {
            submittedAt = LocalDateTime.now();
        }
        if (task == null) {
            throw new IllegalStateException("Task cannot be null when creating a TaskCompletion");
        }
        if (proofFilePath == null || proofFilePath.trim().isEmpty()) {
            throw new IllegalStateException("Proof file path cannot be empty");
        }
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public WorkTask getTask() {
        return task;
    }

    public void setTask(WorkTask task) {
        this.task = task;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getProofFilePath() {
        return proofFilePath;
    }

    public void setProofFilePath(String proofFilePath) {
        this.proofFilePath = proofFilePath;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean approved) {
        this.approved = approved;
    }
} 