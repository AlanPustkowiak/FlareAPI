package com.stowa.FlareAPI.auth;

import java.util.Optional;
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
}
