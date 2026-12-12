# ADR-0003: Invariants: constraints in the database, rules across tables in the writing transaction

Status: Accepted, 10 Dec 2026. Revised 12 Dec 2026: no triggers.

## Context

Several quality attributes (`docs/04-quality-attributes.md`) are rules about data that must hold at all times, called invariants:

- no conflicting facts: one head of a unit at a time, one parent per unit at a time;
- integrity under concurrency: two staff allocating a document number at once get different numbers, without gaps;
- history is never rewritten: every fact has a validity period, and periods of the same fact do not overlap.

The question is where such a rule is enforced, so that it cannot be broken.

A rule checked in application code in the obvious way ("look for an overlapping holder, then insert") fails in two ways. Two requests running at the same time both pass the check and both insert. And any write that does not go through that code path (a migration, a manual fix in SQL, a future second application) skips the check entirely.

## Options

| Option | Guarantee | Cost |
|---|---|---|
| 1. Application code without locking | None under concurrency; none for writes outside the code path | Rules are plain Java |
| 2. Database for everything: constraints, and triggers for rules a constraint cannot express | Holds for every write, concurrent or not | Rules in PL/pgSQL, run by writes that do not mention them; not visible from the Java code that causes them; hard to debug and step through |
| 3. Constraints in the database; rules a constraint cannot express in Java, inside the writing transaction, with the row they depend on locked | Constraints hold for every write. Java rules hold for every write made by this application, concurrent or not | A write that bypasses the application is checked by constraints only |

## Decision

Option 3. The first version of this decision was option 2: by 12 Dec 2026 the schema had 138 triggers, 97 writing author columns and 41 enforcing rules. The product owner prefers no triggers, views, or stored procedures; the triggers were replaced the same day (`V2026.12.12.4__tanpa_pemicu.sql`).

**In the database**, as constraints:

- Single-row rules: `not null`, `check`, primary keys, unique keys, foreign keys.
- Validity periods: PostgreSQL `daterange`, half-open `[from, to)`, always with a start.
- "No overlap" rules: exclusion constraints on ranges (`exclude using gist (... with =, period with &&)`, with the `btree_gist` extension).
- "The row referred to has the same owner" (evidence replaces evidence of the same activity): a composite foreign key that includes the owner.

**In Java**, inside the transaction that writes:

| Kind of rule | Where | Safe under concurrency because |
|---|---|---|
| State: a decree out for signature is not edited, a number set or cancelled is final | The service that owns the table. It reads the row `for update` before it decides | The second writer waits for the first and sees the status it left |
| Organization over time: names and parents cover a unit, no cycles, holdings lie within their position | `AturanOrganisasi`, once, after the last item of a change set | Change sets are applied one at a time (an advisory lock held to the end of the transaction) |
| Rows written once: audit trail, loaded instrument, stages of a program | No statement in the code changes or removes them | `TanpaPemicuTest` reads the source and fails on one that does |
| Author of a row (ACC-20) | On insert, the default of `dibuat_oleh` reads the acting account from the connection. On update, the statement names it (`Pelaku.UBAH`) | Not a race. A write without an account is refused; `TanpaPemicuTest` fails on an update without author |

A module whose rule depends on another module's write declares it through an interface of the module that writes: `PemeriksaOrganisasi` and `PenjagaPembubaran` (study programs), `PenjagaKodeTawqi` (Tawqi). The writing module calls it in its transaction and does not depend on the module that answers.

Number allocation without gaps: the register's row is locked while its next number is computed and inserted.

**Why not messages.** Kafka was considered as the replacement. A message is delivered after the write has committed, so it suits a reaction (notify, copy to another application) and cannot refuse the write. Every one of the 138 triggers either set columns of the row being written or refused it; none was a reaction.

When a check could race and a constraint exists (uniqueness, overlap), the application does not check first; it writes and translates the database's refusal into a message. For example, a form does not ask "is this code taken?" before saving: it saves, and a unique-constraint violation becomes the message "kode sudah dipakai" on the code field.

## Consequences

- The application is tied to PostgreSQL. Accepted in ADR-0001; range types and exclusion constraints are the reason for the choice.
- **A write that bypasses the application is not fully checked.** Constraints still refuse it, Java rules do not see it. Imports therefore go through the application's services. A manual fix in SQL, or a data migration, must be followed by the organization check; the next change set runs it anyway and is refused if the fix left a violation.
- The organization check judges every unit and position, not only those a change set touches. This costs about thirty queries per change set on tables of hundreds of rows, and it closed two gaps of the triggers, which fired only for the table that changed: a member who chairs a body could be appointed to a position barred from chairing it, and a unit could be dissolved while a function was still assigned to it.
- Every rule has a test that proves the refusal. A rule without such a test is treated as absent.
- Error translation is part of each feature: a refusal, from a constraint or from Java, is a `PerubahanDitolak` with the rule's name, shown on the right form field and not on an error page.

## Open

Twenty-four SQL functions remain (`nama_unit_pada`, `pelaksana_jabatan`, `status_kegiatan`, ...). They only read: queries call them to ask "as of this date", and one check constraint uses `periode_sah`. They change nothing and refuse nothing, but they are stored in the database. Keeping them or moving them into Java queries is not decided.
