package com.stowa.FlareAPI.department;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.departmentJson;
import static com.stowa.FlareAPI.ApiFixtures.unique;
import static com.stowa.FlareAPI.ApiFixtures.uniqueEmail;
import static com.stowa.FlareAPI.ApiFixtures.xsrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.stowa.FlareAPI.ApiFixtures;
import com.stowa.FlareAPI.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ApiTest
@WithMockUser
class DepartmentControllerTests {

    @Autowired MockMvcTester mvc;

    ApiFixtures api;

    @BeforeEach
    void setUp() {
        api = new ApiFixtures(mvc);
    }

    @Test
    void updateChangesDepartment() {
        var id = api.createDepartment();
        var name = unique("Marketing");

        var result = api.send(mvc.put().uri("/api/departments/{id}", id), departmentJson(name));

        assertThat(result).hasStatusOk().bodyJson().extractingPath("$.name").isEqualTo(name);
    }

    @Test
    void updateWithBlankNameReturnsBadRequest() {
        var id = api.createDepartment();

        var result = api.send(mvc.put().uri("/api/departments/{id}", id), departmentJson(" "));

        assertProblem(result, HttpStatus.BAD_REQUEST, "Niepoprawne dane");
    }

    @Test
    void createWithTakenNameReturnsConflict() {
        var name = unique("Sprzedaż");
        api.send(mvc.post().uri("/api/departments"), departmentJson(name));

        var result = api.send(mvc.post().uri("/api/departments"), departmentJson(name));

        assertProblem(result, HttpStatus.CONFLICT, "Departament o tej nazwie już istnieje");
    }

    @Test
    void deleteRemovesEmptyDepartment() {
        var id = api.createDepartment();

        assertThat(mvc.delete().uri("/api/departments/{id}", id).with(xsrfToken()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/departments/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteWithEmployeesReturnsConflictAndKeepsEmployees() {
        var id = api.createDepartment();
        var employeeId = api.createEmployee(id, uniqueEmail());

        var result = mvc.delete().uri("/api/departments/{id}", id).with(xsrfToken()).exchange();

        assertProblem(
                result,
                HttpStatus.CONFLICT,
                "Nie można usunąć departamentu, w którym są pracownicy");
        assertThat(mvc.get().uri("/api/employees/{id}", employeeId)).hasStatusOk();
    }
}
