package com.example.demo.repository;

import com.example.demo.model.LeaveRequest;
import com.example.demo.model.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {
    List<LeaveRequest> findByEmployee_EmployeeId(String employeeId);
    List<LeaveRequest> findByEmployee_EmployeeIdOrderByStartDateDesc(String employeeId);
    List<LeaveRequest> findByStatus(LeaveStatus status);
    List<LeaveRequest> findByEmployee_EmployeeIdAndStatus(String employeeId, LeaveStatus status);
    int countByEmployee_EmployeeIdAndStatus(String employeeId, LeaveStatus status);
    List<LeaveRequest> findByEmployeeEmployeeIdOrderByStartDateDesc(String employeeId);
    
    @Modifying
    @Query("DELETE FROM LeaveRequest lr WHERE lr.employee.employeeId = :employeeId")
    @Transactional
    void deleteByEmployee_EmployeeId(@Param("employeeId") String employeeId);
    
    @Modifying
    @Query("DELETE FROM LeaveRequest lr WHERE lr.id = :id")
    void deleteById(@Param("id") Long id);

    List<LeaveRequest> findByStartDateBetweenOrEndDateBetween(
        LocalDate startDate1, LocalDate endDate1,
        LocalDate startDate2, LocalDate endDate2
    );

    List<LeaveRequest> findByStatusAndStartDateBetweenOrStatusAndEndDateBetween(
        LeaveStatus status1, LocalDate startDate1, LocalDate endDate1,
        LeaveStatus status2, LocalDate startDate2, LocalDate endDate2
    );
} 