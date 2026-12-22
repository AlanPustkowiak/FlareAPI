package com.stowa.FlareAPI.employee;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.employeeJson;
import static com.stowa.FlareAPI.ApiFixtures.uniqueEmail;
import static com.stowa.FlareAPI.ApiFixtures.xsrfToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.stowa.FlareAPI.ApiFixtures;
import com.stowa.FlareAPI.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ApiTest
@WithMockUser(authorities = {"EMPLOYEES_READ_ALL", "EMPLOYEES_WRITE"})
class EmployeeControllerTests {

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @Autowired PasswordEncoder passwordEncoder;

    ApiFixtures api;
    int departmentId;

    @BeforeEach
    void setUp() {
        api = new ApiFixtures(mvc);
        departmentId = api.createDepartment();
    }

    @Test
    void createReturnsEmployeeWithDepartment() {
        var email = uniqueEmail();
        var json =
                """
                {"id": null, "firstName": " Anna ", "lastName": "Nowak", "email": "%s", "phone": "", "jobTitle": "Księgowa",
                 "dateOfBirth": "1990-05-01", "department": {"id": %d, "name": "ignored", "description": null},
                 "workLocation": "Kraków", "hireDate": "2026-01-02", "status": "ON_LEAVE"}
                """
                        .formatted(email, departmentId);

        var result = api.send(mvc.post().uri("/api/employees"), json);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(result).bodyJson().extractingPath("$.firstName").isEqualTo("Anna");
        assertThat(result).bodyJson().extractingPath("$.lastName").isEqualTo("Nowak");
        assertThat(result).bodyJson().extractingPath("$.department.id").isEqualTo(departmentId);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("ON_LEAVE");
    }

    @Test
    void updateChangesEmployee() {
        var id = api.createEmployee(departmentId, uniqueEmail());
        var email = uniqueEmail();

        var result =
                api.send(
                        mvc.put().uri("/api/employees/{id}", id),
                        employeeJson(email, departmentId));

        assertThat(result).hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(mvc.get().uri("/api/employees/{id}", id))
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo(email);
    }

