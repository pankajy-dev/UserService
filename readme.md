
# UserService

UserService is a Spring Boot microservice for user registration, login, logout, token management, OAuth2 authorization, and service discovery.

## Service dependencies and URLs

UserService runs at `http://localhost:6010` by default; its OAuth2 signing keys
are available at `http://localhost:6010/oauth2/jwks`. The port can be changed
with `SERVER_PORT`.

| Dependency | Address | Purpose |
| --- | --- | --- |
| MySQL | `jdbc:mysql://localhost:3306/userservice` | User, token, and OAuth2 data; configure with `MYSQL_HOST` or `MYSQL_URL`. |
| [SpringEurekaServer](https://github.com/pankajy-dev/SpringEurekaServer) | `http://localhost:8761/eureka` | Service registration and discovery; override with `EUREKA_URL` or disable the client with `EUREKA_CLIENT_ENABLED=false`. |
| Kafka | `localhost:9092` | Publishes signup messages to `sendEmail`; override with `SPRING_KAFKA_BOOTSTRAP_SERVERS`. |
| [EmailService](https://github.com/pankajy-dev/EmailService) | `http://localhost:4010` by default | Consumes `sendEmail` messages from the shared Kafka broker and sends welcome emails; UserService does not call it directly. |

MySQL is needed for persistence. Eureka is optional for startup, while Kafka and
EmailService are needed for the welcome-email flow. [ProductService](https://github.com/pankajy-dev/ProductService)
uses UserService's signing keys and calls its `/users/eureka` endpoint through
Eureka; UserService does not depend on ProductService.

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

- Java 25
- Spring Boot 4.2.0 and Spring Cloud 2026.0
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

- JDK 25
- Maven 3.9+ or the included Maven Wrapper
- MySQL
- Eureka Server for service discovery (optional for the service to start)
- Kafka (optional for Kafka-related functionality)

## Configuration

Copy env variable to `.zshrc`

| Variable | Default | Description |
| --- | --- | --- |
| `MYSQL_HOST` | `localhost` | MySQL host |
| `MYSQL_USERNAME` | `userserviceuser` | MySQL username |
| `MYSQL_PASSWORD` | none | MySQL password |
| `MYSQL_URL` | constructed from `MYSQL_HOST` | Optional complete JDBC URL |
| `SERVER_PORT` | `6010` | HTTP server port |
| `EUREKA_URL` | `http://localhost:8761/eureka` | Eureka registry URL |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka broker address, or a comma-separated list of addresses |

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
export SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092
```

For an IntelliJ run configuration, add these environment variables under **Run > Edit
Configurations > Environment variables**. Variables in `.zshrc` are not necessarily
available to applications launched with the IDE's Run button.

### Eureka

The sibling `SpringEurekaServer` project provides the registry. Run its
`SpringEurekaServerApplication` first and open `http://localhost:8761/`, then
start UserService and check the dashboard for its registration. To run without
service discovery, set `EUREKA_CLIENT_ENABLED=false` in the run configuration.

### Kafka

For local development, install and start Docker, then run the official Apache Kafka
image:

```bash
docker run -d --name userservice-kafka -p 127.0.0.1:9092:9092 apache/kafka:4.4.0
```

Wait for the broker to start (`docker logs userservice-kafka`), then create and
verify the topic used for signup messages:

```bash
docker exec userservice-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic sendEmail
docker exec userservice-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic sendEmail
```

Run UserService on the host with `SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092`,
the default. For another broker, set this variable to its advertised address.
To inspect messages published by signup, run:

```bash
docker exec -it userservice-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic sendEmail --from-beginning
```

Press Ctrl+C to stop the consumer. It displays messages but does not send emails;
the sibling EmailService project consumes them and sends the emails. Stop and restart the broker with
`docker stop userservice-kafka` and `docker start userservice-kafka`. This
development container has no configured persistent data volume, so removing it
also removes its Kafka data. See the [Kafka quickstart](https://kafka.apache.org/quickstart/)
for other installation options.

## Run locally

Use the Maven Wrapper to build and start the service:

```bash
bash ./mvnw spring-boot:run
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
bash ./mvnw test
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
