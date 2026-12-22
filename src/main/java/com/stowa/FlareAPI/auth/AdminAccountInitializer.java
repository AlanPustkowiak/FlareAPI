package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.role.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
class AdminAccountInitializer implements ApplicationRunner {

    private final AdminProperties admin;
    private final UserAccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(admin.email()) || !StringUtils.hasText(admin.password())) {
            log.warn(
                    "FLARE_ADMIN_EMAIL or FLARE_ADMIN_PASSWORD is not set, no admin account created");
            return;
        }
        if (accountRepository.findByLogin(admin.email()).isPresent()) {
            return;
        }
        var adminRole =
                roleRepository
                        .findBySystemAdminTrue()
                        .orElseThrow(() -> new IllegalStateException("System admin role missing"));
        var account = new UserAccount();
        account.setEmail(admin.email().strip());
        account.setPasswordHash(passwordEncoder.encode(admin.password()));
        account.getRoles().add(adminRole);
        accountRepository.save(account);
        log.info("Created admin account {}", account.getEmail());
    }
}
