package com.stowa.FlareAPI.department;

import static com.stowa.FlareAPI.ApiFixtures.assertProblem;
import static com.stowa.FlareAPI.ApiFixtures.departmentJson;
import static com.stowa.FlareAPI.ApiFixtures.unique;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ApiTest
@WithMockUser(authorities = {"DEPARTMENTS_WRITE", "EMPLOYEES_WRITE"})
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
    void assignsAndClearsDepartmentHead() {
        var id = api.createDepartment();
        var headId = api.createEmployee(id, "Anna", "Kierownik");
        var name = unique("Rozwój");

        var updated =
                api.send(mvc.put().uri("/api/departments/{id}", id), departmentJson(name, headId));

        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.head.id").isEqualTo((int) headId);
        assertThat(updated).bodyJson().extractingPath("$.head.firstName").isEqualTo("Anna");
        assertThat(updated).bodyJson().extractingPath("$.head.lastName").isEqualTo("Kierownik");
        assertThat(mvc.get().uri("/api/departments"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.id == %d)].head.id".formatted(id))
                .asArray()
                .containsExactly((int) headId);

        var cleared =
                api.send(mvc.put().uri("/api/departments/{id}", id), departmentJson(name, null));
        assertThat(cleared).hasStatusOk().bodyJson().extractingPath("$.head").isNull();
    }

    @Test
    void unknownHeadReturnsNotFound() {
        var result =
                api.send(
                        mvc.post().uri("/api/departments"),
                        departmentJson(unique("HR"), Long.MAX_VALUE));

        assertProblem(result, HttpStatus.NOT_FOUND, "Nie znaleziono pracownika");
    }

    @Test
    void deletingHeadClearsDepartmentReference() {
        var deptId = api.createDepartment();
        var otherDeptId = api.createDepartment();
        var headId = api.createEmployee(otherDeptId, "Jan", "Dyrektor");
        api.send(
                mvc.put().uri("/api/departments/{id}", deptId),
                departmentJson(unique("Finanse"), headId));

        assertThat(mvc.delete().uri("/api/employees/{id}", headId).with(xsrfToken()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/departments/{id}", deptId))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.head")
                .isNull();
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

    @Test
    void requiresDepartmentsWriteForMutationsButAllowsReadsForAnyUser() {
        var id = api.createDepartment();
        var regularUser = user("42").authorities(() -> "EMPLOYEES_READ_ALL");

        assertThat(mvc.get().uri("/api/departments").with(regularUser)).hasStatusOk();
        assertThat(mvc.get().uri("/api/departments/{id}", id).with(regularUser)).hasStatusOk();
        assertProblem(
                mvc.post()
                        .uri("/api/departments")
                        .with(regularUser)
                        .with(xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentJson(unique("Bez uprawnień")))
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
        assertProblem(
                mvc.put()
                        .uri("/api/departments/{id}", id)
                        .with(regularUser)
                        .with(xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentJson(unique("Zmiana")))
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
        assertProblem(
                mvc.delete()
                        .uri("/api/departments/{id}", id)
                        .with(regularUser)
                        .with(xsrfToken())
                        .exchange(),
                HttpStatus.FORBIDDEN,
                "Brak uprawnień do wykonania tej operacji");
    }
}
