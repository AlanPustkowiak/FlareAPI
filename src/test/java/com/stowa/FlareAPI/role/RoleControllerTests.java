package com.stowa.FlareAPI.role;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.unique;
import static com.stowa.FlareAPI.ApiFixtures.uniqueEmail;
import static com.stowa.FlareAPI.ApiFixtures.xsrfToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.jayway.jsonpath.JsonPath;
import com.stowa.FlareAPI.ApiFixtures;
import com.stowa.FlareAPI.ApiTest;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@ApiTest
class RoleControllerTests {

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @Autowired PasswordEncoder passwordEncoder;

    ApiFixtures api;

    @BeforeEach
    void setUp() {
        api = new ApiFixtures(mvc);
    }

    @Test
    void listsPermissionsCatalog() {
        var result = mvc.get().uri("/api/permissions").with(rolesManager()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result)
                .bodyJson()
                .extractingPath("$[*].code")
                .asArray()
                .containsExactly(
                        "EMPLOYEES_READ_ALL",
                        "EMPLOYEES_WRITE",
                        "DEPARTMENTS_WRITE",
                        "ACCOUNTS_MANAGE",
                        "PASSWORDS_RESET",
                        "ROLES_MANAGE");
        assertThat(result).bodyJson().extractingPath("$[0].group").isEqualTo("HR");
        assertThat(result).bodyJson().extractingPath("$[0].label").asString().isNotBlank();
        assertThat(result).bodyJson().extractingPath("$[0].description").asString().isNotBlank();
    }

