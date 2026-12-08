package com.example.demo.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_queries")
public class TaskQuery {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "work_task_id", nullable = false, updatable = false)
    @JsonBackReference
    private WorkTask task;

    @Column(name = "query_text", columnDefinition = "TEXT", nullable = false)
    private String queryText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private boolean resolved = false;

    @Column(columnDefinition = "TEXT")
    private String response;

    public TaskQuery() {
        this.createdAt = LocalDateTime.now();
        this.resolved = false;
    }

    public TaskQuery(WorkTask task, String queryText) {
        if (task == null) {
            throw new IllegalArgumentException("Task cannot be null");
        }
        if (queryText == null || queryText.trim().isEmpty()) {
            throw new IllegalArgumentException("Query text cannot be empty");
        }
        this.task = task;
        this.queryText = queryText;
        this.createdAt = LocalDateTime.now();
        this.resolved = false;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (task == null) {
            throw new IllegalStateException("Task cannot be null when creating a TaskQuery");
        }
        if (queryText == null || queryText.trim().isEmpty()) {
            throw new IllegalStateException("Query text cannot be empty");
        }
    }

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
        if (task == null) {
            throw new IllegalArgumentException("Task cannot be null");
        }
        this.task = task;
    }

    public String getQueryText() {
        return queryText;
    }

    public void setQueryText(String queryText) {
        if (queryText == null || queryText.trim().isEmpty()) {
            throw new IllegalArgumentException("Query text cannot be empty");
        }
        this.queryText = queryText;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    protected void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }
}
