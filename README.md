<p align="center">
  <img src="https://raw.githubusercontent.com/AlanPustkowiak/Flare/master/src/assets/Logo.png" alt="Flare" width="120">
</p>

<h1 align="center">FlareAPI</h1>

<p align="center">
  The REST API of Flare, an internal HR/CRM system.
</p>

<p align="center">
  <img alt="Java 27" src="https://img.shields.io/badge/Java-27-ed8b00?logo=openjdk&logoColor=white">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-6db33f?logo=springboot&logoColor=white">
  <img alt="PostgreSQL 18" src="https://img.shields.io/badge/PostgreSQL-18-4169e1?logo=postgresql&logoColor=white">
  <img alt="Flyway" src="https://img.shields.io/badge/migrations-Flyway-cc0200?logo=flyway&logoColor=white">
  <img alt="Testcontainers" src="https://img.shields.io/badge/tested_with-Testcontainers-291a3f?logo=testcontainers&logoColor=white">
</p>

---

This is the **backend** of Flare. The Angular frontend lives in
[Flare](https://github.com/AlanPustkowiak/Flare).

## Features

- **Authentication:** login with email and password, session in an HttpOnly cookie stored in PostgreSQL (Spring Session JDBC), so a restart doesn't sign anyone out
- **Security:** CSRF protection via the `XSRF-TOKEN` cookie, account lockout for 15 minutes after 5 failed logins, roles `EMPLOYEE`, `MANAGER`, `HR`, `ADMIN`
- **First admin account** created at startup from environment variables
- **Employees:** search by name, email or job title, filters by status and department, sorting and pagination
- **Departments:** CRUD; a department that still has employees can't be deleted (409)
- **Errors** in the [`ProblemDetail`](https://www.rfc-editor.org/rfc/rfc9457) format (RFC 9457), with messages in Polish and no SQL ever leaking to the client
- **Database schema** owned by Flyway migrations; Hibernate only validates it

## Tech stack

| Area        | Choice                                                          |
| ----------- | --------------------------------------------------------------- |
| Runtime     | Java 27, Spring Boot 4.2 (Web MVC, Validation)                  |
| Persistence | Spring Data JPA, PostgreSQL 18, Flyway                          |
| Security    | Spring Security, Spring Session JDBC                            |
| Tests       | JUnit, `MockMvcTester`, Testcontainers (real PostgreSQL)        |
| Formatting  | Spotless (google-java-format, AOSP style), enforced in `verify` |

## Getting started

**Requirements:** JDK 27 and Docker.

```bash
cp .env.example .env          # set DB password and the first admin account
docker compose up -d          # PostgreSQL on localhost:5432
./mvnw spring-boot:run        # API on http://localhost:8080/api
```

Flyway creates the schema on the first start, and the admin account from `.env` is created if it
doesn't exist yet.

### Configuration

Settings are read from `.env` (see [`.env.example`](.env.example)) or from environment variables:

| Variable                                      | Default                    | Purpose                     |
| --------------------------------------------- | -------------------------- | --------------------------- |
| `DB_HOST`, `DB_PORT`                          | `localhost`, `5432`        | database address            |
| `DB_NAME`, `DB_USER`, `DB_PASSWORD`           | `flare`                    | database name and login     |
| `FLARE_ADMIN_EMAIL`, `FLARE_ADMIN_PASSWORD`   | none                       | first admin account         |

## Commands

| Command                  | What it does                                                      |
| ------------------------ | ----------------------------------------------------------------- |
| `./mvnw spring-boot:run` | run the API                                                       |
| `./mvnw test`            | tests (integration tests use Testcontainers, so Docker is needed) |
| `./mvnw verify`          | full build: formatting check + tests                              |
| `./mvnw spotless:apply`  | format the Java code                                              |

## API

Every endpoint except login requires a signed-in session. State-changing requests need the
`X-XSRF-TOKEN` header with the value of the `XSRF-TOKEN` cookie (Angular's `HttpClient` sends it
automatically).

| Method                | Path                    | Description                                                          |
| --------------------- | ----------------------- | -------------------------------------------------------------------- |
| `POST`                | `/api/auth/login`       | log in (form fields `email`, `password`), `204` on success           |
| `POST`                | `/api/auth/logout`      | log out, `204`                                                       |
| `GET`                 | `/api/auth/me`          | the signed-in user                                                   |
| `GET`                 | `/api/employees`        | search: `query`, `status`, `departmentId`, `page`, `size`, `sort`    |
| `GET` `PUT` `DELETE`  | `/api/employees/{id}`   | read, update, delete an employee                                     |
| `POST`                | `/api/employees`        | create an employee, `201`                                            |
| `GET`                 | `/api/departments`      | all departments                                                      |
| `GET` `PUT` `DELETE`  | `/api/departments/{id}` | read, update, delete a department (`409` while it has employees)     |
| `POST`                | `/api/departments`      | create a department, `201`                                           |

## Project structure

The code is organized by business area, not by layer:

```
src/main/java/com/stowa/FlareAPI/
  auth/          accounts, login, security configuration
  employee/      entity, repository, service, controller, request/response records
  department/    same layout as employee/
  common/        shared error handling (ProblemDetail)
src/main/resources/
  application.properties
  db/migration/  Flyway migrations V<n>__<description>.sql
```

## Roadmap

- [x] Backend cleanup: `ProblemDetail` errors, packages by area, pagination, first and last name split
- [x] Login, sessions, roles, first admin account
- [ ] Password change and admin password reset
- [ ] Org structure: managers, heads of department, permissions by role, audit log
- [ ] CRM: clients, contact persons, activity history
- [ ] Employee records: contracts, documents, medical exams and training
- [ ] Leave and absences: balances, requests, approvals, Polish public holidays
