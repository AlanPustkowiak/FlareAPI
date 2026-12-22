package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.employee.EmployeeRepository;
import com.stowa.FlareAPI.role.Permission;
import com.stowa.FlareAPI.role.Role;
import com.stowa.FlareAPI.role.RoleRepository;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountService implements UserDetailsService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    /**
     * Given to an account whose password was set by someone else: until the owner sets their own,
     * it may only use /api/auth (see SecurityConfig).
     */
    static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";

    /** BCrypt only hashes the first 72 bytes and Spring Security rejects longer passwords. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserAccountRepository accountRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final FindByIndexNameSessionRepository<?> sessionRepository;

    /**
     * The principal's username is the account id, so it stays valid when the employee's email
     * changes.
     */
    @Override
    public UserDetails loadUserByUsername(String email) {
        var account =
                accountRepository
                        .findByLogin(email.strip())
                        .orElseThrow(() -> new UsernameNotFoundException("Unknown login"));
        var authorities = new ArrayList<String>();
        account.effectivePermissions().stream().map(Permission::name).forEach(authorities::add);
        if (account.isMustChangePassword()) {
            authorities.add(PASSWORD_CHANGE_REQUIRED);
        }
        return User.withUsername(account.getId().toString())
                .password(account.getPasswordHash())
                .authorities(authorities.toArray(String[]::new))
                .disabled(!account.isEnabled())
                .accountLocked(
                        account.getLockedUntil() != null
                                && account.getLockedUntil().isAfter(Instant.now()))
                .build();
    }

    public Optional<Long> findEmployeeId(long accountId) {
        return accountRepository.findEmployeeIdById(accountId);
    }

    CurrentUserResponse currentUser(long accountId) {
        return accountRepository
                .findWithDetailsById(accountId)
                .map(CurrentUserResponse::from)
                .orElseThrow();
    }

    Page<AccountResponse> search(String query, Boolean enabled, Long roleId, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        var idPage = accountRepository.searchIds(query.strip(), enabled, roleId, pageRequest);
        if (idPage.isEmpty()) {
            return Page.empty(pageRequest);
        }
        var byId =
                accountRepository.findAllWithEmployeeAndRolesByIdIn(idPage.getContent()).stream()
                        .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        var content =
                idPage.getContent().stream().map(byId::get).map(AccountResponse::from).toList();
        return new PageImpl<>(content, pageRequest, idPage.getTotalElements());
    }

    AccountResponse findById(Long id) {
        return AccountResponse.from(getWithDetails(id));
    }

    List<AvailableEmployeeResponse> availableEmployees(String query) {
        return accountRepository
                .findAvailableEmployees(query.strip(), PageRequest.of(0, 20))
                .stream()
                .map(AvailableEmployeeResponse::from)
                .toList();
    }

    @Transactional
    AccountResponse create(CreateAccountRequest request) {
        var employee =
                employeeRepository
                        .findById(request.employeeId())
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND, "Nie znaleziono pracownika"));
        var roles = resolveRoles(request.roleIds());
        validatePasswordSafety(request.temporaryPassword(), employee.getEmail());

        var account = new UserAccount();
        account.setEmployee(employee);
        account.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        account.setMustChangePassword(true);
        account.getRoles().addAll(roles);
        return AccountResponse.from(accountRepository.saveAndFlush(account));
    }

    @Transactional
    AccountResponse update(Long id, UpdateAccountRequest request, long actorAccountId) {
        var account = getWithDetails(id);
        if (id.equals(actorAccountId) && !request.enabled()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nie można dezaktywować własnego konta");
        }
        var newRoles = resolveRoles(request.roleIds());
        var wasEnabledSystemAdmin =
                account.isEnabled() && account.getRoles().stream().anyMatch(Role::isSystemAdmin);
        var willBeEnabledSystemAdmin =
                request.enabled() && newRoles.stream().anyMatch(Role::isSystemAdmin);
        if (wasEnabledSystemAdmin
                && !willBeEnabledSystemAdmin
                && accountRepository.countOtherEnabledSystemAdmins(id) == 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "W systemie musi pozostać co najmniej jedno aktywne konto administratora");
        }

        var previousPermissions = Set.copyOf(account.effectivePermissions());
        account.setEnabled(request.enabled());
        account.getRoles().clear();
        account.getRoles().addAll(newRoles);
        accountRepository.saveAndFlush(account);
        if (!account.isEnabled()
                || !account.effectivePermissions().containsAll(previousPermissions)) {
            invalidateAllSessions(id);
        }
        return AccountResponse.from(account);
    }

    @Transactional
    void resetPassword(Long id, ResetPasswordRequest request, long actorAccountId) {
        if (id.equals(actorAccountId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Aby zmienić własne hasło, użyj opcji Zmień hasło");
        }
        var account = getWithDetails(id);
        validatePasswordSafety(request.temporaryPassword(), account.getLogin());
        account.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        account.setMustChangePassword(true);
        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        invalidateAllSessions(id);
    }

    /**
     * Signs out the account's other sessions: a changed password should lock out whoever had it.
     */
    @Transactional
    void changePassword(long accountId, ChangePasswordRequest request, String currentSessionId) {
        var account = accountRepository.findWithDetailsById(accountId).orElseThrow();
        var newPassword = request.newPassword();
        if (!account.isMustChangePassword()) {
            if (request.currentPassword() == null || request.currentPassword().isBlank()) {
                throw invalidPassword("Podaj obecne hasło");
            }
            if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
                throw invalidPassword("Obecne hasło jest nieprawidłowe");
            }
        }
        if (passwordEncoder.matches(newPassword, account.getPasswordHash())) {
            throw invalidPassword("Nowe hasło musi się różnić od obecnego");
        }
        validatePasswordSafety(newPassword, account.getLogin());
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setMustChangePassword(false);
        sessionRepository.findByPrincipalName(account.getId().toString()).keySet().stream()
                .filter(sessionId -> !sessionId.equals(currentSessionId))
                .forEach(sessionRepository::deleteById);
    }

    private UserAccount getWithDetails(Long id) {
        return accountRepository
                .findWithDetailsById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono konta"));
    }

    private List<Role> resolveRoles(Set<Long> roleIds) {
        var roles = roleRepository.findAllById(roleIds);
        if (roles.size() != roleIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono roli");
        }
        return roles;
    }

    private void invalidateAllSessions(Long accountId) {
        sessionRepository
                .findByPrincipalName(accountId.toString())
                .keySet()
                .forEach(sessionRepository::deleteById);
    }

    private static void validatePasswordSafety(String password, String email) {
        var emailName = email.split("@")[0];
        if (emailName.length() >= 3 && password.toLowerCase().contains(emailName.toLowerCase())) {
            throw invalidPassword("Hasło nie może zawierać adresu email");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw invalidPassword("Hasło jest za długie");
        }
    }

    private static ResponseStatusException invalidPassword(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    @Transactional
    @EventListener
    public void onLoginFailed(AuthenticationFailureBadCredentialsEvent event) {
        accountRepository
                .findByLogin(event.getAuthentication().getName().strip())
                .ifPresent(account -> {
                    account.setFailedLoginAttempts(account.getFailedLoginAttempts() + 1);
                    if (account.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                        account.setFailedLoginAttempts(0);
                        account.setLockedUntil(Instant.now().plus(LOCK_DURATION));
                    }
                });
    }

    @Transactional
    @EventListener
    public void onLoginSucceeded(AuthenticationSuccessEvent event) {
        var account =
                accountRepository
                        .findById(Long.valueOf(event.getAuthentication().getName()))
                        .orElseThrow();
        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        account.setLastLoginAt(Instant.now());
    }
}
