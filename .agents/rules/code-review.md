# Code review

Every review is equally thorough, regardless of the size of the change. We check both the **logic** and the **code itself**. The rules from `principles.md` and `java-spring.md` are review criteria: breaking them is a finding.

## Before the review

1. Read the whole diff and the context of the changed files (not only the changed lines).
2. Run `./mvnw verify`. Any error, failing test or new warning is a finding.
3. If the change touches the API contract, compare it with the frontend in `../Flare` (types in `src/app/features/*/<area>.ts`).
4. If the change includes a migration, check it against the entities and against data already in the database.

## Logic

- Correctness: does the code do what it should for every input? Edge cases: `null`, empty strings, empty lists, nonexistent IDs, dates and time zones.
- Errors: correct HTTP statuses (400/404/409/500), the `ProblemDetail` format, no leaks of technical details (SQL, stack traces, class names) to the client.
- Data: transactions in the right places, consistency after errors, concurrent modification, unique constraints, cascades that don't delete data unexpectedly.
- Migrations: does it run on a database with existing data? Can it be repeated? Has an existing migration been edited?
- Security: input validation, no SQL built from strings, no secrets in code and logs, sensitive data not in logs.
- Performance: N+1, `findAll()` + filtering in Java, missing indexes on columns used in queries, missing pagination.

## The code itself

- Can it be done with less code? Is there boilerplate, duplication, an unnecessary layer or interface, dead code, an unnecessary comment?
- Does it follow `java-spring.md` (records for DTOs, package by area, thin controllers, `ProblemDetail`, no `@Data` on entities)?
- Naming: precise, consistent with the rest of the project and with the frontend, no abbreviations.
- Tests: do new logic and every new endpoint have tests? Are they meaningful (behavior, not implementation)?

## Reporting results

- A list of findings sorted by severity: **błąd** (wrong behavior, security, data loss), **zasada** (breaks the project rules), **sugestia** (simplification or readability).
- Each finding: `file:line`, what is wrong, why, and a concrete fix (preferably code).
- At the end, one sentence of overall assessment. No praise for code that is merely correct.
