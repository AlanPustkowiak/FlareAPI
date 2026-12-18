package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.ApiFixtures;
import com.stowa.FlareAPI.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.employeeJson;
import static com.stowa.FlareAPI.ApiFixtures.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;

@ApiTest
class EmployeeControllerTests {

    @Autowired
    MockMvcTester mvc;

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
        var json = """
                {"id": null, "name": "Anna Nowak", "email": "%s", "phone": "", "jobTitle": "Księgowa",
                 "dateOfBirth": "1990-05-01", "department": {"id": %d, "name": "ignored", "description": null},
                 "workLocation": "Kraków", "hireDate": "2026-01-02", "status": "ON_LEAVE"}
                """.formatted(email, departmentId);

        var result = api.send(mvc.post().uri("/api/employees"), json);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(result).bodyJson().extractingPath("$.department.id").isEqualTo(departmentId);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("ON_LEAVE");
    }

    @Test
    void updateChangesEmployee() {
        var id = api.createEmployee(departmentId, uniqueEmail());
        var email = uniqueEmail();

        var result = api.send(mvc.put().uri("/api/employees/{id}", id), employeeJson(email, departmentId));

        assertThat(result).hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(mvc.get().uri("/api/employees/{id}", id)).bodyJson().extractingPath("$.email").isEqualTo(email);
    }

    @Test
    void deleteRemovesEmployee() {
        var id = api.createEmployee(departmentId, uniqueEmail());

        assertThat(mvc.delete().uri("/api/employees/{id}", id)).hasStatus(HttpStatus.NO_CONTENT).body().isEmpty();
        assertThat(mvc.get().uri("/api/employees/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchMatchesEmailFragment() {
        var email = uniqueEmail();
        api.createEmployee(departmentId, email);

        assertThat(mvc.get().uri("/api/employees/search").param("query", email.substring(0, 20).toUpperCase()))
                .hasStatusOk().bodyJson().extractingPath("$[*].email").asArray().containsExactly(email);
    }

    @Test
    void createWithTakenEmailReturnsConflict() {
        var email = uniqueEmail();
        api.createEmployee(departmentId, email);

        var result = api.send(mvc.post().uri("/api/employees"), employeeJson(email, departmentId));

        assertProblem(result, HttpStatus.CONFLICT, "Pracownik z tym adresem email już istnieje");
        assertThat(result).bodyText().doesNotContainIgnoringCase("sql").doesNotContain("employees_email_key");
    }

    @Test
    void updateToTakenEmailReturnsConflict() {
        var takenEmail = uniqueEmail();
        api.createEmployee(departmentId, takenEmail);
        var id = api.createEmployee(departmentId, uniqueEmail());

        var result = api.send(mvc.put().uri("/api/employees/{id}", id), employeeJson(takenEmail, departmentId));

        assertProblem(result, HttpStatus.CONFLICT, "Pracownik z tym adresem email już istnieje");
    }

    @Test
    void invalidEmployeeReturnsFieldErrors() {
        var result = api.send(mvc.post().uri("/api/employees"), "{\"email\": \"zly-email\"}");

        assertProblem(result, HttpStatus.BAD_REQUEST, "Niepoprawne dane");
        assertThat(result).bodyJson().extractingPath("$.errors[?(@.field == 'email')].message")
                .asArray().containsExactly("Niepoprawny format adresu email");
        assertThat(result).bodyJson().extractingPath("$.errors[*].field")
                .asArray().contains("name", "jobTitle", "department", "status");
    }

    @Test
    void unknownDepartmentReturnsNotFound() {
        var result = api.send(mvc.post().uri("/api/employees"), employeeJson(uniqueEmail(), Integer.MAX_VALUE));

        assertProblem(result, HttpStatus.NOT_FOUND, "Nie znaleziono departamentu");
    }

    @Test
    void missingEmployeeReturnsNotFound() {
        assertProblem(mvc.get().uri("/api/employees/{id}", Long.MAX_VALUE).exchange(),
                HttpStatus.NOT_FOUND, "Nie znaleziono pracownika");
    }
}
