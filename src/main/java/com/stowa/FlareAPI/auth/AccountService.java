package com.stowa.FlareAPI.auth;

import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class AccountService implements UserDetailsService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserAccountRepository accountRepository;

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
        return User.withUsername(account.getId().toString())
                .password(account.getPasswordHash())
                .roles(account.getRole().name())
                .disabled(!account.isEnabled())
                .accountLocked(
                        account.getLockedUntil() != null
                                && account.getLockedUntil().isAfter(Instant.now()))
                .build();
    }

    CurrentUserResponse currentUser(long accountId) {
        return accountRepository
                .findWithEmployeeById(accountId)
                .map(CurrentUserResponse::from)
                .orElseThrow();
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
