package com.stowa.FlareAPI.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Login and logout are handled by Spring Security, see {@link SecurityConfig}. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

    private final AccountService accountService;

    @GetMapping("/me")
    CurrentUserResponse me(Authentication authentication) {
        return accountService.currentUser(Long.parseLong(authentication.getName()));
    }
}
