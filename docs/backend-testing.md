# Backend testing strategy

The backend uses a layered test strategy. Each suite has one responsibility, reuses framework-neutral fixtures where useful, and tests through the narrowest boundary that can prove the required behavior.

## Test layers

| Test type | Responsibility | Location |
| --- | --- | --- |
| Unit | Exercises one class with mocked ports or repositories, including image optimization and upload orchestration | `src/test/java/com/souqsayarat/**/application`, `src/test/java/com/souqsayarat/**/infrastructure` |
| Repository integration | Verifies PostgreSQL mappings, ordering, projections, and modifying queries | `src/test/java/com/souqsayarat/integration/repository` |
| API integration | Verifies HTTP validation, serialization, application services, and persistence together | `src/test/java/com/souqsayarat/integration/web` |
| Security integration | Verifies public/protected routes, JWT processing, and object-level ownership | `src/test/java/com/souqsayarat/security` |
| Contract | Locks client-visible JSON fields, page structures, and application error responses | `src/test/java/com/souqsayarat/contract` |
| Backend system | Executes complete seller and buyer workflows only through public HTTP endpoints | `src/test/java/com/souqsayarat/system` |
| Performance regression | Detects gross warm listing-search latency regressions during Maven tests | `src/test/java/com/souqsayarat/performance` |
| Concurrent load | Applies ramping virtual-user load and p95/error-rate thresholds to a running backend | `performance/k6` |
| Architecture | Enforces package and dependency direction with ArchUnit | `src/test/java/com/souqsayarat/ArchitectureTests.java` |
| Documentation | Requires adjacent Javadoc for every explicit production and test Java function | `src/test/java/com/souqsayarat/DocumentationTests.java` |
| Boundary hardening | Verifies rate limits, production defaults, privacy, request IDs, and standardized errors | `src/test/java/com/souqsayarat/config`, `src/test/java/com/souqsayarat/contract` |

## SOLID rules for tests

- **Single Responsibility:** Repository, API, security, contract, system, and performance concerns live in separate test classes.
- **Open/Closed:** New feature fixtures and suites can be added without changing existing test behavior.
- **Liskov Substitution:** Unit tests verify that adapters such as token verifiers and password hashers honor their application-port expectations.
- **Interface Segregation:** Shared support exposes only fixture creation, request payloads, MockMvc, and token-header generation.
- **Dependency Inversion:** Application unit tests mock application-owned ports instead of depending on infrastructure implementations.

## Test isolation

Spring integration tests use `@Transactional`, so database changes roll back after each test. S3 bucket bootstrap is disabled for tests that do not exercise object storage. Google verification tests mock Google's verifier and never depend on a live Google account or network request. Image optimizer tests generate raster images in memory and do not access S3 or the filesystem.

## Prerequisites

Start PostgreSQL before integration, contract, security, system, or performance-regression tests:

```powershell
docker compose up -d postgres
```

Stop it when testing is complete:

```powershell
docker compose stop postgres
```

## Commands

Run fast unit and policy tests:

```powershell
.\mvnw.cmd "-Dtest=ArchitectureTests,DocumentationTests,AuthServiceTests,GoogleAuthServiceTests,GoogleTokenVerifierTests,SecurityConfigTests,ApiRateLimitFilterTests,ProductionConfigurationValidatorTests,DealerServiceTests,ListingCommandServiceTests" test
```

Run image optimization and upload orchestration tests:

```powershell
.\mvnw.cmd -Dtest=ListingImageServiceTests,JavaImageOptimizerTests test
```

Run repository integration tests:

```powershell
.\mvnw.cmd "-Dtest=*RepositoryIntegrationTests" test
```

Run API, contract, and security integration tests:

```powershell
.\mvnw.cmd "-Dtest=*ApiIntegrationTests,ApiContractTests,ApiSecurityIntegrationTests" test
```

Run the backend system workflow:

```powershell
.\mvnw.cmd "-Dtest=MarketplaceSystemTests" test
```

Run the Maven performance regression test:

```powershell
.\mvnw.cmd "-Dtest=ListingSearchPerformanceTests" test
```

Run the complete automated backend suite:

```powershell
.\mvnw.cmd clean test
```

## Concurrent load test

Install k6 so the `k6` command is available, start the application and its dependencies, then run the scenario from another terminal:

```powershell
docker compose up -d postgres minio app
k6 run performance/k6/marketplace-browse.js
```

Override the target deployment when required:

```powershell
$env:BASE_URL = "https://api.example.com"
k6 run performance/k6/marketplace-browse.js
```

The load test fails when more than one percent of requests fail or listing/health request p95 latency reaches 500 milliseconds. Tune thresholds only from measured deployment requirements, not to hide regressions.
