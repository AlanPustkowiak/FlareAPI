package com.stowa.FlareAPI.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Login and logout are handled by Spring Security, see {@link SecurityConfig}. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();
    private final AccountService accountService;

    @GetMapping("/me")
    CurrentUserResponse me(Authentication authentication) {
        return accountService.currentUser(Long.parseLong(authentication.getName()));
    }

    /**
     * The session was signed in before the change, so its authentication may still carry {@link
     * AccountService#PASSWORD_CHANGE_REQUIRED}: replace it, so the user can go on without logging
     * in again.
     */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        accountService.changePassword(
                Long.parseLong(authentication.getName()),
                request,
                httpRequest.getSession().getId());
        var unrestricted =
                authentication.toBuilder()
                        .authorities(authorities ->
                                authorities.removeIf(authority ->
                                        AccountService.PASSWORD_CHANGE_REQUIRED.equals(
                                                authority.getAuthority())))
                        .build();
        securityContextRepository.saveContext(
                new SecurityContextImpl(unrestricted), httpRequest, httpResponse);
    }
}
