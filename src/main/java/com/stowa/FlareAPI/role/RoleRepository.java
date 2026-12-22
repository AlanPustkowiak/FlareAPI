package com.stowa.FlareAPI.role;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RoleRepository extends JpaRepository<Role, Long> {

    interface RoleAccountCount {
        Long getRoleId();

        long getAccountCount();
    }

    @EntityGraph(attributePaths = "permissions")
    @Query("select r from Role r order by r.systemAdmin desc, lower(r.name) asc")
    List<Role> findAllWithPermissions();

    @EntityGraph(attributePaths = "permissions")
    Optional<Role> findWithPermissionsById(Long id);

    Optional<Role> findBySystemAdminTrue();

    @Query(
            value =
                    """
                    select role_id as roleId, count(*) as accountCount
                    from user_account_roles
                    group by role_id
                    """,
            nativeQuery = true)
    List<RoleAccountCount> countAccountsByRole();

    @Query(
            value = "select count(*) from user_account_roles where role_id = :roleId",
            nativeQuery = true)
    long countAccountsByRoleId(Long roleId);

    @Query(
            value =
                    """
                    select uar.user_account_id
                    from user_account_roles uar
                    where uar.role_id = :roleId
                      and not exists (
                          select 1
                          from user_account_roles admin_uar
                          join roles admin_role on admin_role.id = admin_uar.role_id
                          where admin_uar.user_account_id = uar.user_account_id
                            and admin_role.system_admin
                      )
                    """,
            nativeQuery = true)
    List<Long> findNonAdminAccountIdsByRoleId(Long roleId);
}
