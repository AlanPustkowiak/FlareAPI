package com.stowa.FlareAPI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.jayway.jsonpath.JsonPath;
import com.stowa.FlareAPI.employee.EmployeeStatus;
import com.stowa.FlareAPI.role.Permission;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public record ApiFixtures(MockMvcTester mvc) {

    /** Sends JSON as a fully-authorized test user with a CSRF token, so fixtures work anywhere. */
    public MvcTestResult send(MockMvcTester.MockMvcRequestBuilder request, String json) {
        return request.with(allPermissions())
                .with(xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    public static RequestPostProcessor allPermissions() {
        var authorities =
                Arrays.stream(Permission.values())
                        .map(permission -> new SimpleGrantedAuthority(permission.name()))
                        .toList();
        return user("test").authorities(authorities);
    }

    /**
     * Sends the CSRF token the way Angular does: the same value in the XSRF-TOKEN cookie and the
     * X-XSRF-TOKEN header. Unlike spring-security-test's csrf(), this keeps the real token
     * repository in place for the rest of the test context.
     */
    public static RequestPostProcessor xsrfToken() {
        return request -> {
            var cookies = new ArrayList<Cookie>();
            if (request.getCookies() != null) {
                cookies.addAll(List.of(request.getCookies()));
            }
            cookies.add(new Cookie("XSRF-TOKEN", "test-token"));
            request.setCookies(cookies.toArray(Cookie[]::new));
            request.addHeader("X-XSRF-TOKEN", "test-token");
            return request;
        };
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

    public long createEmployeeWithManager(int departmentId, Long managerId) {
        return createEmployee(employeeJson(uniqueEmail(), departmentId, managerId));
    }

    private long createEmployee(String json) {
        return idOf(send(mvc.post().uri("/api/employees"), json)).longValue();
    }

    public static String departmentJson(String name) {
        return departmentJson(name, null);
    }

    public static String departmentJson(String name, Long headId) {
        var head =
                headId == null
                        ? "null"
                        : """
                        {"id": %d}\
                        """
                                .formatted(headId);
        return """
        {"name": "%s", "description": null, "head": %s}
        """
                .formatted(name, head);
    }

    public static String employeeJson(String email, int departmentId) {
        return employeeJson(email, departmentId, null);
    }

    public static String employeeJson(String email, int departmentId, Long managerId) {
        return employeeJson(
                "Jan", "Kowalski", email, departmentId, EmployeeStatus.ACTIVE, managerId);
    }

    private static String employeeJson(
            String firstName,
            String lastName,
            String email,
            int departmentId,
            EmployeeStatus status) {
        return employeeJson(firstName, lastName, email, departmentId, status, null);
    }

    private static String employeeJson(
            String firstName,
            String lastName,
            String email,
            int departmentId,
            EmployeeStatus status,
            Long managerId) {
        var manager =
                managerId == null
                        ? "null"
                        : """
                        {"id": %d}\
                        """
                                .formatted(managerId);
        return """
        {"firstName": "%s", "lastName": "%s", "email": "%s", "phone": "", "jobTitle": "Tester",
         "dateOfBirth": null, "department": {"id": %d}, "manager": %s, "workLocation": "",
         "hireDate": "2026-01-02", "status": "%s"}
        """
                .formatted(firstName, lastName, email, departmentId, manager, status);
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