    @Test
    void deleteRemovesEmployee() {
        var id = api.createEmployee(departmentId, uniqueEmail());

        assertThat(mvc.delete().uri("/api/employees/{id}", id).with(xsrfToken()))
                .hasStatus(HttpStatus.NO_CONTENT)
                .body()
                .isEmpty();
        assertThat(mvc.get().uri("/api/employees/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void listFiltersByDepartmentStatusAndQuery() {
        var email = uniqueEmail();
        api.createEmployee(departmentId, email);
        api.createEmployee(departmentId, uniqueEmail());
        api.createEmployee(departmentId, uniqueEmail(), EmployeeStatus.ON_LEAVE);
        api.createEmployee(api.createDepartment(), uniqueEmail());

        assertThat(list("departmentId", departmentId))
                .bodyJson()
                .extractingPath("$.page.totalElements")
                .isEqualTo(3);
        assertThat(list("departmentId", departmentId, "status", "ON_LEAVE"))
                .bodyJson()
                .extractingPath("$.content[*].status")
                .asArray()
                .containsExactly("ON_LEAVE");
        assertThat(
                        list(
                                "departmentId",
                                departmentId,
                                "query",
                                email.substring(0, 20).toUpperCase()))
                .bodyJson()
                .extractingPath("$.content[*].email")
                .asArray()
                .containsExactly(email);
    }

    @Test
    void listIsSortedByLastNameByDefaultAndSearchesFullName() {
        api.createEmployee(departmentId, "Zofia", "Adamska");
        api.createEmployee(departmentId, "Adam", "Zieliński");
        api.createEmployee(departmentId, "Anna Maria", "Kowalska");

        assertThat(list("departmentId", departmentId))
                .bodyJson()
                .extractingPath("$.content[*].lastName")
                .asArray()
                .containsExactly("Adamska", "Kowalska", "Zieliński");
        assertThat(list("departmentId", departmentId, "query", "maria kow"))
                .bodyJson()
                .extractingPath("$.content[*].lastName")
                .asArray()
                .containsExactly("Kowalska");
        assertThat(list("departmentId", departmentId, "query", "kowalska anna"))
                .bodyJson()
                .extractingPath("$.content[*].lastName")
                .asArray()
                .containsExactly("Kowalska");
    }

    @Test
    void assignsChangesAndClearsManager() {
        var managerId = api.createEmployee(departmentId, "Anna", "Nowak");
        var created =
                api.send(
                        mvc.post().uri("/api/employees"),
                        employeeJson(uniqueEmail(), departmentId, managerId));

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.manager.id").isEqualTo((int) managerId);
        assertThat(created).bodyJson().extractingPath("$.manager.firstName").isEqualTo("Anna");
        assertThat(created).bodyJson().extractingPath("$.manager.lastName").isEqualTo("Nowak");
        assertThat(created).bodyJson().extractingPath("$.manager.jobTitle").isEqualTo("Tester");

        var employeeId = api.createEmployeeWithManager(departmentId, managerId);
        var cleared =
                api.send(
                        mvc.put().uri("/api/employees/{id}", employeeId),
                        employeeJson(uniqueEmail(), departmentId, null));

        assertThat(cleared).hasStatusOk();
        assertThat(cleared).bodyJson().extractingPath("$.manager").isNull();
    }

    @Test
    void rejectsSelfAsManager() {
        var id = api.createEmployee(departmentId, uniqueEmail());

        var result =
                api.send(
                        mvc.put().uri("/api/employees/{id}", id),
                        employeeJson(uniqueEmail(), departmentId, id));

        assertProblem(
                result, HttpStatus.BAD_REQUEST, "Pracownik nie może być swoim własnym przełożonym");
    }

    @Test
    void rejectsManagerCycle() {
        var ceo = api.createEmployee(departmentId, "Jan", "Prezes");
        var lead = api.createEmployeeWithManager(departmentId, ceo);
        var dev = api.createEmployeeWithManager(departmentId, lead);

        var result =
                api.send(
                        mvc.put().uri("/api/employees/{id}", ceo),
                        employeeJson(uniqueEmail(), departmentId, dev));

        assertProblem(
                result,
                HttpStatus.BAD_REQUEST,
                "Wybrany przełożony tworzy cykl w strukturze podległości");
    }

    @Test
    void unknownManagerReturnsNotFound() {
        var result =
                api.send(
                        mvc.post().uri("/api/employees"),
                        employeeJson(uniqueEmail(), departmentId, Long.MAX_VALUE));

        assertProblem(result, HttpStatus.NOT_FOUND, "Nie znaleziono pracownika");
    }

    @Test
    void deletingManagerClearsSubordinateReference() {
        var managerId = api.createEmployee(departmentId, "Anna", "Nowak");
        var subordinateId = api.createEmployeeWithManager(departmentId, managerId);

        assertThat(mvc.delete().uri("/api/employees/{id}", managerId).with(xsrfToken()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/employees/{id}", subordinateId))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.manager")
                .isNull();
    }

    @Test
    void listIsPaged() {
        for (var i = 0; i < 3; i++) {
            api.createEmployee(departmentId, uniqueEmail());
        }

        var firstPage = list("departmentId", departmentId, "size", 2);
        assertThat(firstPage)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content")
                .asArray()
                .hasSize(2);
        assertThat(firstPage).bodyJson().extractingPath("$.page.totalPages").isEqualTo(2);
        assertThat(list("departmentId", departmentId, "size", 2, "page", 1))
                .bodyJson()
                .extractingPath("$.content")
                .asArray()
                .hasSize(1);
    }

    @Test
    void listAcceptsSortByDepartmentName() {
        assertThat(list("sort", "department.name,desc")).hasStatusOk();
    }

    @Test
    void listWithUnknownSortPropertyReturnsBadRequest() {
        assertProblem(
                list("sort", "password"),
                HttpStatus.BAD_REQUEST,
                "Niepoprawny parametr sortowania");
    }

    @Test
    void createWithTakenEmailReturnsConflict() {
        var email = uniqueEmail();
        api.createEmployee(departmentId, email);

        var result = api.send(mvc.post().uri("/api/employees"), employeeJson(email, departmentId));

        assertProblem(result, HttpStatus.CONFLICT, "Pracownik z tym adresem email już istnieje");
        assertThat(result)
                .bodyText()
                .doesNotContainIgnoringCase("sql")
                .doesNotContain("employees_email_key");
    }

    @Test
    void updateToTakenEmailReturnsConflict() {
        var takenEmail = uniqueEmail();
        api.createEmployee(departmentId, takenEmail);
        var id = api.createEmployee(departmentId, uniqueEmail());

        var result =
                api.send(
                        mvc.put().uri("/api/employees/{id}", id),
                        employeeJson(takenEmail, departmentId));

        assertProblem(result, HttpStatus.CONFLICT, "Pracownik z tym adresem email już istnieje");
    }

    @Test
    void invalidEmployeeReturnsFieldErrors() {
        var result = api.send(mvc.post().uri("/api/employees"), "{\"email\": \"zly-email\"}");

        assertProblem(result, HttpStatus.BAD_REQUEST, "Niepoprawne dane");
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[?(@.field == 'email')].message")
                .asArray()
                .containsExactly("Niepoprawny format adresu email");
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .contains("firstName", "lastName", "jobTitle", "department", "status");
    }

    @Test
    void unknownDepartmentReturnsNotFound() {
        var result =
                api.send(
                        mvc.post().uri("/api/employees"),
                        employeeJson(uniqueEmail(), Integer.MAX_VALUE));

        assertProblem(result, HttpStatus.NOT_FOUND, "Nie znaleziono departamentu");
    }

    private MvcTestResult list(Object... params) {
        var request = mvc.get().uri("/api/employees");
        for (var i = 0; i < params.length; i += 2) {
            request.param((String) params[i], String.valueOf(params[i + 1]));
        }
        return request.exchange();
    }

    @Test
    void missingEmployeeReturnsNotFound() {
        assertProblem(
                mvc.get().uri("/api/employees/{id}", Long.MAX_VALUE).exchange(),
                HttpStatus.NOT_FOUND,
                "Nie znaleziono pracownika");
    }

    @Test
    void requiresEmployeesWriteForMutations() {
        var id = api.createEmployee(departmentId, uniqueEmail());
        var reader = user("42").authorities(() -> "EMPLOYEES_READ_ALL");

        assertThat(mvc.get().uri("/api/employees").with(reader)).hasStatusOk();
        assertThat(mvc.get().uri("/api/employees/{id}", id).with(reader)).hasStatusOk();
        assertProblem(
                mvc.post()
                        .uri("/api/employees")
                        .with(reader)
                        .with(xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(employeeJson(uniqueEmail(), departmentId))
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
        assertProblem(
                mvc.put()
                        .uri("/api/employees/{id}", id)
                        .with(reader)
                        .with(xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(employeeJson(uniqueEmail(), departmentId))
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
        assertProblem(
                mvc.delete()
                        .uri("/api/employees/{id}", id)
                        .with(reader)
                        .with(xsrfToken())
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
    }

    @Test
    void restrictsEmployeeReadsToSelfAndSubordinateTreeWithoutReadAll() {
        var managerId = api.createEmployee(departmentId, "Anna", "Kierownik");
        var directSubordinateId = api.createEmployeeWithManager(departmentId, managerId);
        var indirectSubordinateId =
                api.createEmployeeWithManager(departmentId, directSubordinateId);
        var peerId = api.createEmployee(departmentId, "Piotr", "Obcy");

        var managerAccountId = createEmployeeAccount(managerId);
        var leafAccountId = createEmployeeAccount(indirectSubordinateId);

        var managerUser = user(String.valueOf(managerAccountId)).authorities();
        var managerList =
                mvc.get()
                        .uri("/api/employees")
                        .param("departmentId", String.valueOf(departmentId))
                        .with(managerUser)
                        .exchange();
        assertThat(managerList)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content[*].id")
                .asArray()
                .containsExactlyInAnyOrder(
                        (int) managerId, (int) directSubordinateId, (int) indirectSubordinateId);
        assertThat(mvc.get().uri("/api/employees/{id}", managerId).with(managerUser)).hasStatusOk();
        assertThat(mvc.get().uri("/api/employees/{id}", directSubordinateId).with(managerUser))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/employees/{id}", indirectSubordinateId).with(managerUser))
                .hasStatusOk();
        assertProblem(
                mvc.get().uri("/api/employees/{id}", peerId).with(managerUser).exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");

        var leafUser = user(String.valueOf(leafAccountId)).authorities();
        var leafList =
                mvc.get()
                        .uri("/api/employees")
                        .param("departmentId", String.valueOf(departmentId))
                        .with(leafUser)
                        .exchange();
        assertThat(leafList)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content[*].id")
                .asArray()
                .containsExactly((int) indirectSubordinateId);
        assertThat(mvc.get().uri("/api/employees/{id}", indirectSubordinateId).with(leafUser))
                .hasStatusOk();
        assertProblem(
                mvc.get().uri("/api/employees/{id}", managerId).with(leafUser).exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
    }

    private long createEmployeeAccount(long employeeId) {
        return jdbc.sql(
                        """
                        INSERT INTO user_accounts (employee_id, password_hash)
                        VALUES (?, ?)
                        RETURNING id
                        """)
                .params(employeeId, passwordEncoder.encode("haslo-testowe-123"))
                .query(Long.class)
                .single();
    }
}
