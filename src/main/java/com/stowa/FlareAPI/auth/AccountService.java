package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.role.Permission;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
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
class AccountService implements UserDetailsService {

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

    CurrentUserResponse currentUser(long accountId) {
        return accountRepository
                .findWithDetailsById(accountId)
                .map(CurrentUserResponse::from)
                .orElseThrow();
    }

    /**
     * Signs out the account's other sessions: a changed password should lock out whoever had it.
     */
    @Transactional
    void changePassword(long accountId, ChangePasswordRequest request, String currentSessionId) {
        var account = accountRepository.findWithDetailsById(accountId).orElseThrow();
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw invalidPassword("Obecne hasło jest nieprawidłowe");
        }
        var newPassword = request.newPassword();
        if (newPassword.equals(request.currentPassword())) {
            throw invalidPassword("Nowe hasło musi się różnić od obecnego");
        }
        var emailName = account.getLogin().split("@")[0];
        if (emailName.length() >= 3
                && newPassword.toLowerCase().contains(emailName.toLowerCase())) {
            throw invalidPassword("Hasło nie może zawierać adresu email");
        }
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw invalidPassword("Hasło jest za długie");
        }
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setMustChangePassword(false);
        sessionRepository.findByPrincipalName(account.getId().toString()).keySet().stream()
                .filter(sessionId -> !sessionId.equals(currentSessionId))
                .forEach(sessionRepository::deleteById);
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
