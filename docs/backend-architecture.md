# Backend architecture

The backend is a modular monolith organized by business feature. Each feature keeps its own model and repository, then exposes behavior through an application layer and HTTP endpoints through a web layer.

## Package responsibilities

- `feature.application`: use cases, transactions, application read models, commands, and outbound ports.
- `feature.web`: controllers, request validation, HTTP response models, and framework-specific adapters.
- `feature.infrastructure`: concrete integrations such as JWT, Google token verification, and scheduled jobs.
- `shared.error`: transport-neutral application errors plus the single HTTP exception mapper.
- `shared.web`: stable pagination, request correlation, and HTTP response helpers.
- Feature root packages: JPA entities and Spring Data repositories used by that feature.

## Dependency direction

```text
web -> application -> repositories/entities
             |
             v
        outbound ports <- infrastructure adapters
```

Controllers must not access repositories. Application code must not depend on feature web packages or Spring Web. External integrations are accessed through application-owned interfaces such as `TokenIssuer`, `GoogleIdentityVerifier`, `ImageOptimizer`, `ImageStorage`, `ImageUpload`, `VerificationCodeSender`, and `CodeGenerator`.

## SOLID implementation

- **Single Responsibility:** Web controllers translate HTTP only. Authentication, dealer accounts, listing commands, listing queries, listing images, conversations, saved listings, and storage each have focused services. Listing reads and writes are intentionally separated into `ListingQueryService` and `ListingCommandService`.
- **Open/Closed:** External behavior is extended through application ports. JWT, Google verification, BCrypt, multipart uploads, image optimization, and S3-compatible storage can be replaced by implementing the relevant interface without changing the use case.
- **Liskov Substitution:** Infrastructure adapters implement narrow contracts with the same input and output expectations used by application services. Adapter and use-case tests verify valid results and failure behavior.
- **Interface Segregation:** Ports are deliberately small: `TokenIssuer`, `PasswordHasher`, `GoogleIdentityVerifier`, `ImageOptimizer`, `ImageStorage`, `ImageUpload`, `VerificationCodeSender`, and `CodeGenerator` expose only the operations their consumers require.
- **Dependency Inversion:** Application and web packages never depend on infrastructure implementations. High-level use cases own the ports, and Spring injects infrastructure adapters at runtime.

Cross-cutting HTTP concerns remain at the boundary: `RequestIdFilter` assigns correlation IDs, `ApiRateLimitFilter` applies configurable abuse budgets, and `ApiExceptionHandler` owns the shared error envelope. Pessimistic row locks protect quota decisions, while entity version columns reject lost concurrent updates.

`ArchitectureTests` enforces controller placement, repository isolation, application independence from web and security frameworks, application/web independence from infrastructure, and interface-only application ports.

## Function documentation

Every explicit production and test constructor or method, including private helpers, repository queries, scheduled jobs, adapters, fixtures, and entity lifecycle callbacks, has Javadoc describing its purpose. Public methods also document relevant parameters, return values, and failure behavior. `DocumentationTests` scans Java sources and fails when a newly added explicit function does not have adjacent Javadoc.

## Adding a feature

1. Add the entity and repository in the feature root package.
2. Add commands, use cases, and read models under `application`.
3. Define outbound integration interfaces under `application.port`.
4. Implement external adapters under `infrastructure` or the relevant shared adapter package.
5. Add controllers and validated request models under `web`.
6. Add unit tests for use cases and keep `ArchitectureTests` passing.

## Validation

The complete layered test strategy and commands are documented in `docs/backend-testing.md`.

Run focused architecture and unit tests:

```powershell
.\mvnw.cmd "-Dtest=ArchitectureTests,DocumentationTests,AuthServiceTests,GoogleAuthServiceTests,GoogleTokenVerifierTests,SecurityConfigTests,DealerServiceTests,ListingCommandServiceTests" test
```

Run the full suite with PostgreSQL available on the configured port:

```powershell
.\mvnw.cmd test
```
