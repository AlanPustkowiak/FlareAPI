package com.stowa.FlareAPI.repository;

import com.stowa.FlareAPI.model.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @Transactional
    void deleteEmployeeById(Long id);
    Optional<Employee> findEmployeeById(Long id);

    List<Employee> findByDepartmentId(Integer departmentId);

    List<Employee> findByStatus(Employee.EmployeeStatus status);

    List<Employee> findByHireDateBetween(LocalDate startDate, LocalDate endDate);

    @Query("""
            select e from Employee e
            where lower(e.name) like lower(concat('%', :query, '%'))
               or lower(e.email) like lower(concat('%', :query, '%'))
               or lower(e.jobTitle) like lower(concat('%', :query, '%'))
            """)
    List<Employee> search(@Param("query") String query);
}
