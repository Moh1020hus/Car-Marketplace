# Running Souq Sayarat

## The whole stack in one command (Docker)

The app is containerized ([`Dockerfile`](../Dockerfile)) and wired into
[`docker-compose.yml`](../docker-compose.yml) alongside Postgres and MinIO, so the
entire backend comes up with:

```bash
docker compose up --build
```

This starts three services on one network:

| Service    | Host port | What it is                         |
|------------|-----------|------------------------------------|
| `app`      | 8080      | The Spring Boot API                |
| `postgres` | 5432      | Relational DB (rows)               |
| `minio`    | 9000/9001 | Object storage (image binaries) / console |

Startup order is handled for you: `app` waits for Postgres to pass its health
check before booting, and Docker restarts `app` if it briefly loses the race
with MinIO. Once up:

- API: <http://localhost:8080/api/listings>
- Health: <http://localhost:8080/actuator/health>
- MinIO console: <http://localhost:9001> (login with the access/secret key)

Stop it with `docker compose down` (add `-v` to also wipe the Postgres/MinIO
data volumes).

> **Why not a single all-in-one image?** Bundling Postgres + MinIO + the app into
> one container is an anti-pattern — no per-process supervision, can't restart or
> scale them independently. One image per service + Compose orchestration is the
> "run everything with one command" that actually holds up in production.

### Rebuilding after code changes

`docker compose up` reuses the existing image. After changing backend code, force
a rebuild:

```bash
docker compose up --build
```

### Port 8080 conflict with a local run

If you're also running the app directly on the host (e.g. `./mvnw spring-boot:run`),
it already holds port 8080, so the `app` container can't bind it. Stop the host
process first, or change the host-side port mapping in `docker-compose.yml`
(`"8081:8080"`).

## Configuration

All services read env vars with local-dev defaults, so no setup is needed to run
locally. To override anything (credentials, or to point storage at a real
provider for deployment), copy [`.env.example`](../.env.example) to `.env` — Docker
Compose reads it automatically. See [`STORAGE.md`](STORAGE.md) for the
production object-storage switch.

Local Compose runs with `SPRING_PROFILES_ACTIVE=dev`. Set
`SPRING_PROFILES_ACTIVE=prod` in a deployed environment so startup rejects
default secrets and localhost CORS settings. See
[`PRODUCTION.md`](PRODUCTION.md) for the complete checklist.

## Running without Docker (local dev)

Start just the dependencies in containers and run the app from your IDE / Maven:

```bash
docker compose up -d postgres minio
./mvnw spring-boot:run
```

The app's defaults already point at `localhost:5432` (Postgres) and
`localhost:9000` (MinIO).
