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
import org.springframework.http.MediaType;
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
        assertThat(me)
                .bodyJson()
                .extractingPath("$.roles")
                .asArray()
                .containsExactly("Administrator");
        assertThat(me)
                .bodyJson()
                .extractingPath("$.permissions")
                .asArray()
                .contains("EMPLOYEES_READ_ALL", "ROLES_MANAGE", "PASSWORDS_RESET");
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
        assertThat(me).bodyJson().extractingPath("$.roles").asArray().containsExactly("Pracownik");
        assertThat(me).bodyJson().extractingPath("$.permissions").asArray().isEmpty();
    }

    @Test
    void userWithMultipleRolesGetsUnionOfPermissions() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(api.createDepartment(), email);
        var accountId = createAccount(employeeId, "haslo-multi", false, "HR");
        var customRoleId =
                jdbc.sql("INSERT INTO roles (name) VALUES (?) RETURNING id")
                        .param(ApiFixtures.unique("Resetter"))
                        .query(Long.class)
                        .single();
        jdbc.sql("INSERT INTO role_permissions (role_id, permission) VALUES (?, 'PASSWORDS_RESET')")
                .param(customRoleId)
                .update();
        jdbc.sql("INSERT INTO user_account_roles (user_account_id, role_id) VALUES (?, ?)")
                .params(accountId, customRoleId)
                .update();

        var me =
                mvc.get()
                        .uri("/api/auth/me")
                        .cookie(session(login(email, "haslo-multi")))
                        .exchange();

        assertThat(me).hasStatusOk();
        assertThat(me).bodyJson().extractingPath("$.roles").asArray().hasSize(2).contains("HR");
        assertThat(me)
                .bodyJson()
                .extractingPath("$.permissions")
                .asArray()
                .containsExactly(
                        "EMPLOYEES_READ_ALL",
                        "EMPLOYEES_WRITE",
                        "DEPARTMENTS_WRITE",
                        "PASSWORDS_RESET");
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

    @Test
    void temporaryPasswordOnlyAllowsChangingIt() {
        var email = uniqueEmail();
        createAccount(api.createEmployee(api.createDepartment(), email), "haslo-od-admina", true);
        var session = session(login(email, "haslo-od-admina"));

        assertThat(mvc.get().uri("/api/employees").cookie(session)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/auth/me").cookie(session))
                .bodyJson()
                .extractingPath("$.mustChangePassword")
                .isEqualTo(true);

        assertProblem(
                changePassword(session, null, "haslo-od-admina"),
                HttpStatus.BAD_REQUEST,
                "Nowe hasło musi się różnić od obecnego");
        assertThat(changePassword(session, null, "moje-nowe-haslo"))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/employees").cookie(session)).hasStatusOk();
        assertThat(mvc.get().uri("/api/auth/me").cookie(session))
                .bodyJson()
                .extractingPath("$.mustChangePassword")
                .isEqualTo(false);
        assertThat(login(email, "haslo-od-admina")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(login(email, "moje-nowe-haslo")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void changingPasswordSignsOutOtherSessions() {
        var email = uniqueEmail();
        createAccount(api.createEmployee(api.createDepartment(), email), "stare-haslo-jana");
        var laptop = session(login(email, "stare-haslo-jana"));
        var phone = session(login(email, "stare-haslo-jana"));

        assertThat(changePassword(laptop, "stare-haslo-jana", "nowe-haslo-jana"))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/auth/me").cookie(laptop)).hasStatusOk();
        assertThat(mvc.get().uri("/api/auth/me").cookie(phone)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void newPasswordMustBeSafe() {
        var email = uniqueEmail();
        createAccount(api.createEmployee(api.createDepartment(), email), "obecne-haslo");
        var session = session(login(email, "obecne-haslo"));

        assertProblem(
                changePassword(session, null, "moje-nowe-haslo"),
                HttpStatus.BAD_REQUEST,
                "Podaj obecne hasło");
        assertProblem(
                changePassword(session, "zle-haslo", "moje-nowe-haslo"),
                HttpStatus.BAD_REQUEST,
                "Obecne hasło jest nieprawidłowe");
        assertProblem(
                changePassword(session, "obecne-haslo", "obecne-haslo"),
                HttpStatus.BAD_REQUEST,
                "Nowe hasło musi się różnić od obecnego");
        assertProblem(
                changePassword(session, "obecne-haslo", email.split("@")[0].toUpperCase() + "1"),
                HttpStatus.BAD_REQUEST,
                "Hasło nie może zawierać adresu email");
        assertProblem(
                changePassword(session, "obecne-haslo", "żółć".repeat(10)),
                HttpStatus.BAD_REQUEST,
                "Hasło jest za długie");
        var tooShort = changePassword(session, "obecne-haslo", "krotkie");
        assertProblem(tooShort, HttpStatus.BAD_REQUEST, "Niepoprawne dane");
        assertThat(tooShort)
                .bodyJson()
                .extractingPath("$.errors[0].message")
                .isEqualTo("Nowe hasło musi mieć co najmniej 12 znaków");
        assertThat(login(email, "obecne-haslo")).hasStatus(HttpStatus.NO_CONTENT);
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

    private MvcTestResult changePassword(Cookie session, String current, String next) {
        var currentJson = current == null ? "null" : "\"" + current + "\"";
        return mvc.put()
                .uri("/api/auth/password")
                .cookie(session)
                .with(xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"currentPassword": %s, "newPassword": "%s"}
                        """
                                .formatted(currentJson, next))
                .exchange();
    }

    private long createAccount(long employeeId, String password) {
        return createAccount(employeeId, password, false, "Pracownik");
    }

    private long createAccount(long employeeId, String password, boolean mustChangePassword) {
        return createAccount(employeeId, password, mustChangePassword, "Pracownik");
    }

    private long createAccount(
            long employeeId, String password, boolean mustChangePassword, String... roleNames) {
        var accountId =
                jdbc.sql(
                                """
                                INSERT INTO user_accounts (employee_id, password_hash, must_change_password)
                                VALUES (?, ?, ?)
                                RETURNING id
                                """)
                        .params(employeeId, passwordEncoder.encode(password), mustChangePassword)
                        .query(Long.class)
                        .single();
        for (var roleName : roleNames) {
            jdbc.sql(
                            """
                            INSERT INTO user_account_roles (user_account_id, role_id)
                            SELECT ?, id FROM roles WHERE name = ?
                            """)
                    .params(accountId, roleName)
                    .update();
        }
        return accountId;
    }
}
