package com.stowa.FlareAPI.employee;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @EntityGraph(attributePaths = "department")
    @Query(
            """
            select e from Employee e
            where (lower(concat(e.firstName, ' ', e.lastName)) like lower(concat('%', :query, '%'))
                   or lower(e.email) like lower(concat('%', :query, '%'))
                   or lower(e.jobTitle) like lower(concat('%', :query, '%')))
              and (:status is null or e.status = :status)
              and (:departmentId is null or e.department.id = :departmentId)
            """)
    Page<Employee> search(
            String query, EmployeeStatus status, Integer departmentId, Pageable pageable);
}
