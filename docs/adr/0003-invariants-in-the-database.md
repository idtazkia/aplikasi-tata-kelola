# ADR-0003: Invariants are enforced by the database

Status: Accepted, 10 Dec 2026

## Context

Several quality attributes (`docs/04-quality-attributes.md`) are rules about data that must hold at all times, called invariants:

- no conflicting facts: one head of a unit at a time, one parent per unit at a time;
- integrity under concurrency: two staff allocating a document number at once get different numbers, without gaps;
- history is never rewritten: every fact has a validity period, and periods of the same fact do not overlap.

The question is where such a rule is enforced, so that it cannot be broken.

A rule checked only in application code ("look for an overlapping holder, then insert") fails in two ways. Two requests running at the same time both pass the check and both insert. And any write that does not go through that code path (a data import, a migration, a manual fix in SQL, a future second application) skips the check entirely.

## Options

| Option | Guarantee | Cost |
|---|---|---|
| 1. Application code only (service checks, bean validation) | None under concurrency; none for writes outside the code path | Rules are plain Java, easy to read and unit test |
| 2. Database only (constraints, triggers) | Holds for every write, concurrent or not | Rules partly in SQL and PL/pgSQL; error messages need translating for users; tied to PostgreSQL |
| 3. Database as the guarantee, application for behaviour and messages | Same as option 2 | Some rules exist twice; the duplicates must agree |

## Decision

Option 3. The database is the authority for every invariant; the application never relies on its own check to keep data valid.

- Single-row rules: `not null`, `check`, primary keys, unique keys, foreign keys.
- Validity periods: PostgreSQL `daterange`, half-open `[from, to)`, always with a start.
- "No overlap" rules: exclusion constraints on ranges (`exclude using gist (... with =, period with &&)`, with the `btree_gist` extension).
- Rules across rows or tables (a unit type allowed under a parent type, no cycles in the unit tree, a period contained in its parent's period): triggers that raise `check_violation` with a message naming the conflict.
- Number allocation without gaps: a counter row updated in the same transaction as the number it hands out (decided in detail with the Register module).

*Amended 12 Dec 2026 (product owner):* new work adds no trigger, view, or stored procedure where another way exists. Constraints stay in the database; a new rule across tables is checked in Java, in the writing transaction, with the row it depends on locked; author columns of new tables are set by the service that writes them. Such a rule does not hold for writes that bypass the application. Open: the triggers and functions that exist will be revisited; the product owner prefers Kafka messaging to triggers. Messages can replace the triggers that react to a write; those that refuse a write need a constraint or a check in the transaction instead.

The application adds what the database does poorly: domain behaviour in objects, and validation that gives a friendly message before a round trip (a required field, a code pattern). When a check could race (uniqueness, overlap), the application does not check first; it writes and translates the database's refusal into a message. For example, a form does not ask "is this code taken?" before saving: it saves, and a unique-constraint violation becomes the message "kode sudah dipakai" on the code field.

## Consequences

- The application is tied to PostgreSQL. Accepted in ADR-0001; range types and exclusion constraints are the reason for the choice.
- Every database rule has a test that proves the database refuses the violating write. A rule without such a test is treated as absent.
- Error translation is part of each feature: a constraint violation becomes a message on the right form field, not an error page.
- Part of the domain logic lives in migrations (SQL, PL/pgSQL). It is versioned like any code, and reviewing a module includes reading its migrations.
- Imports and manual fixes are safe by construction: a bad row is refused no matter how it arrives.
