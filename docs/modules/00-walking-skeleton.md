# Module 0: walking skeleton

A walking skeleton is the thinnest possible slice that runs through every layer of the stack: database, schema migration, persistence, web page, and automated tests at each level. It carries no domain decisions. Its purpose is to make the plumbing boring, so that every problem after it is a domain problem.

## The one table

`jenis_unit` (unit type): a code and a name, e.g. `prodi` / Program Studi. It is chosen because it is the simplest table the domain needs, and Module 1 builds on it instead of throwing it away.

## Steps

Each step is one commit and ends in something that can be checked.

| Step | Adds | Check |
|---|---|---|
| 1 | Docker Compose with PostgreSQL | `docker compose up -d`, then `psql` connects |
| 2 | Spring Boot project and the first Flyway migration | The application starts and `flyway_schema_history` lists the migration |
| 3 | Entity, repository, Testcontainers, integration test | `./mvnw verify` runs the test against a throwaway PostgreSQL container |
| 4 | Thymeleaf with the layout dialect | The home page renders inside a shared layout |
| 5 | CRUD pages for unit types | List, create, edit, delete in the browser, with validation messages |
| 6 | Playwright browser tests | `./mvnw verify` drives a real browser through the CRUD pages |

## Not in this module

Login. Pages are open until the Access module, which comes right after Organization (`docs/05-build-order.md`).
