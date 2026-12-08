package com.example.demo.repository;

import com.example.demo.model.Payroll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollRepository extends JpaRepository<Payroll, Long> {
    @Query("SELECT p FROM Payroll p WHERE p.employee.id = :employeeId AND p.month = :month")
    Optional<Payroll> findByEmployeeIdAndMonth(@Param("employeeId") Long employeeId, @Param("month") LocalDate month);
    
    Optional<Payroll> findByEmployeeId(Long employeeId);
    
    List<Payroll> findByMonth(LocalDate month);
    List<Payroll> findByProcessedFalse();
    
    @Query("SELECT p FROM Payroll p WHERE p.employee.id = :employeeId ORDER BY p.month DESC")
    List<Payroll> findByEmployeeIdOrderByMonthDesc(@Param("employeeId") Long employeeId);
    
    @Query("SELECT SUM(p.pf + p.tax) FROM Payroll p WHERE p.employee.id = :employeeId")
    double getTotalDeductionsByEmployeeId(@Param("employeeId") Long employeeId);

    @Query("SELECT SUM(p.basicSalary + p.hra + p.specialAllowance) FROM Payroll p WHERE p.employee.id = :employeeId")
    double getTotalEarningsByEmployeeId(@Param("employeeId") Long employeeId);

    @Query("SELECT DISTINCT p.month FROM Payroll p WHERE p.employee.id = :employeeId ORDER BY p.month DESC")
    List<LocalDate> findDistinctMonthsByEmployeeId(@Param("employeeId") Long employeeId);
    
    @Query("SELECT p FROM Payroll p WHERE p.employee.id = :employeeId AND p.month = (SELECT MAX(p2.month) FROM Payroll p2 WHERE p2.employee.id = :employeeId)")
    Optional<Payroll> findLatestByEmployeeId(@Param("employeeId") Long employeeId);

    @Query("SELECT p FROM Payroll p WHERE p.employee.employeeId = :employeeId")
    List<Payroll> findAllByEmployee_EmployeeId(@Param("employeeId") String employeeId);
}