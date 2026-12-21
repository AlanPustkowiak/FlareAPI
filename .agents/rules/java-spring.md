# Java 27 + Spring Boot 4.2

## Java

- **Records** for DTOs, requests, responses and value objects. Mapping as a factory method on the record: `static EmployeeResponse from(Employee employee)`.
- Use modern syntax: `var` where the type is obvious, text blocks for JPQL/SQL, pattern matching (`instanceof`, `switch`), switch expressions, `Stream.toList()`, sealed types where they model a closed set.
- `Optional` only as a return type, never in fields or parameters. Collections are never `null`.
- `final` fields in beans. Classes immutable wherever possible.

## Spring

- Constructor injection: `final` fields + `@RequiredArgsConstructor` (or an explicit constructor). Never `@Autowired` on fields.
- Package by area (`employee/`, `department/`), not by layer.
- Controllers are thin: validation (`@Valid`), a call into the service, return the DTO directly. `ResponseEntity` only when headers or the status are dynamic. A fixed status goes through `@ResponseStatus(HttpStatus.CREATED)` / `NO_CONTENT`.
- REST: plural nouns (`/api/employees`), filtering through query params (`GET /api/employees?query=&status=`), not separate endpoints for every filter. `POST` → 201 + the created resource, `PUT` → 200, `DELETE` → 204.
- Services: business logic and transactions. `@Transactional(readOnly = true)` at class level, `@Transactional` on methods that write.
- No `@CrossOrigin` and no global CORS: the frontend calls the API through the same origin (dev proxy / reverse proxy).
- Configuration only through `application.properties` + environment variables / `.env`. No secrets in the repo.

## Errors (RFC 9457)

- The error format is `ProblemDetail` (`spring.mvc.problemdetails.enabled=true`). One `@RestControllerAdvice` in `common/`.
- "Not found": throw an exception that maps to 404 (e.g. `ErrorResponseException` / a dedicated exception + a handler). Don't return `null`.
- Never send `exception.getMessage()` from technical exceptions (SQL, Hibernate, NPE) to the client. Unexpected errors → 500 with a generic message, and the details go to the log.
- Unique key and foreign key violations (`DataIntegrityViolationException`) → 409 with a clear Polish message.
- Field validation errors → 400 with a list of fields and messages.

## Data (JPA + Flyway)

- The schema lives **only** in Flyway migrations (`db/migration/V<n>__<description>.sql`). Never edit a migration that has already been applied, only add a new one. Hibernate runs with `ddl-auto=validate`.
- Entities: `@Getter @Setter @NoArgsConstructor` from Lombok are allowed. **Never `@Data`** on entities (`equals`/`hashCode`/`toString` on relations cause loops and performance problems). Entities never leave the service, so controllers only see DTOs.
- `@ManyToOne(fetch = LAZY)`. Load what a query needs with `@EntityGraph` or `join fetch`. Watch out for N+1.
- Relations one way by default. Two-way only when there's a real use. Cascades only where it makes business sense (deleting a parent must not silently delete data).
- Database constraints (NOT NULL, UNIQUE, FK, CHECK) mirror the validation in DTOs: the database is the last line of defense.
- Queries: Spring Data derived methods. `@Query` (JPQL, text block) when the method name gets unreadable. Never filter `findAll()` in Java.
- Lists that can grow: `Pageable` / `Page`.

## Tests

- JUnit 5 + AssertJ. Spring Boot 4 test slices: `@WebMvcTest` with `MockMvcTester` for controllers, `@DataJpaTest` for non-trivial queries.
- The database in tests: Testcontainers (`postgres:18`) with `@ServiceConnection`, never H2 (different SQL dialect).
- Mocks: `@MockitoBean` (not the removed `@MockBean`).
- Test behavior visible from outside: HTTP status, response body, validation, data in the database.
