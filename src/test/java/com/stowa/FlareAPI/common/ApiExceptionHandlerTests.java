package com.stowa.FlareAPI.common;

import com.jayway.jsonpath.JsonPath;
import com.stowa.FlareAPI.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiExceptionHandlerTests {

    @Autowired
    MockMvcTester mvc;

    @Test
    void creatingEmployeeWithTakenEmailReturnsConflict() {
        var departmentId = createDepartment(unique("IT"));
        var email = unique("jan") + "@firma.pl";
        assertThat(postEmployee(email, departmentId)).hasStatus(HttpStatus.CREATED);

        var result = postEmployee(email, departmentId);

        assertProblem(result, HttpStatus.CONFLICT, "Pracownik z tym adresem email już istnieje");
        assertThat(result).bodyText().doesNotContainIgnoringCase("sql").doesNotContain("employees_email_key");
    }

    @Test
    void updatingEmployeeToTakenEmailReturnsConflict() {
        var departmentId = createDepartment(unique("HR"));
        var takenEmail = unique("anna") + "@firma.pl";
        assertThat(postEmployee(takenEmail, departmentId)).hasStatus(HttpStatus.CREATED);
        var employeeId = extractId(postEmployee(unique("ola") + "@firma.pl", departmentId));

        var result = mvc.put().uri("/api/employees/{id}", employeeId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(employeeJson(takenEmail, departmentId))
                .exchange();

        assertProblem(result, HttpStatus.CONFLICT, "Pracownik z tym adresem email już istnieje");
    }

    @Test
    void creatingDepartmentWithTakenNameReturnsConflict() {
        var name = unique("Sprzedaż");
        createDepartment(name);

        assertProblem(postDepartment(name), HttpStatus.CONFLICT, "Departament o tej nazwie już istnieje");
    }

    @Test
    void invalidEmployeeReturnsBadRequestWithFieldErrors() {
        var result = mvc.post().uri("/api/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"zly-email\"}")
                .exchange();

        assertProblem(result, HttpStatus.BAD_REQUEST, "Niepoprawne dane");
        assertThat(result).bodyJson().extractingPath("$.errors[?(@.field == 'email')].message")
                .asArray().containsExactly("Niepoprawny format adresu email");
        assertThat(result).bodyJson().extractingPath("$.errors[*].field")
                .asArray().contains("name", "jobTitle", "department");
    }

    @Test
    void missingEmployeeReturnsNotFound() {
        assertProblem(mvc.get().uri("/api/employees/{id}", Long.MAX_VALUE).exchange(),
                HttpStatus.NOT_FOUND, "Nie znaleziono pracownika");
    }

    private void assertProblem(MvcTestResult result, HttpStatus status, String detail) {
        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(status.value());
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo(detail);
    }

    private int createDepartment(String name) {
        return extractId(postDepartment(name));
    }

    private MvcTestResult postDepartment(String name) {
        return mvc.post().uri("/api/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"%s\"}".formatted(name))
                .exchange();
    }

    private MvcTestResult postEmployee(String email, int departmentId) {
        return mvc.post().uri("/api/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(employeeJson(email, departmentId))
                .exchange();
    }

    private static String employeeJson(String email, int departmentId) {
        return """
                {"name": "Jan Kowalski", "email": "%s", "jobTitle": "Tester", "department": {"id": %d}}
                """.formatted(email, departmentId);
    }

    private static int extractId(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), "$.id");
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }
}
