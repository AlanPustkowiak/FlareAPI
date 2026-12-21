# General principles

## As little code as possible, no boilerplate

- Write the smallest amount of code that solves the problem clearly and correctly. Fewer lines mean fewer bugs and less to maintain.
- Use what Java, Spring and Spring Data already provide before writing your own code (derived queries, Bean Validation, `ProblemDetail`, configuration through `application.properties`).
- No "just in case" layers: no interface with one implementation (`EmployeeService` + `EmployeeServiceImpl`), no hand-written mappers when a record with a factory method is enough, no generic base classes.
- No duplication of what the framework does: no repository methods that `JpaRepository` already has, no manual null checks where validation does the job, no `ResponseEntity` when the status is fixed.
- No dead code: unused imports, methods, classes, exceptions, commented-out code.

## Comments

- By default, none. The code explains itself through names and structure.
- A comment only explains **why** when it isn't obvious (a business requirement, a workaround, a deliberate non-standard choice).
- No JavaDoc on obvious methods, no comments that restate the code, no TODOs without a ticket.

## Quality

- Always follow current best practices and the official recommendations of the newest Java and Spring versions. When something has a newer, recommended API, use it.
- Never hide errors: no empty `catch`, no swallowed exceptions, no `catch (Exception e)` without a reason.
- Every change leaves the code at least as clean as it was, but without unrelated refactors mixed into the same change.
- Tests for business logic and for every endpoint (status, response body, validation).

## Language

- Code, identifiers, commits and docs in the repo: English.
- Messages returned to the user (validation, errors): Polish, consistent terminology with the frontend ("Departament", "Pracownik").
