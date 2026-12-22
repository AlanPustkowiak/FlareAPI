package com.stowa.FlareAPI.auth;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.uniqueEmail;
import static com.stowa.FlareAPI.ApiFixtures.xsrfToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.jayway.jsonpath.JsonPath;
import com.stowa.FlareAPI.ApiFixtures;
import com.stowa.FlareAPI.ApiTest;
import com.stowa.FlareAPI.role.Permission;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@ApiTest
class AccountControllerTests {

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;

    ApiFixtures api;
    int departmentId;

    @BeforeEach
    void setUp() {
        api = new ApiFixtures(mvc);
        departmentId = api.createDepartment();
    }

    @Test
    void createsEmployeeAccountWithMultipleRolesAndForcesPasswordChange() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(departmentId, email);
        var hrRoleId = roleId("HR");
        var managerRoleId = roleId("Menedżer");

        assertThat(
                        mvc.get()
                                .uri("/api/accounts/available-employees")
                                .param("query", email)
                                .with(accountsManager()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].id")
                .asArray()
                .containsExactly((int) employeeId);

        var created =
                sendAs(
                        accountsManager(),
                        mvc.post().uri("/api/accounts"),
                        """
                        {"employeeId": %d, "roleIds": [%d, %d], "temporaryPassword": "haslo-tymczasowe"}
                        """
                                .formatted(employeeId, hrRoleId, managerRoleId));

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(created).bodyJson().extractingPath("$.enabled").isEqualTo(true);
        assertThat(created).bodyJson().extractingPath("$.mustChangePassword").isEqualTo(true);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.roles[*].name")
                .asArray()
                .containsExactly("HR", "Menedżer");

        assertThat(
                        mvc.get()
                                .uri("/api/accounts/available-employees")
                                .param("query", email)
                                .with(accountsManager()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$")
                .asArray()
                .isEmpty();

        var session = session(login(email, "haslo-tymczasowe"));
        assertThat(mvc.get().uri("/api/employees").cookie(session)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/auth/me").cookie(session))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.roles")
                .asArray()
                .containsExactly("HR", "Menedżer");
    }

    @Test
    void rejectsDuplicateAccountAndUnsafeTemporaryPasswords() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(departmentId, email);
        var employeeRoleId = roleId("Pracownik");

        var emailInPassword =
                sendAs(
                        accountsManager(),
                        mvc.post().uri("/api/accounts"),
                        """
                        {"employeeId": %d, "roleIds": [%d], "temporaryPassword": "%s-extra"}
                        """
                                .formatted(employeeId, employeeRoleId, email.split("@")[0]));
        assertProblem(
                emailInPassword, HttpStatus.BAD_REQUEST, "Hasło nie może zawierać adresu email");

        assertThat(
                        sendAs(
                                accountsManager(),
                                mvc.post().uri("/api/accounts"),
                                """
                                {"employeeId": %d, "roleIds": [%d], "temporaryPassword": "bezpieczne-haslo"}
                                """
                                        .formatted(employeeId, employeeRoleId)))
                .hasStatus(HttpStatus.CREATED);

        var duplicate =
                sendAs(
                        accountsManager(),
                        mvc.post().uri("/api/accounts"),
                        """
                        {"employeeId": %d, "roleIds": [%d], "temporaryPassword": "inne-dobre-haslo"}
                        """
                                .formatted(employeeId, employeeRoleId));
        assertProblem(duplicate, HttpStatus.CONFLICT, "Ten pracownik ma już konto użytkownika");
    }

    @Test
    void listsFiltersAndPaginatesAccounts() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(departmentId, email);
        var hrRoleId = roleId("HR");
        var accountId = createAccount(employeeId, hrRoleId, "haslo-do-filtra");

        assertThat(
                        mvc.get()
                                .uri("/api/accounts")
                                .param("query", email.toUpperCase())
                                .param("enabled", "true")
                                .param("roleId", String.valueOf(hrRoleId))
                                .with(accountsManager()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content[*].id")
                .asArray()
                .containsExactly((int) accountId);

        assertThat(
                        mvc.get()
                                .uri("/api/accounts")
                                .param("query", email)
                                .param("enabled", "false")
                                .with(accountsManager()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content")
                .asArray()
                .isEmpty();
    }

    @Test
    void deactivatingAccountInvalidatesActiveSessionsAndBlocksLogin() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(departmentId, email);
        var employeeRoleId = roleId("Pracownik");
        var accountId = createAccount(employeeId, employeeRoleId, "haslo-aktywne-123");
        var userSession = session(login(email, "haslo-aktywne-123"));

        assertThat(
                        sendAs(
                                accountsManager(),
                                mvc.put().uri("/api/accounts/{id}", accountId),
                                """
                                {"roleIds": [%d], "enabled": false}
                                """
                                        .formatted(employeeRoleId)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.enabled")
                .isEqualTo(false);

        assertThat(mvc.get().uri("/api/auth/me").cookie(userSession))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertProblem(
                login(email, "haslo-aktywne-123"),
                HttpStatus.UNAUTHORIZED,
                "Konto jest nieaktywne. Skontaktuj się z administratorem");
    }

    @Test
    void preventsSelfDeactivationAndLastAdminLockout() {
        var adminAccountId =
                jdbc.sql("SELECT id FROM user_accounts WHERE email = ?")
                        .param(ApiTest.ADMIN_EMAIL)
                        .query(Long.class)
                        .single();
        var adminRoleId = roleId("Administrator");
        var employeeRoleId = roleId("Pracownik");

        var selfDeactivate =
                sendAs(
                        user(String.valueOf(adminAccountId))
                                .authorities(() -> Permission.ACCOUNTS_MANAGE.name()),
                        mvc.put().uri("/api/accounts/{id}", adminAccountId),
                        """
                        {"roleIds": [%d], "enabled": false}
                        """
                                .formatted(adminRoleId));
        assertProblem(selfDeactivate, HttpStatus.CONFLICT, "Nie można dezaktywować własnego konta");

        var stripLastAdminRole =
                sendAs(
                        accountsManager(),
                        mvc.put().uri("/api/accounts/{id}", adminAccountId),
                        """
                        {"roleIds": [%d], "enabled": true}
                        """
                                .formatted(employeeRoleId));
        assertProblem(
                stripLastAdminRole,
                HttpStatus.CONFLICT,
                "W systemie musi pozostać co najmniej jedno aktywne konto administratora");
    }

    @Test
    void passwordResetUnlocksAccountForcesChangeAndSignsOutSessions() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(departmentId, email);
        var employeeRoleId = roleId("Pracownik");
        var accountId = createAccount(employeeId, employeeRoleId, "stare-haslo-123");
        var activeSession = session(login(email, "stare-haslo-123"));
        for (var i = 0; i < AccountService.MAX_FAILED_ATTEMPTS; i++) {
            login(email, "zle-haslo");
        }
        assertThat(mvc.get().uri("/api/accounts/{id}", accountId).with(passwordResetter()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.locked")
                .isEqualTo(true);

        var reset =
                sendAs(
                        passwordResetter(),
                        mvc.put().uri("/api/accounts/{id}/password", accountId),
                        """
                        {"temporaryPassword": "nowe-haslo-od-admina"}
                        """);
        assertThat(reset).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/auth/me").cookie(activeSession))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/accounts/{id}", accountId).with(passwordResetter()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.locked")
                .isEqualTo(false);
        assertThat(login(email, "nowe-haslo-od-admina")).hasStatus(HttpStatus.NO_CONTENT);

        var selfReset =
                sendAs(
                        user(String.valueOf(accountId))
                                .authorities(() -> Permission.PASSWORDS_RESET.name()),
                        mvc.put().uri("/api/accounts/{id}/password", accountId),
                        """
                        {"temporaryPassword": "jeszcze-nowsze-haslo"}
                        """);
        assertProblem(
                selfReset, HttpStatus.CONFLICT, "Aby zmienić własne hasło, użyj opcji Zmień hasło");
    }

    @Test
    void enforcesSeparateAccountsManageAndPasswordsResetPermissions() {
        var email = uniqueEmail();
        var employeeId = api.createEmployee(departmentId, email);
        var employeeRoleId = roleId("Pracownik");
        var accountId = createAccount(employeeId, employeeRoleId, "haslo-uprawnienia");

        // User with only PASSWORDS_RESET can list accounts & roles, but cannot create/edit
        // accounts.
        assertThat(mvc.get().uri("/api/accounts").with(passwordResetter())).hasStatusOk();
        assertThat(mvc.get().uri("/api/roles").with(passwordResetter())).hasStatusOk();
        assertProblem(
                sendAs(
                        passwordResetter(),
                        mvc.put().uri("/api/accounts/{id}", accountId),
                        """
                        {"roleIds": [%d], "enabled": false}
                        """
                                .formatted(employeeRoleId)),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");

        // User with only ACCOUNTS_MANAGE cannot reset passwords.
        assertProblem(
                sendAs(
                        accountsManager(),
                        mvc.put().uri("/api/accounts/{id}/password", accountId),
                        """
                        {"temporaryPassword": "haslo-bez-uprawnien"}
                        """),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");

        // Regular user without either permission is blocked from /api/accounts.
        var regularUser = user("999").authorities(() -> Permission.EMPLOYEES_READ_ALL.name());
        assertProblem(
                mvc.get().uri("/api/accounts").with(regularUser).exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
    }

    private long createAccount(long employeeId, long roleId, String password) {
        var result =
                sendAs(
                        accountsManager(),
                        mvc.post().uri("/api/accounts"),
                        """
                        {"employeeId": %d, "roleIds": [%d], "temporaryPassword": "%s"}
                        """
                                .formatted(employeeId, roleId, password));
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return ((Number)
                        JsonPath.read(
                                new String(
                                        result.getResponse().getContentAsByteArray(),
                                        StandardCharsets.UTF_8),
                                "$.id"))
                .longValue();
    }

    private long roleId(String name) {
        return jdbc.sql("SELECT id FROM roles WHERE name = ?")
                .param(name)
                .query(Long.class)
                .single();
    }

    private static RequestPostProcessor accountsManager() {
        return user("9001").authorities(() -> Permission.ACCOUNTS_MANAGE.name());
    }

    private static RequestPostProcessor passwordResetter() {
        return user("9002").authorities(() -> Permission.PASSWORDS_RESET.name());
    }

    private MvcTestResult sendAs(
            RequestPostProcessor actor, MockMvcTester.MockMvcRequestBuilder request, String json) {
        return request.with(actor)
                .with(xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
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
}
