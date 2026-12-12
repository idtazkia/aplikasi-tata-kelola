# Aplikasi Tata Kelola

Governance application for a higher-education institution in Indonesia: organization structure, positions and their holders, the document numbering register, decrees (SK) as data, activities and their evidence, the internal quality assurance cycle (SPMI), and accreditation. Built first for STMIK Tazkia; each institution runs its own installation.

## Status

Early development. Nothing here is in production yet.

User manual (Indonesian): `docs/manual/`, published to GitHub Pages from every push to main.

## Reading this repository

The repository doubles as a teaching example for application architecture, web information systems, and object-oriented programming. The commit history is arranged to be replayed: each commit is one step of the process, and its message explains what was decided and why.

| Phase | Where | Tag at its end |
|---|---|---|
| Big picture: vision, context, modules, quality attributes, cross-cutting decisions | `docs/01-*` to `docs/04-*`, `docs/adr/` | `big-picture` |
| Build order | `docs/05-build-order.md` | `build-order` |
| Module 0: tech stack walking skeleton | `docs/modules/00-*`, code | `module-0` |
| Module 1 onward: requirements → design → tests → code | `docs/modules/NN-*/`, code | `module-N` |
| User interface analysis: why after the modules, stakeholders, roles and features, screens, role and screen matrix | `docs/ux/` | `ux-analysis` |

To replay a phase: `git log --reverse --stat big-picture..build-order`, then `git show <commit>` one by one. To see how a document changed over the project: `git log -p --follow -- docs/03-modules.md`.

## License

Copyright (C) 2026 Endy Muhardin. Copyright is to be transferred to STMIK Tazkia by a deed of assignment.

This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License version 3 as published by the Free Software Foundation. See `LICENSE`.

## Development

Requirements: Docker, JDK 25.

```bash
docker compose up -d                                       # PostgreSQL on localhost:5433
psql -h localhost -p 5433 -U tatakelola tatakelola         # password: tatakelola
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev     # http://localhost:8180
```
