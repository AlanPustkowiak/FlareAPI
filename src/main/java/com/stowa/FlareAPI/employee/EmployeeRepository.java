package com.stowa.FlareAPI.employee;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @EntityGraph(attributePaths = {"department", "department.head", "manager"})
    Optional<Employee> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"department", "department.head", "manager"})
    @Query(
            """
            select e from Employee e
            where (lower(concat(e.firstName, ' ', e.lastName)) like lower(concat('%', :query, '%'))
                   or lower(concat(e.lastName, ' ', e.firstName)) like lower(concat('%', :query, '%'))
                   or lower(e.email) like lower(concat('%', :query, '%'))
                   or lower(e.jobTitle) like lower(concat('%', :query, '%')))
              and (:status is null or e.status = :status)
              and (:departmentId is null or e.department.id = :departmentId)
            """)
    Page<Employee> search(
            String query, EmployeeStatus status, Integer departmentId, Pageable pageable);

    @EntityGraph(attributePaths = {"department", "department.head", "manager"})
    @Query(
            """
            select e from Employee e
            where e.id in :visibleIds
              and (lower(concat(e.firstName, ' ', e.lastName)) like lower(concat('%', :query, '%'))
                   or lower(concat(e.lastName, ' ', e.firstName)) like lower(concat('%', :query, '%'))
                   or lower(e.email) like lower(concat('%', :query, '%'))
                   or lower(e.jobTitle) like lower(concat('%', :query, '%')))
              and (:status is null or e.status = :status)
              and (:departmentId is null or e.department.id = :departmentId)
            """)
    Page<Employee> searchIn(
            String query,
            EmployeeStatus status,
            Integer departmentId,
            Collection<Long> visibleIds,
            Pageable pageable);

    @Query(
            value =
                    """
                    WITH RECURSIVE managers(id, manager_id) AS (
                        SELECT id, manager_id FROM employees WHERE id = :managerId
                        UNION ALL
                        SELECT e.id, e.manager_id FROM employees e JOIN managers m ON e.id = m.manager_id
                    ) CYCLE id SET is_cycle USING path
                    SELECT EXISTS(SELECT 1 FROM managers WHERE id = :employeeId)
                    """,
            nativeQuery = true)
    boolean hasInManagerChain(long managerId, long employeeId);

    @Query(
            value =
                    """
                    WITH RECURSIVE team(id) AS (
                        SELECT id FROM employees WHERE id = :rootEmployeeId
                        UNION ALL
                        SELECT e.id FROM employees e JOIN team t ON e.manager_id = t.id
                    ) CYCLE id SET is_cycle USING path
                    SELECT id FROM team
                    """,
            nativeQuery = true)
    List<Long> findSubtreeIds(long rootEmployeeId);
}
