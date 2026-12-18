package com.stowa.FlareAPI.auth;

public record CurrentUserResponse(
        Long id, String firstName, Role role, boolean mustChangePassword) {

    static CurrentUserResponse from(UserAccount account) {
        var firstName =
                account.getEmployee() == null
                        ? "Administrator"
                        : account.getEmployee().getFirstName();
        return new CurrentUserResponse(
                account.getId(), firstName, account.getRole(), account.isMustChangePassword());
    }
}
