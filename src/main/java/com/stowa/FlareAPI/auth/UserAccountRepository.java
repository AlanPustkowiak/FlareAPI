package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.employee.Employee;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query(
            """
            select a from UserAccount a left join fetch a.employee e
            where lower(a.email) = lower(:email) or lower(e.email) = lower(:email)
            """)
    Optional<UserAccount> findByLogin(String email);

    @EntityGraph(attributePaths = {"employee", "roles", "roles.permissions"})
    Optional<UserAccount> findWithDetailsById(Long id);

    @Query("select a.employee.id from UserAccount a where a.id = :id")
    Optional<Long> findEmployeeIdById(Long id);

    @Query(
            value =
                    """
                    select a.id from UserAccount a
                    left join a.employee e
                    where (:query = ''
                           or lower(coalesce(a.email, e.email)) like lower(concat('%', :query, '%'))
                           or lower(concat(coalesce(e.firstName, ''), ' ', coalesce(e.lastName, ''))) like lower(concat('%', :query, '%'))
                           or lower(concat(coalesce(e.lastName, ''), ' ', coalesce(e.firstName, ''))) like lower(concat('%', :query, '%')))
                      and (:enabled is null or a.enabled = :enabled)
                      and (:roleId is null or exists (select 1 from a.roles r where r.id = :roleId))
                    order by coalesce(e.lastName, '') asc, coalesce(e.firstName, '') asc, a.id asc
                    """,
            countQuery =
                    """
                    select count(a.id) from UserAccount a
                    left join a.employee e
                    where (:query = ''
                           or lower(coalesce(a.email, e.email)) like lower(concat('%', :query, '%'))
                           or lower(concat(coalesce(e.firstName, ''), ' ', coalesce(e.lastName, ''))) like lower(concat('%', :query, '%'))
                           or lower(concat(coalesce(e.lastName, ''), ' ', coalesce(e.firstName, ''))) like lower(concat('%', :query, '%')))
                      and (:enabled is null or a.enabled = :enabled)
                      and (:roleId is null or exists (select 1 from a.roles r where r.id = :roleId))
                    """)
    Page<Long> searchIds(String query, Boolean enabled, Long roleId, Pageable pageable);

    @EntityGraph(attributePaths = {"employee", "roles"})
    List<UserAccount> findAllWithEmployeeAndRolesByIdIn(Collection<Long> ids);

    @Query(
            """
            select count(distinct a.id) from UserAccount a
            join a.roles r
            where a.enabled = true and r.systemAdmin = true and a.id <> :excludedAccountId
            """)
    long countOtherEnabledSystemAdmins(Long excludedAccountId);

    @Query(
            """
            select e from Employee e
            where not exists (select 1 from UserAccount a where a.employee = e)
              and (:query = ''
                   or lower(concat(e.firstName, ' ', e.lastName)) like lower(concat('%', :query, '%'))
                   or lower(concat(e.lastName, ' ', e.firstName)) like lower(concat('%', :query, '%'))
                   or lower(e.email) like lower(concat('%', :query, '%')))
            order by e.lastName asc, e.firstName asc, e.id asc
            """)
    List<Employee> findAvailableEmployees(String query, Pageable pageable);
}
