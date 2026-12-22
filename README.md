# Krikbuzz Live (Phase 1)

Real-time cricket match centre backend built with **Java Spring Boot 3**, **Spring Security + JWT**, **Flyway**, and **PostgreSQL** (with a zero-install **H2 PostgreSQL-mode** `local` profile so you can run immediately before installing Docker/Postgres).

## What is included in Phase 1
- `GET /api/health` → `{ "status": "ok" }`
- `POST /api/auth/signup` `{ email, password, name }` → `201` `{ token, user }` (always assigns role `fan`, rejects duplicates with `409`)
- `POST /api/auth/login` `{ email, password }` → `200` `{ token, user }` (`401` on invalid credentials)
- `GET /api/auth/me` → `200` `{ user }` (Bearer JWT required)
- `GET /api/matches` and `GET /api/matches/{id}` → returns seeded `demo` match
- `POST /api/matches/{id}/simulate` → server-enforced `ADMIN` role (`401` unauthenticated, `403` for `fan`, `501` stub for `admin` until Phase 2 ball engine)
- Flyway schema migration (`V1__init.sql`) creating `users` and `matches`
- Automatic idempotent seeding of `admin@krikbuzz.live` / `Admin@12345` and match `demo`
- `docker-compose.yml` for PostgreSQL 16 and Redis 7 (ready for Phase 2+ and multi-instance scaling)
- Contract test suite (`Phase1ContractTest`) covering health, signup role safety, duplicate email, login, JWT auth, and admin route protection

## Project Structure
```text
e:\KrikBuzz\
├── .env.example
├── .gitignore
├── docker-compose.yml
├── README.md
└── backend/
    ├── pom.xml
    ├── .mvn/wrapper/maven-wrapper.properties
    └── src/
        ├── main/
        │   ├── java/com/krikbuzz/
        │   │   ├── KrikbuzzApplication.java
        │   │   ├── auth/      # Role, UserEntity, UserRepository, AuthDtos, AuthPrincipal, JwtService, JwtAuthFilter, AuthService, AuthController
        │   │   ├── common/    # ApiError, ApiException, GlobalExceptionHandler
        │   │   ├── config/    # AppProperties, SecurityConfig
        │   │   ├── health/    # HealthController
        │   │   ├── match/     # MatchEntity, MatchRepository, MatchSummaryDto, MatchController
        │   │   └── seed/      # DataSeeder
        │   └── resources/
        │       ├── application.yml
        │       ├── application-local.yml
        │       ├── application-postgres.yml
        │       └── db/migration/V1__init.sql
        └── test/
            ├── java/com/krikbuzz/Phase1ContractTest.java
            └── resources/application-test.yml
```

## Quick Start (Zero-Install Local Mode)

Default profile is `local` (embedded H2 database in PostgreSQL compatibility mode stored in `backend/data/krikbuzz`).

```powershell
cd e:\KrikBuzz\backend
mvn test
mvn spring-boot:run
```

> If you don't have Maven installed globally, install it on Windows with:
> `winget install Apache.Maven` (or run `.\mvnw.cmd test` once the Maven Wrapper files are generated).

### Switching to PostgreSQL + Redis (Docker)
Once Docker Desktop is installed:
```powershell
cd e:\KrikBuzz
docker compose up -d
cd backend
$env:SPRING_PROFILES_ACTIVE = "postgres"
mvn spring-boot:run
```

## Verify Endpoints
```powershell
# Health
curl http://localhost:8080/api/health

# Seeded match
curl http://localhost:8080/api/matches

# Admin login
curl -X POST http://localhost:8080/api/auth/login `
  -H "Content-Type: application/json" `
  -d '{"email":"admin@krikbuzz.live","password":"Admin@12345"}'
```

H2 console (in `local` profile): `http://localhost:8080/h2-console`  
JDBC URL: `jdbc:h2:file:./data/krikbuzz;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE`  
User: `sa`, Password: *(blank)*
