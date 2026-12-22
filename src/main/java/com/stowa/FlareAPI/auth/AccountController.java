package com.stowa.FlareAPI.auth;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
class AccountController {

    private final AccountService accountService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ACCOUNTS_MANAGE', 'PASSWORDS_RESET')")
    PagedModel<AccountResponse> search(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) Long roleId,
            @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(accountService.search(query, enabled, roleId, pageable));
    }

    @GetMapping("/available-employees")
    @PreAuthorize("hasAuthority('ACCOUNTS_MANAGE')")
    List<AvailableEmployeeResponse> availableEmployees(
            @RequestParam(defaultValue = "") String query) {
        return accountService.availableEmployees(query);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ACCOUNTS_MANAGE', 'PASSWORDS_RESET')")
    AccountResponse findById(@PathVariable Long id) {
        return accountService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACCOUNTS_MANAGE')")
    AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        return accountService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ACCOUNTS_MANAGE')")
    AccountResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountRequest request,
            Authentication authentication) {
        return accountService.update(id, request, Long.parseLong(authentication.getName()));
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PASSWORDS_RESET')")
    void resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request,
            Authentication authentication) {
        accountService.resetPassword(id, request, Long.parseLong(authentication.getName()));
    }
}
