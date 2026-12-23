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

Migrations live in `src/main/resources/db/migration`. Flyway applies any pending ones automatically when the app starts, so there is no separate command to run.

### Running migrations

Start the app:

```bash
./mvnw spring-boot:run
```

This starts the Postgres container if it isn't running, then applies every migration that hasn't been applied yet. The startup log shows lines like `Migrating schema "public" to version "1 - init"`, or `Schema "public" is up to date` if there was nothing to do.

To see which migrations have been applied:

```bash
docker exec -it loanlens-postgres psql -U loanlens -d loanlens \
  -c "SELECT version, description, success, installed_on FROM flyway_schema_history ORDER BY installed_rank;"
```

### Adding a migration

1. Create a file in `src/main/resources/db/migration` named `V<next number>__<description>.sql`, for example `V2__add_credit_score.sql`. Use two underscores between the version and the description.
2. Restart the app, and Flyway applies it.

Never edit a migration after it has been applied. Flyway stores a checksum of each applied file and refuses to start if one changes. Make the change in a new migration instead.

### Starting over locally

To wipe the local database and re-run every migration from scratch, remove the Docker volume, then start the app again:

```bash
docker compose down -v
./mvnw spring-boot:run
```

This deletes all local data.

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
