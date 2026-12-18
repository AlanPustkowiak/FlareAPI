package com.stowa.FlareAPI;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.stowa.FlareAPI.employee.EmployeeStatus;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

public record ApiFixtures(MockMvcTester mvc) {

    public MvcTestResult send(MockMvcTester.MockMvcRequestBuilder request, String json) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    public int createDepartment() {
        return idOf(send(mvc.post().uri("/api/departments"), departmentJson(unique("Dział"))))
                .intValue();
    }

    public long createEmployee(int departmentId, String email) {
        return createEmployee(departmentId, email, EmployeeStatus.ACTIVE);
    }

    public long createEmployee(int departmentId, String email, EmployeeStatus status) {
        return createEmployee(employeeJson("Jan", "Kowalski", email, departmentId, status));
    }

    public long createEmployee(int departmentId, String firstName, String lastName) {
        return createEmployee(
                employeeJson(
                        firstName, lastName, uniqueEmail(), departmentId, EmployeeStatus.ACTIVE));
    }

    private long createEmployee(String json) {
        return idOf(send(mvc.post().uri("/api/employees"), json)).longValue();
    }

    public static String departmentJson(String name) {
        return """
        {"name": "%s", "description": null}
        """
                .formatted(name);
    }

    public static String employeeJson(String email, int departmentId) {
        return employeeJson("Jan", "Kowalski", email, departmentId, EmployeeStatus.ACTIVE);
    }

    private static String employeeJson(
            String firstName,
            String lastName,
            String email,
            int departmentId,
            EmployeeStatus status) {
        return """
        {"firstName": "%s", "lastName": "%s", "email": "%s", "phone": "", "jobTitle": "Tester",
         "dateOfBirth": null, "department": {"id": %d}, "workLocation": "", "hireDate": "2026-01-02",
         "status": "%s"}
        """
                .formatted(firstName, lastName, email, departmentId, status);
    }

    public static String uniqueEmail() {
        return unique("jan") + "@firma.pl";
    }

    public static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    public static void assertProblem(MvcTestResult result, HttpStatus status, String detail) {
        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo(detail);
    }

    private static Number idOf(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(
                new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                "$.id");
    }
}
