package com.stowa.FlareAPI.employee;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @Override
    @EntityGraph(attributePaths = "department")
    List<Employee> findAll();

    @EntityGraph(attributePaths = "department")
    List<Employee> findByDepartmentId(Integer departmentId);

    @EntityGraph(attributePaths = "department")
    List<Employee> findByStatus(EmployeeStatus status);

    @EntityGraph(attributePaths = "department")
    List<Employee> findByHireDateBetween(LocalDate startDate, LocalDate endDate);

    @EntityGraph(attributePaths = "department")
    @Query("""
            select e from Employee e
            where lower(e.name) like lower(concat('%', :query, '%'))
               or lower(e.email) like lower(concat('%', :query, '%'))
               or lower(e.jobTitle) like lower(concat('%', :query, '%'))
            """)
    List<Employee> search(String query);
}
