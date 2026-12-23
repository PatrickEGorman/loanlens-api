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

## Using the API

With the app running (`./mvnw spring-boot:run`), the API is at `http://localhost:8080/api/loan-applications`. Requests and responses are JSON.

| Method and path | What it does | Success |
| --- | --- | --- |
| `POST /api/loan-applications` | Create an application | `201 Created` |
| `GET /api/loan-applications/{id}` | Get one application | `200 OK` |
| `GET /api/loan-applications` | List applications, a page at a time | `200 OK` |
| `PATCH /api/loan-applications/{id}/status` | Change an application's status | `200 OK` |

The examples below use bash. Responses are shown formatted for reading; the API returns them on a single line. Pipe the output through `jq` if you have it installed.

> **Windows PowerShell:** `curl` there is an alias for `Invoke-WebRequest`, which takes different options. Run the examples in Git Bash, or type `curl.exe` and adjust the quoting for PowerShell.

### Create an application

```bash
curl -i -X POST http://localhost:8080/api/loan-applications \
  -H "Content-Type: application/json" \
  -d '{
        "applicantName": "Ada Lovelace",
        "applicantEmail": "ada@example.com",
        "amount": 25000.00,
        "termMonths": 60,
        "purpose": "HOME_IMPROVEMENT"
      }'
```

```http
HTTP/1.1 201
Location: http://localhost:8080/api/loan-applications/1
Content-Type: application/json

{
  "id": 1,
  "applicantName": "Ada Lovelace",
  "applicantEmail": "ada@example.com",
  "amount": 25000.00,
  "termMonths": 60,
  "purpose": "HOME_IMPROVEMENT",
  "status": "SUBMITTED",
  "allowedNextStatuses": ["UNDER_REVIEW", "WITHDRAWN"],
  "createdAt": "2026-12-23T09:30:45.224744Z",
  "updatedAt": "2026-12-23T09:30:45.224744Z",
  "version": 0
}
```

The fields:

| Field | Required | Rules |
| --- | --- | --- |
| `applicantName` | yes | Not blank, at most 200 characters |
| `applicantEmail` | yes | A valid email address, at most 320 characters |
| `amount` | yes | Greater than 0, at most 2 decimal places |
| `termMonths` | yes | Greater than 0 |
| `purpose` | no | One of `HOME_PURCHASE`, `HOME_IMPROVEMENT`, `REFINANCE`, `DEBT_CONSOLIDATION`, `AUTO`, `EDUCATION`, `MEDICAL`, `BUSINESS`, `PERSONAL`, `OTHER` |

New applications always start in status `SUBMITTED`. The response's `allowedNextStatuses` lists the statuses the application can move to next.

### Get an application

```bash
curl http://localhost:8080/api/loan-applications/1
```

The response has the same shape as the create response.

### List applications

```bash
curl "http://localhost:8080/api/loan-applications?status=UNDER_REVIEW&page=0&size=20"
```

```json
{
  "content": [
    {
      "id": 1,
      "applicantName": "Ada Lovelace",
      "status": "UNDER_REVIEW",
      ...
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

All query parameters are optional:

| Parameter | Default | Description |
| --- | --- | --- |
| `status` | all statuses | Only applications in this status |
| `page` | `0` | Page number, counting from 0 |
| `size` | `20` | Applications per page |
| `sort` | `createdAt,desc` | A field and direction, for example `sort=amount,desc`. Repeat the parameter to sort by more than one field. |

Quote the URL as in the example, so the shell doesn't treat `&` as a command separator.

### Change an application's status

```bash
curl -X PATCH http://localhost:8080/api/loan-applications/1/status \
  -H "Content-Type: application/json" \
  -d '{"status": "UNDER_REVIEW"}'
```

The response is the updated application, with the new `status`, `allowedNextStatuses` and `version`.

Applications can only move along these paths:

| From | Can move to |
| --- | --- |
| `SUBMITTED` | `UNDER_REVIEW`, `WITHDRAWN` |
| `UNDER_REVIEW` | `APPROVED`, `REJECTED`, `WITHDRAWN` |
| `APPROVED`, `REJECTED`, `WITHDRAWN` | nothing; these are final |

### Errors

Errors are returned as [problem details](https://www.rfc-editor.org/rfc/rfc9457) with content type `application/problem+json`. Each has a `title`, `status` and `detail`, plus extra fields depending on the error.

**400 Bad Request:** the request is invalid. When specific fields are wrong, `errors` lists each one:

```bash
curl -X POST http://localhost:8080/api/loan-applications \
  -H "Content-Type: application/json" \
  -d '{"applicantName": "", "applicantEmail": "not-an-email", "amount": -100, "termMonths": 60}'
```

```json
{
  "title": "Invalid request",
  "status": 400,
  "detail": "The request has invalid fields.",
  "errors": [
    { "field": "amount", "message": "must be greater than 0" },
    { "field": "applicantEmail", "message": "must be a well-formed email address" },
    { "field": "applicantName", "message": "must not be blank" }
  ]
}
```

Malformed JSON, or an unknown value such as `"status": "PENDING"`, also returns 400, without an `errors` list.

**404 Not Found:** no application has that ID.

```bash
curl http://localhost:8080/api/loan-applications/999999
```

```json
{
  "title": "Loan application not found",
  "status": 404,
  "detail": "Loan application 999999 not found",
  "applicationId": 999999
}
```

**409 Conflict:** the status change isn't allowed from the current status:

```bash
curl -X PATCH http://localhost:8080/api/loan-applications/1/status \
  -H "Content-Type: application/json" \
  -d '{"status": "SUBMITTED"}'
```

```json
{
  "title": "Invalid status transition",
  "status": 409,
  "detail": "A loan application in status UNDER_REVIEW cannot move to SUBMITTED.",
  "applicationId": 1,
  "currentStatus": "UNDER_REVIEW",
  "requestedStatus": "SUBMITTED",
  "allowedStatuses": ["APPROVED", "REJECTED", "WITHDRAWN"]
}
```

A 409 with the title `Concurrent modification` means another request changed the same application at the same moment. Get the application again to see its current status, then retry if the change still makes sense.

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
