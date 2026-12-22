package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.employee.Employee;
import com.stowa.FlareAPI.role.Permission;
import com.stowa.FlareAPI.role.Role;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "user_accounts")
@Getter
@Setter
@NoArgsConstructor
class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    private Employee employee;

    /** Only for the technical admin account; employee accounts log in with the employee's email. */
    private String email;

    private String passwordHash;

    @ManyToMany
    @JoinTable(
            name = "user_account_roles",
            joinColumns = @JoinColumn(name = "user_account_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    private boolean enabled = true;

    private boolean mustChangePassword;

    private int failedLoginAttempts;

    private Instant lockedUntil;

    private Instant lastLoginAt;

    String getLogin() {
        return employee == null ? email : employee.getEmail();
    }

    List<Permission> effectivePermissions() {
        return roles.stream()
                .flatMap(role -> role.effectivePermissions().stream())
                .distinct()
                .sorted()
                .toList();
    }
}
