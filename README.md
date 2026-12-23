# LoanLens API

Backend REST API for LoanLens, built with Spring Boot.

## Tech stack

- Java 25
- Spring Boot 4.2 (Web MVC, Data JPA, Validation, Actuator)
- PostgreSQL 17, run locally through Docker Compose
- Flyway for database migrations
- H2 in-memory database and console (included as a dependency)
- Maven, through the included wrapper

## Prerequisites

- JDK 25
- Docker with Docker Compose

You don't need to install Maven: use `./mvnw` (or `mvnw.cmd` on Windows).

## Getting started

```bash
./mvnw spring-boot:run
```

The project includes `spring-boot-docker-compose`, so when the app starts it also starts the Postgres container defined in [docker-compose.yml](docker-compose.yml) and waits for the container's health check to pass.

To run the database on its own:

```bash
docker compose up -d
```

By default the API listens on `http://localhost:8080`.

## Configuration

Database settings come from environment variables. Each has a default, and the same variables configure both the app and the Postgres container.

| Variable            | Default    | Description          |
| ------------------- | ---------- | -------------------- |
| `POSTGRES_DB`       | `loanlens` | Database name        |
| `POSTGRES_USER`     | `loanlens` | Database user        |
| `POSTGRES_PASSWORD` | `loanlens` | Database password    |
| `POSTGRES_PORT`     | `5432`     | Port on the host     |

The application config is in [src/main/resources/application.yaml](src/main/resources/application.yaml).

## Database migrations

Flyway runs migrations automatically when the app starts. Add new migrations to `src/main/resources/db/migration` with names like `V1__create_loans.sql`.

## Health check

Actuator exposes a health endpoint:

```
GET http://localhost:8080/actuator/health
```

## Running tests

```bash
./mvnw test
```

## Building

```bash
./mvnw clean package
java -jar target/loanlens-api-0.0.1-SNAPSHOT.jar
```
