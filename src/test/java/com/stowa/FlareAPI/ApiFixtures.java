package com.stowa.FlareAPI;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public record ApiFixtures(MockMvcTester mvc) {

    public MvcTestResult send(MockMvcTester.MockMvcRequestBuilder request, String json) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    public int createDepartment() {
        return idOf(send(mvc.post().uri("/api/departments"), departmentJson(unique("Dział")))).intValue();
    }

    public long createEmployee(int departmentId, String email) {
        return createEmployee(departmentId, email, "ACTIVE");
    }

    public long createEmployee(int departmentId, String email, String status) {
        return idOf(send(mvc.post().uri("/api/employees"), employeeJson(email, departmentId, status))).longValue();
    }

    public static String departmentJson(String name) {
        return """
                {"name": "%s", "description": null}
                """.formatted(name);
    }

    public static String employeeJson(String email, int departmentId) {
        return employeeJson(email, departmentId, "ACTIVE");
    }

    private static String employeeJson(String email, int departmentId, String status) {
        return """
                {"name": "Jan Kowalski", "email": "%s", "phone": "", "jobTitle": "Tester", "dateOfBirth": null,
                 "department": {"id": %d}, "workLocation": "", "hireDate": "2026-01-02", "status": "%s"}
                """.formatted(email, departmentId, status);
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
        return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), "$.id");
    }
}
