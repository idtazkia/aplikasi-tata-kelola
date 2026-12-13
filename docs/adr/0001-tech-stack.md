# ADR-0001: Tech stack

Status: Accepted, 10 Dec 2026; PostgreSQL 17 replaced by 18 on 13 Dec 2026, before the first installation, to match the server that will host it

## Context

The application is form-heavy (registers, decrees, evidence uploads, review workflows), runs scheduled work (reminders, expiry checks), stores data whose integrity rules are strict (quality attributes: no conflicting facts, integrity under concurrency, history never rewritten), and is maintained by one developer who also maintains Tawqi, the digital signing application it integrates with most closely.

Excluded before comparison (constraint, `docs/04-quality-attributes.md`): Node.js, because of npm supply-chain incidents in 2024–2026; PHP, because it has no native long-running background process or scheduler.

## Options

| Criterion | Java 25 + Spring Boot 4 | Go |
|---|---|---|
| Form-heavy web application | Ready parts that fit together: MVC, validation, OIDC login with sessions and CSRF, Thymeleaf, transactions | Assembled by hand: router, templates, session and CSRF library, OIDC library, migration tool |
| Scheduled and background work | `@Scheduled`, virtual threads | Goroutines; scheduling by library |
| Dependency footprint | Larger tree, from Maven Central, signed artifacts | Small tree, checksum database, broad standard library |
| Runtime footprint | ~300–500 MB memory | ~30 MB memory, one static binary |
| Reuse with neighbours | Tawqi, accounting, and payment gateway already use this stack: conventions, test setup, deployment scripts | None in-house |

## Decision

Java 25, Spring Boot 4.1 (WebMVC, virtual threads), PostgreSQL 18, Flyway migrations, Thymeleaf with the layout dialect for server-rendered pages, JUnit 5 with Testcontainers for integration tests, Playwright for browser tests. Build with Maven.

PostgreSQL specifically, not "any SQL database": range types and exclusion constraints let the database itself refuse overlapping validity periods (see ADR-0003).

## Consequences

- Same stack as Tawqi: test setup, container build, and deployment scripts can be copied rather than invented.
- Higher memory use than Go; irrelevant at the scale of one institution.
- Server-rendered pages: no separate frontend build, no npm. Interactivity, where needed, through small vendored scripts.
- Go remains the better choice for a narrow long-running service (an integration bridge, an event relay); this decision covers this application only.