    @Test
    void listsSeededRolesWithSystemAdminFirst() {
        var result = mvc.get().uri("/api/roles").with(rolesManager()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$[0].name").isEqualTo("Administrator");
        assertThat(result).bodyJson().extractingPath("$[0].systemAdmin").isEqualTo(true);
        assertThat(result)
                .bodyJson()
                .extractingPath("$[0].permissions")
                .asArray()
                .hasSize(Permission.values().length);
        assertThat(result).bodyJson().extractingPath("$[0].accountCount").isEqualTo(1);
        assertThat(result)
                .bodyJson()
                .extractingPath("$[*].name")
                .asArray()
                .contains("Administrator", "HR", "Menedżer", "Pracownik");
    }

    @Test
    void createsUpdatesAndDeletesCustomRole() {
        var name = unique("Rekruter");
        var created =
                sendAsManager(
                        mvc.post().uri("/api/roles"),
                        """
                        {"name": "  %s  ", "description": "  Obsługa rekrutacji  ", "permissions": ["EMPLOYEES_READ_ALL"]}
                        """
                                .formatted(name));

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.name").isEqualTo(name);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.description")
                .isEqualTo("Obsługa rekrutacji");
        assertThat(created).bodyJson().extractingPath("$.systemAdmin").isEqualTo(false);
        assertThat(created).bodyJson().extractingPath("$.accountCount").isEqualTo(0);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.permissions")
                .asArray()
                .containsExactly("EMPLOYEES_READ_ALL");
        var id = idOf(created);

        var updatedName = unique("Rekruter Senior");
        var updated =
                sendAsManager(
                        mvc.put().uri("/api/roles/{id}", id),
                        """
                        {"name": "%s", "description": "   ", "permissions": ["EMPLOYEES_READ_ALL", "EMPLOYEES_WRITE"]}
                        """
                                .formatted(updatedName));

        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.name").isEqualTo(updatedName);
        assertThat(updated).bodyJson().extractingPath("$.description").isNull();
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.permissions")
                .asArray()
                .containsExactly("EMPLOYEES_READ_ALL", "EMPLOYEES_WRITE");

        assertThat(mvc.delete().uri("/api/roles/{id}", id).with(rolesManager()).with(xsrfToken()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertProblem(
                mvc.get().uri("/api/roles/{id}", id).with(rolesManager()).exchange(),
                HttpStatus.NOT_FOUND,
                "Nie znaleziono roli");
    }

    @Test
    void rejectsDuplicateRoleNameIgnoringCase() {
        var name = unique("Księgowość");
        assertThat(
                        sendAsManager(
                                mvc.post().uri("/api/roles"),
                                """
                                {"name": "%s", "description": null, "permissions": []}
                                """
                                        .formatted(name)))
                .hasStatus(HttpStatus.CREATED);

        var duplicate =
                sendAsManager(
                        mvc.post().uri("/api/roles"),
                        """
                        {"name": " %s ", "description": null, "permissions": []}
                        """
                                .formatted(name.toUpperCase()));

        assertProblem(duplicate, HttpStatus.CONFLICT, "Rola o tej nazwie już istnieje");
    }

    @Test
    void validatesRoleRequest() {
        var invalid =
                sendAsManager(
                        mvc.post().uri("/api/roles"),
                        """
                        {"name": "   ", "description": null, "permissions": null}
                        """);

        assertProblem(invalid, HttpStatus.BAD_REQUEST, "Niepoprawne dane");
        assertThat(invalid)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .containsExactlyInAnyOrder("name", "permissions");
    }

    @Test
    void protectsSystemAdminRoleFromModificationAndDeletion() {
        var adminRoleId =
                jdbc.sql("SELECT id FROM roles WHERE system_admin = TRUE")
                        .query(Long.class)
                        .single();

        var update =
                sendAsManager(
                        mvc.put().uri("/api/roles/{id}", adminRoleId),
                        """
                        {"name": "Inna", "description": null, "permissions": []}
                        """);
        assertProblem(
                update,
                HttpStatus.CONFLICT,
                "Nie można modyfikować roli systemowej administratora");

        var delete =
                mvc.delete()
                        .uri("/api/roles/{id}", adminRoleId)
                        .with(rolesManager())
                        .with(xsrfToken())
                        .exchange();
        assertProblem(
                delete, HttpStatus.CONFLICT, "Nie można usunąć roli systemowej administratora");
    }

    @Test
    void blocksDeletingRoleAssignedToAnAccount() {
        var roleName = unique("Audytor");
        var roleId =
                idOf(
                        sendAsManager(
                                mvc.post().uri("/api/roles"),
                                """
                                {"name": "%s", "description": null, "permissions": ["EMPLOYEES_READ_ALL"]}
                                """
                                        .formatted(roleName)));
        var employeeId = api.createEmployee(api.createDepartment(), uniqueEmail());
        var accountId =
                jdbc.sql(
                                """
                                INSERT INTO user_accounts (employee_id, password_hash)
                                VALUES (?, ?)
                                RETURNING id
                                """)
                        .params(employeeId, passwordEncoder.encode("tajne-haslo-123"))
                        .query(Long.class)
                        .single();
        jdbc.sql("INSERT INTO user_account_roles (user_account_id, role_id) VALUES (?, ?)")
                .params(accountId, roleId)
                .update();

        var delete =
                mvc.delete()
                        .uri("/api/roles/{id}", roleId)
                        .with(rolesManager())
                        .with(xsrfToken())
                        .exchange();

        assertProblem(
                delete,
                HttpStatus.CONFLICT,
                "Nie można usunąć roli przypisanej do kont użytkowników");
    }

    @Test
    void requiresRolesManagePermission() {
        var regularUser = user("42").authorities(() -> "EMPLOYEES_READ_ALL");

        assertProblem(
                mvc.get().uri("/api/roles").with(regularUser).exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
        assertProblem(
                mvc.get().uri("/api/permissions").with(regularUser).exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
        assertProblem(
                mvc.post()
                        .uri("/api/roles")
                        .with(regularUser)
                        .with(xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {"name": "Test", "description": null, "permissions": []}
                                """)
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
    }

    @Test
    void revokingPermissionInvalidatesAffectedUserSessions() {
        var roleName = unique("Wsparcie");
        var roleId =
                idOf(
                        sendAsManager(
                                mvc.post().uri("/api/roles"),
                                """
                                {"name": "%s", "description": null, "permissions": ["EMPLOYEES_READ_ALL"]}
                                """
                                        .formatted(roleName)));
        var email = uniqueEmail();
        var employeeId = api.createEmployee(api.createDepartment(), email);
        var accountId =
                jdbc.sql(
                                """
                                INSERT INTO user_accounts (employee_id, password_hash)
                                VALUES (?, ?)
                                RETURNING id
                                """)
                        .params(employeeId, passwordEncoder.encode("haslo-wsparcia"))
                        .query(Long.class)
                        .single();
        jdbc.sql("INSERT INTO user_account_roles (user_account_id, role_id) VALUES (?, ?)")
                .params(accountId, roleId)
                .update();
        var userSession = login(email, "haslo-wsparcia");

        // Adding a permission keeps the active session alive.
        assertThat(
                        sendAsManager(
                                mvc.put().uri("/api/roles/{id}", roleId),
                                """
                                {"name": "%s", "description": null, "permissions": ["EMPLOYEES_READ_ALL", "DEPARTMENTS_WRITE"]}
                                """
                                        .formatted(roleName)))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/auth/me").cookie(userSession)).hasStatusOk();

        // Removing a permission signs out the affected non-admin session immediately.
        assertThat(
                        sendAsManager(
                                mvc.put().uri("/api/roles/{id}", roleId),
                                """
                                {"name": "%s", "description": null, "permissions": ["EMPLOYEES_READ_ALL"]}
                                """
                                        .formatted(roleName)))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/auth/me").cookie(userSession))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private static RequestPostProcessor rolesManager() {
        return user("1").authorities(() -> Permission.ROLES_MANAGE.name());
    }

    private MvcTestResult sendAsManager(MockMvcTester.MockMvcRequestBuilder request, String json) {
        return request.with(rolesManager())
                .with(xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private Cookie login(String email, String password) {
        var result =
                mvc.post()
                        .uri("/api/auth/login")
                        .with(xsrfToken())
                        .param("email", email)
                        .param("password", password)
                        .exchange();
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        return result.getResponse().getCookie("SESSION");
    }

    private static long idOf(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return ((Number)
                        JsonPath.read(
                                new String(
                                        result.getResponse().getContentAsByteArray(),
                                        StandardCharsets.UTF_8),
                                "$.id"))
                .longValue();
    }
}
