
# UserService

UserService is a Spring Boot microservice for user registration, login, logout, token management, OAuth2 authorization, and service discovery.

## Features

- User signup and login
- Random 128-character session tokens with 30-day expiry
- BCrypt password handling
- Spring Security OAuth2 authorization server
- OpenID Connect support
- JPA-based user and token persistence
- MySQL with Hibernate schema updates
- Eureka client registration
- Kafka producer support

## Technology stack

- Java 17
- Spring Boot 3.2.5
- Spring Security and Spring Authorization Server
- Spring Data JPA
- MySQL
- Flyway
- Netflix Eureka client
- Spring Kafka
- Apache Maven

OAuth2 client settings and authorization data use Jackson 3 serialization. Records written
with the previous Jackson 2 configuration are not guaranteed to be compatible; when
starting fresh, back up and replace existing OAuth2 client and authorization records.
Clients must be registered again and existing authorizations and tokens will be invalidated.

## Requirements

- JDK 17 or newer
- Maven 3.9+ or the included Maven Wrapper
- MySQL
- Eureka Server for service discovery (optional for the service to start)
- Kafka (optional for Kafka-related functionality)

## Configuration

Copy `.env.example` and set values for your environment:

```bash
cp .env.example .env
```

| Variable | Default | Description |
| --- | --- | --- |
| `MYSQL_HOST` | `localhost` | MySQL host |
| `MYSQL_USERNAME` | `userserviceuser` | MySQL username |
| `MYSQL_PASSWORD` | none | MySQL password |
| `MYSQL_URL` | constructed from `MYSQL_HOST` | Optional complete JDBC URL |
| `SERVER_PORT` | `6010` | HTTP server port |
| `EUREKA_URL` | `http://localhost:8761/eureka` | Eureka registry URL |

The complete database URL defaults to:

```text
jdbc:mysql://localhost:3306/userservice
```

Create the database and user before starting the service. For example:

```sql
CREATE DATABASE userservice;
CREATE USER 'userserviceuser'@'localhost' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON userservice.* TO 'userserviceuser'@'localhost';
```

Export environment variables in the shell before running the application:

```bash
export MYSQL_HOST=localhost
export MYSQL_USERNAME=userserviceuser
export MYSQL_PASSWORD=change-me
export SERVER_PORT=6010
export EUREKA_URL=http://localhost:8761/eureka
```

## Run locally

Use the Maven Wrapper to build and start the service:

```bash
./mvnw clean spring-boot:run
```

On Windows:

```powershell
mvnw.cmd spring-boot:run
```

The service will be available at `http://localhost:6010` by default.

## API endpoints

The application exposes user routes under `/users` and OAuth2 client routes under `/clients`.

### Sign up

`POST /users/signup` is public.

```bash
curl -X POST http://localhost:6010/users/signup \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.com","password":"password","name":"Example User"}'
```

### Log in

`POST /users/login`

```bash
curl -X POST http://localhost:6010/users/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.com","password":"password"}'
```

The login response includes a token value, expiry date, and basic user details.

### Log out

`POST /users/logout`

```bash
curl -X POST http://localhost:6010/users/logout \
  -H 'Content-Type: application/json' \
  -d '{"token":"<token>"}'
```

### Eureka health check

`GET /users/eureka` is public and is useful for confirming that the application is reachable through Eureka.

```bash
curl http://localhost:6010/users/eureka
```

### OAuth2 clients

- `POST /clients` registers a custom OAuth2 client.
- `POST /clients/default` creates the default client when needed; this endpoint is public.

The default registered client ID is `default-client`. It uses authorization code and refresh token grants and is configured for the Postman OAuth2 callback.

Most routes require authentication through the configured Spring Security filter chains. Standard Spring Authorization Server endpoints are enabled by `SecurityConfig`.

## Tests

Run the test suite with:

```bash
./mvnw test
```

## Project structure

```text
src/main/java/com/ecom/userservice
├── configurations/       Application, Eureka/Kafka, and password encoder configuration
├── controllers/          User REST endpoints
├── dtos/                 Request and response models
├── exceptions/           User validation exceptions
├── models/               User, role, and token entities
├── repositories/         Spring Data JPA repositories
├── security/             OAuth2 authorization server, clients, and user details
├── services/             User and startup business logic
└── utilities/            Entity/DTO conversion helpers
```
