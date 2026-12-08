package com.example.demo.repository;

import com.example.demo.model.TaskQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskQueryRepository extends JpaRepository<TaskQuery, Long> {
    List<TaskQuery> findByTaskId(Long taskId);
    List<TaskQuery> findByTaskIdAndResolved(Long taskId, boolean resolved);
    List<TaskQuery> findByResolvedFalse();
} 