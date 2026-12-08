package com.example.demo.repository;

import com.example.demo.model.EmployeeAuth;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface EmployeeAuthRepository extends JpaRepository<EmployeeAuth, Long> {
    Optional<EmployeeAuth> findByUsername(String username); // ✅ Changed from email to username
}
