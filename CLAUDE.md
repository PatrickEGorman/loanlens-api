# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

LoanLens API: a Spring Boot 4.2 REST backend on Java 25, with PostgreSQL 17 and Flyway migrations. It is at an early stage: so far there is only the application class and the initial schema (`loan_application` table). Base package is `com.loanlens.loanlens_api` (with an underscore).

## Commands

Use the Maven wrapper (`./mvnw` in bash, `mvnw.cmd` in PowerShell/cmd). No global Maven is needed.

```bash
./mvnw spring-boot:run                     # run the app on :8080; also starts the Postgres container
./mvnw test                                # all tests
./mvnw test -Dtest=LoanlensApiApplicationTests                # one test class
./mvnw test -Dtest=LoanlensApiApplicationTests#contextLoads   # one test method
./mvnw clean package                       # build target/loanlens-api-0.0.1-SNAPSHOT.jar
docker compose up -d                       # Postgres only (container: loanlens-postgres)
docker compose down -v                     # wipe the local DB volume; migrations re-run on next start
```

No linter or formatter is configured.

Health check: `GET http://localhost:8080/actuator/health`.

## Database and configuration

- `spring-boot-docker-compose` starts the `postgres` service from `docker-compose.yml` when the app starts, and waits for its health check. It does **not** do this during tests (Spring Boot skips Docker Compose in tests by default), so `@SpringBootTest` tests need Postgres already running (`docker compose up -d`).
- `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` and `POSTGRES_PORT` (all defaulting to `loanlens` / port `5432`) configure both the container and the datasource in `src/main/resources/application.yaml`. Keep the two files in step.
- H2 and the H2 console are on the classpath, but the datasource URL is set explicitly to Postgres, so H2 is not used unless a profile or test overrides the datasource.

## Migrations (Flyway)

- The schema is owned by Flyway, not Hibernate. Migrations are in `src/main/resources/db/migration` and are applied automatically on startup.
- Name new files `V<next number>__<description>.sql` (two underscores).
- Never edit a migration that has been applied: Flyway checksums each one and refuses to start if one changes. Add a new migration instead.
- The schema enforces rules with CHECK constraints (for example positive `amount` and `term_months`, and `status` limited to `SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `WITHDRAWN`). JPA entities and validation annotations should match them. Map `status` as an enum stored as a string (`@Enumerated(EnumType.STRING)`). The ID columns are `GENERATED ALWAYS AS IDENTITY`, so use `GenerationType.IDENTITY`.
