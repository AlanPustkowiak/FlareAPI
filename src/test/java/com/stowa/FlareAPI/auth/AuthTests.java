package com.stowa.FlareAPI.auth;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.uniqueEmail;
import static com.stowa.FlareAPI.ApiFixtures.xsrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.stowa.FlareAPI.ApiFixtures;
import com.stowa.FlareAPI.ApiTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ApiTest
class AuthTests {

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @Autowired PasswordEncoder passwordEncoder;

    ApiFixtures api;

    @BeforeEach
    void setUp() {
        api = new ApiFixtures(mvc);
    }

    @Test
    void adminFromEnvironmentLogsInWithAnyLetterCase() {
        var login = login(ApiTest.ADMIN_EMAIL.toUpperCase(), ApiTest.ADMIN_PASSWORD);

        assertThat(login).hasStatus(HttpStatus.NO_CONTENT);
        var me = mvc.get().uri("/api/auth/me").cookie(session(login)).exchange();
        assertThat(me)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.firstName")
                .isEqualTo("Administrator");
        assertThat(me).bodyJson().extractingPath("$.role").isEqualTo("ADMIN");
    }

    @Test
    void employeeLogsInWithTheEmailFromTheRecords() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(api.createDepartment(), email);
        createAccount(employeeId, "haslo-jana");

        var me =
                mvc.get()
                        .uri("/api/auth/me")
                        .cookie(session(login(email, "haslo-jana")))
                        .exchange();

        assertThat(me).hasStatusOk().bodyJson().extractingPath("$.firstName").isEqualTo("Jan");
        assertThat(me).bodyJson().extractingPath("$.role").isEqualTo("EMPLOYEE");
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() {
        assertProblem(
                login(ApiTest.ADMIN_EMAIL, "zle-haslo"),
                HttpStatus.UNAUTHORIZED,
                "Nieprawidłowy email lub hasło");
        assertProblem(
                login(uniqueEmail(), "zle-haslo"),
                HttpStatus.UNAUTHORIZED,
                "Nieprawidłowy email lub hasło");
    }

    @Test
    void accountIsLockedAfterFiveFailedAttempts() {
        var email = uniqueEmail();
        createAccount(api.createEmployee(api.createDepartment(), email), "dobre-haslo");
        for (var attempt = 0; attempt < AccountService.MAX_FAILED_ATTEMPTS; attempt++) {
            assertThat(login(email, "zle-haslo")).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        assertProblem(
                login(email, "dobre-haslo"),
                HttpStatus.UNAUTHORIZED,
                "Konto jest tymczasowo zablokowane po zbyt wielu nieudanych próbach logowania."
                        + " Spróbuj ponownie za 15 minut");
    }

    @Test
    void successfulLoginResetsFailedAttempts() {
        var email = uniqueEmail();
        createAccount(api.createEmployee(api.createDepartment(), email), "dobre-haslo");
        for (var attempt = 1; attempt < AccountService.MAX_FAILED_ATTEMPTS; attempt++) {
            login(email, "zle-haslo");
        }
        assertThat(login(email, "dobre-haslo")).hasStatus(HttpStatus.NO_CONTENT);

        login(email, "zle-haslo");

        assertThat(login(email, "dobre-haslo")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void apiRequiresLogin() {
        assertProblem(
                mvc.get().uri("/api/employees").exchange(),
                HttpStatus.UNAUTHORIZED,
                "Zaloguj się, aby kontynuować");
    }

    @Test
    void csrfCookieIsIssuedBeforeLoginAndRequiredForIt() {
        var anonymous = mvc.get().uri("/api/auth/me").exchange();
        assertThat(anonymous.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anyMatch(cookie -> cookie.startsWith("XSRF-TOKEN="));

        var withoutToken =
                mvc.post()
                        .uri("/api/auth/login")
                        .param("email", ApiTest.ADMIN_EMAIL)
                        .param("password", ApiTest.ADMIN_PASSWORD)
                        .exchange();

        assertThat(withoutToken).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void logoutEndsTheSession() {
        var session = session(login(ApiTest.ADMIN_EMAIL, ApiTest.ADMIN_PASSWORD));

        assertThat(mvc.post().uri("/api/auth/logout").cookie(session).with(xsrfToken()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/auth/me").cookie(session))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult login(String email, String password) {
        return mvc.post()
                .uri("/api/auth/login")
                .with(xsrfToken())
                .param("email", email)
                .param("password", password)
                .exchange();
    }

    private static Cookie session(MvcTestResult login) {
        assertThat(login).hasStatus(HttpStatus.NO_CONTENT);
        return login.getResponse().getCookie("SESSION");
    }

    private void createAccount(long employeeId, String password) {
        jdbc.sql(
                        "INSERT INTO user_accounts (employee_id, password_hash, role) VALUES (?, ?,"
                                + " 'EMPLOYEE')")
                .params(employeeId, passwordEncoder.encode(password))
                .update();
    }
}
