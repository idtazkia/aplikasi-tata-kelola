# Architecture Decision Records

One file per decision that is costly to reverse. Format: context (why a decision is needed), options considered, decision, consequences (including the costs accepted).

A record is never rewritten after it is accepted. If a later decision overturns it, the old record gets status "Superseded by ADR-NNNN" and the new one explains why.

| ADR | Title | Status |
|---|---|---|
| [0001](0001-tech-stack.md) | Tech stack | Accepted |
| [0002](0002-public-code-private-deploy.md) | Public source, private installation repository | Accepted |
| [0003](0003-invariants-in-the-database.md) | Invariants are enforced by the database | Accepted |
| [0004](0004-uuid-keys.md) | Surrogate UUIDv7 keys; business codes are ordinary unique columns | Accepted |
| [0005](0005-changes-corrections-history.md) | Changes, corrections, and history of institutional facts | Accepted |
| [0006](0006-front-end-interactivity.md) | Front-end interactivity and styling: HTMX and Alpine CSP, no Tailwind, strict CSP | Accepted; styling part superseded by [0008](0008-theme-of-the-installation.md) |
| [0007](0007-file-storage.md) | Files on the application's own storage, with an encrypted copy in Google Drive | Accepted |
| [0008](0008-theme-of-the-installation.md) | The look of an installation is a theme outside this repository | Accepted |
