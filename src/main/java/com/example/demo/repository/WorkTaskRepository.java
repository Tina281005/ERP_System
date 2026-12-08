package com.example.demo.repository;

import com.example.demo.model.WorkTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WorkTaskRepository extends JpaRepository<WorkTask, Long> {
    List<WorkTask> findByEmployeeEmployeeId(String employeeId);
    List<WorkTask> findByStatus(String status);
    List<WorkTask> findByEmployeeEmployeeIdAndStatus(String employeeId, String status);
} 