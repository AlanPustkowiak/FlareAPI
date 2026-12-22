package com.stowa.FlareAPI.common;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    record InvalidField(String field, String message) {}

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        var problem = exception.getBody();
        problem.setDetail("Niepoprawne dane");
        problem.setProperty(
                "errors",
                exception.getFieldErrors().stream()
                        .map(error -> new InvalidField(error.getField(), error.getDefaultMessage()))
                        .toList());
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @ExceptionHandler
    ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException exception) {
        var constraint =
                exception.getCause() instanceof ConstraintViolationException violation
                        ? violation.getConstraintName()
                        : null;
        var detail =
                switch (constraint) {
                    case "employees_email_key", "idx_employees_email_lower" ->
                            "Pracownik z tym adresem email już istnieje";
                    case "departments_name_key" -> "Departament o tej nazwie już istnieje";
                    case "employees_department_id_fkey" ->
                            "Nie można usunąć departamentu, w którym są pracownicy";
                    case "idx_roles_name_lower" -> "Rola o tej nazwie już istnieje";
                    case "user_account_roles_role_id_fkey" ->
                            "Nie można usunąć roli przypisanej do kont użytkowników";
                    case "user_accounts_employee_id_key" ->
                            "Ten pracownik ma już konto użytkownika";
                    case null, default -> {
                        log.warn("Unmapped data integrity violation", exception);
                        yield "Operacja narusza spójność danych";
                    }
                };
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detail);
    }

    @ExceptionHandler
    ProblemDetail handleAuthentication(AuthenticationException exception) {
        var detail =
                switch (exception) {
                    case BadCredentialsException _ -> "Nieprawidłowy email lub hasło";
                    case LockedException _ ->
                            "Konto jest tymczasowo zablokowane po zbyt wielu nieudanych próbach"
                                    + " logowania. Spróbuj ponownie za 15 minut";
                    case DisabledException _ ->
                            "Konto jest nieaktywne. Skontaktuj się z administratorem";
                    default -> "Zaloguj się, aby kontynuować";
                };
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detail);
    }

    @ExceptionHandler
    ProblemDetail handleAccessDenied(AccessDeniedException exception) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Brak uprawnień do wykonania tej operacji");
    }

    @ExceptionHandler
    ProblemDetail handleUnexpected(Exception exception) {
        log.error("Unexpected error", exception);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Wystąpił nieoczekiwany błąd");
    }
}
