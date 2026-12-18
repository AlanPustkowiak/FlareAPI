# FlareAPI: backend

The REST API for Flare, an internal HR/CRM system for the company. Java 27, Spring Boot 4.2, PostgreSQL 18, Flyway. The Angular frontend is in `../Flare`.

## Commands

| Command                    | What it does                                                    |
| -------------------------- | --------------------------------------------------------------- |
| `docker compose up -d`     | PostgreSQL on `localhost:5432` (credentials in `.env`)          |
| `./mvnw spring-boot:run`   | API at http://localhost:8080/api                                |
| `./mvnw test`              | tests (integration tests use Testcontainers, so Docker is needed) |
| `./mvnw verify`            | full build with tests                                           |
| `./mvnw spotless:apply`   | format Java code (google-java-format, AOSP style); `verify` fails on unformatted code |

Before finishing any task: run `./mvnw spotless:apply`, then `./mvnw verify` must pass with no errors and no new warnings.

## Structure

```
src/main/java/com/stowa/FlareAPI/
  <area>/                 e.g. employee/, department/: one package per business area
    <Area>.java           JPA entity
    <Area>Repository.java Spring Data repository
    <Area>Service.java    business logic and transactions
    <Area>Controller.java REST endpoints
    <Area>Request.java / <Area>Response.java   DTOs (records)
  common/                 shared configuration and error handling
src/main/resources/
  application.properties  configuration (values from .env / environment variables)
  db/migration/           Flyway migrations V<n>__<description>.sql
```

The current code is still organized by layer (`controller/`, `service/`…). New code goes in by area, and the existing code moves over when its area is touched.

## Rules

The detailed rules are in `.claude/rules/` and load automatically:

- `principles.md`: general principles (minimal code, quality, language)
- `java-spring.md`: Java 27 / Spring Boot 4 standards
- `code-review.md`: how to do code review

## Working with the frontend

Before changing `../Flare`, read `../Flare/.claude/CLAUDE.md` and `../Flare/.claude/rules/`. They don't load automatically from this repo. Change the API contract (endpoints, DTOs, status codes, error format) on both sides in a single step: the frontend TS types live in `../Flare/src/app/features/*/<area>.ts`.
