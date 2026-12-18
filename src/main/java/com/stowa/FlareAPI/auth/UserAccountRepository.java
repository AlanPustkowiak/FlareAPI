package com.stowa.FlareAPI.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    @Query(
            """
            select a from UserAccount a left join a.employee e
            where lower(a.email) = lower(:email) or lower(e.email) = lower(:email)
            """)
    Optional<UserAccount> findByLogin(String email);

    @EntityGraph(attributePaths = "employee")
    Optional<UserAccount> findWithEmployeeById(Long id);
}
