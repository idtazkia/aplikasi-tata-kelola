# Module 1: Organization — design

Status: **decided, 10 Dec 2026.** Derived from `requirements.md` (reviewed the same day). The four design questions at the end were decided with the analyst's proposals; the product owner may still overturn any of them.

*Why this step is short.* The heavy technical decisions were made once, when the stack was chosen (ADR-0001 to ADR-0005: PostgreSQL ranges and exclusion constraints, invariants in the database, UUID keys, changes versus corrections). With the requirements settled, most of the design below follows from those decisions; only the time model needed weighing. The product owner's note on this phase: technical design is heavy upfront, when deciding the stack; once the requirements are settled, design is close to routine and work can move straight to code. The one exception found here (D1) is a gap in the requirements, which is what design should still catch.

The design is presented in three steps, each answering one question:

1. **Domain model**: which concepts exist and how they relate, without tables or keys.
2. **Time model**: how facts that change over time are stored, the decision every table depends on.
3. **Database schema (ERD)**: tables, keys, and where each invariant is enforced (ADR-0003).

Table and column names are Indonesian, the language of the domain (`CLAUDE.md`); the prose is English. A glossary of the names is at the end.

## 1. Domain model

```mermaid
classDiagram
  direction LR
  class UnitType {
    code
    name
  }
  class Unit
  class Position {
    tawqiCode
  }
  class Person {
    kind: employee | external
  }
  class Holding {
    status: definitive | Plt | Plh
  }
  class Absence
  class ChangeSet {
    effectiveDate
    basis
    state
  }
  class ChangeItem
  class ApprovalStep
  class ApprovalRoute

  UnitType "1" -- "*" UnitType : may sit under
  Unit "*" --> "1" UnitType : is of
  Unit "*" --> "0..1" Unit : sits under (over time)
  Unit "*" --> "*" Unit : succeeds
  Position "*" --> "1" Unit : belongs to (over time)
  Position "*" --> "0..1" Position : reports to (over time)
  Holding "*" --> "1" Position
  Holding "*" --> "1" Person
  Absence "*" --> "1" Holding
  ChangeSet "1" *-- "*" ChangeItem
  ChangeSet "1" *-- "*" ApprovalStep
  ApprovalStep "*" --> "1" Position : performed in the capacity of
  ApprovalRoute "*" --> "1" Position : names
```

Reading the diagram:

- **Unit, Position, Person** are things with an identity that lasts while their attributes change. A unit renamed and moved is still the same unit (ORG-05).
- **Holding** is the link "this person holds this position, from then until then, with this status". A person can have several at once (*rangkap jabatan*, ORG-13).
- **Absence** belongs to a holding: the holder stays in office, and a Plh may stand in during the absence (ORG-12b).
- **ChangeSet** is the only way facts change (ORG-21). Its items describe what will change; its approval steps record who approved it.
- Three relations hold "over time": a unit's parent, a position's unit, a position's reporting line. So do the names and codes of units and positions, and the titles of persons (see design question D1).

## 2. Time model

### The problem

Most facts in this module are true for a period and then replaced: a name, a parent, a holder. The application must answer every question for any date (ORG-06, ORG-16, ORG-19), and a change must never overwrite the past (ADR-0005).

### Options

| Option | How it works | Strength | Weakness |
|---|---|---|---|
| A. Current state plus audit log | Tables hold today's values; a log records every update | Simple queries for today | Every question about the past replays the log; nothing prevents an overwrite |
| B. Versioned rows of the whole entity | Each change copies the whole unit row with a new period | One table per entity | A rename copies the parent link too; two independent attributes changing on different dates produce many rows; "when did the parent change?" requires comparing versions |
| C. Identity table plus one period table per independently changing attribute | `unit` holds what never changes; `unit_nama`, `unit_induk` each hold their own periods | Each kind of change is one row in one table; a "no overlap" rule is one exclusion constraint per table | More tables; reading a unit for a date joins them |

### Decision: option C

An identity table holds what never changes (identity, type, overall validity). Every attribute that changes on its own schedule gets its own table with a validity period `berlaku daterange`, half-open `[from, to)` as in ADR-0003. A unit valid "until 31 Dec 2027" is stored with upper bound `2028-01-01`.

Grouping rule: attributes that always change together share a table. A unit's code and name change together (a rename may change both), so they share `unit_nama`; the parent changes independently, so it has `unit_induk`.

What makes option C safe is the exclusion constraint on each period table: for one unit, two name rows can never overlap. A question for a date is a range lookup `berlaku @> tanggal` in each table.

### Coverage: a rule only checkable at the end of a transaction

Some rules say a period table must *cover* its owner without gaps: a unit has a name, and (unless it is the root) a parent, on every day it exists. A rename closes one name row and opens the next. Between the two statements the unit has no name for its new dates. So the rule cannot be checked after each row; it is checked once, after the last item of the change set, by `AturanOrganisasi` (ADR-0003). One change set is applied at a time, so two of them cannot break a rule together. The same holds for a position's unit and name.

### Where dates and their basis come from

Every change goes through a change set (ORG-21), so each period boundary comes from a change set's effective date. Every period row records the change set that opened it and, once closed, the one that closed it. Basis (ORG-11a) and date precision (ORG-11b) belong to the change set, not to each row: a history imported from the founding is a sequence of change sets, one per known event, each with its basis ("decree …", "other evidence: PDDikti report …", "undocumented: …") and the precision of its date (day, month, year).

An exception: a holding's planned end (a five-year term stated in the decree) is part of the appointment and stored when it is made.

### Drafts do not touch facts

A draft change set must change nothing other users see (ORG-22). Two designs were considered:

| Option | How | Problem |
|---|---|---|
| Draft rows in the fact tables, hidden by a status filter | Items are written as period rows marked "draft" | Every query in every module must filter drafts; two drafts of the same unit collide in the exclusion constraints; one forgotten filter shows unapproved structure |
| Items as instructions, applied at enactment | A draft holds a list of items ("rename unit X to Y"); enactment applies them | Items are not checked by fact-table constraints until applied |

Decision: items as instructions. The fact tables only ever contain enacted facts.

The weakness turns into the preview and consequence check (ORG-23, ORG-24): the application applies the items in a transaction, runs the checks and the before/after queries, and rolls back. Every rule, including the coverage checks, judges the draft exactly as it would judge the real enactment, without a second copy of the rules. Enactment is the same run, committed.

Each item kind is a Java record (a sealed interface `ItemPerubahan` with one record per kind); the table stores the kind and the record as `jsonb`. Foreign keys inside the JSON are not enforced while drafting; they are when the item is applied. Design question D3 discusses the alternative.

## 3. Database schema

```mermaid
erDiagram
  jenis_unit ||--o{ aturan_induk : "type"
  jenis_unit ||--o{ aturan_induk : "allowed parent type"
  jenis_unit ||--o{ unit : ""
  unit ||--|{ unit_nama : "name over time"
  unit ||--o{ unit_induk : "parent over time"
  unit ||--o{ unit_induk : "is parent"
  unit ||--o{ unit_pendahulu : "succeeds"
  jabatan ||--|{ jabatan_nama : "name over time"
  jabatan ||--|{ jabatan_unit : "unit over time"
  unit ||--o{ jabatan_unit : ""
  jabatan ||--o{ garis_lapor : "reports over time"
  jabatan ||--o{ garis_lapor : "is superior"
  orang ||--|{ orang_gelar : "titles over time"
  orang ||--o{ pemegang_jabatan : ""
  jabatan ||--o{ pemegang_jabatan : ""
  pemegang_jabatan ||--o{ ketidakhadiran : ""
  perubahan ||--|{ item_perubahan : ""
  perubahan ||--o{ langkah_persetujuan : "after Access"
  rute_persetujuan }o--|| jabatan : "after Access"
  kebijakan_pelaksana }o--|| perubahan : ""
  koreksi }o--|| orang : "after Access: who"

  jenis_unit { uuid id PK
    varchar kode UK
    varchar nama }
  aturan_induk { uuid jenis_unit_id FK
    uuid jenis_induk_id FK }
  unit { uuid id PK
    uuid jenis_unit_id FK
    daterange berlaku }
  unit_nama { uuid unit_id FK
    varchar kode
    varchar nama
    daterange berlaku
    uuid perubahan_buka FK
    uuid perubahan_tutup FK }
  unit_induk { uuid unit_id FK
    uuid induk_id FK
    daterange berlaku }
  unit_pendahulu { uuid unit_id FK
    uuid pendahulu_id FK }
  jabatan { uuid id PK
    daterange berlaku
    varchar kode_tawqi UK "null unless it signs" }
  jabatan_nama { uuid jabatan_id FK
    varchar kode
    varchar nama
    daterange berlaku }
  jabatan_unit { uuid jabatan_id FK
    uuid unit_id FK
    daterange berlaku }
  garis_lapor { uuid jabatan_id FK
    uuid atasan_id FK
    daterange berlaku }
  orang { uuid id PK
    varchar jenis "pegawai | eksternal"
    varchar nama
    varchar email
    varchar ponsel
    varchar nip "required for pegawai"
    varchar nidn }
  orang_gelar { uuid orang_id FK
    varchar gelar_depan
    varchar gelar_belakang
    daterange berlaku }
  pemegang_jabatan { uuid id PK
    uuid jabatan_id FK
    uuid orang_id FK
    varchar status "definitif | plt | plh"
    daterange berlaku }
  ketidakhadiran { uuid id PK
    uuid pemegang_jabatan_id FK
    daterange berlaku }
  perubahan { uuid id PK
    varchar judul
    date tanggal_berlaku
    varchar presisi_tanggal "hari | bulan | tahun"
    varchar jenis_dasar "sk | bukti_lain | tidak_terdokumentasi"
    text keterangan_dasar
    varchar rute "persetujuan | catat_saja | impor"
    varchar status }
  item_perubahan { uuid id PK
    uuid perubahan_id FK
    int urutan
    varchar jenis
    jsonb isi }
  kebijakan_pelaksana { int batas_hari_plh
    daterange berlaku }
  koreksi { uuid id PK
    varchar tabel
    uuid baris_id
    varchar kolom
    text nilai_lama
    text nilai_baru
    text alasan
    timestamptz waktu }
  rute_persetujuan { varchar jenis_item
    uuid jabatan_sasaran FK "null: every position"
    uuid usul FK
    uuid pertimbangan FK "null: no Senate step"
    uuid putusan FK
    daterange berlaku }
  langkah_persetujuan { uuid perubahan_id FK
    int putaran
    int urutan
    varchar peran "usul | pertimbangan | putusan"
    uuid jabatan_id FK
    varchar keputusan "setuju | kembalikan | tolak"
    uuid pemegang_jabatan_id FK "capacity"
    boolean atas_nama
    text catatan
    text rujukan
    timestamptz waktu }
```

Every period table carries `perubahan_buka` and `perubahan_tutup` (shown once, on `unit_nama`, to keep the diagram readable). Every table has a UUIDv7 primary key (ADR-0004); keys of period tables are omitted from the diagram.

### Decisions in the schema

- **A unit's type does not change.** A section that becomes a faculty is a new unit that succeeds the old one (`unit_pendahulu`, ORG-06b): what a unit *is* decides its allowed parents, its positions, and its meaning in reports. See D2.
- **The root.** `aturan_induk` lists the allowed parent types of each type. A type without any rule is a root type; its unit has no parent rows. At most one root unit is valid on any date (the Foundation, ORG-02a).
- **One holding table for all statuses.** Plt and definitive holdings exclude each other on the same position; Plh holdings exclude only other Plh holdings (ORG-12). Two partial exclusion constraints express this.
- **`kode_tawqi` on the position, not over time.** Tawqi never reuses or changes a position code, so the column is plain, unique when present.
- **Persons are not versioned, except titles.** Name, email, phone, NIP change rarely and are corrected rather than changed; titles do change (a new doctorate) and are printed on documents (D1).
- **The acting policy** has its own period table. Its document-type rules (ORG-12d) wait for the Register and Decrees modules, where document types exist; until then the policy holds the Plh maximum only (D4).
- **Approval tables** (`rute_persetujuan`, `langkah_persetujuan`) were designed with the schema and built after the Access module (section 4).
- **Corrections** are a generic log: table, row, column, old and new value, reason. A correction is an `update` plus a `koreksi` row in one transaction (ORG-27).

### Where each invariant lives

| Rule | Requirement | Mechanism |
|---|---|---|
| Periods of the same fact do not overlap (name, parent, unit of a position, reporting line, titles) | ORG-04, ORG-05, ORG-07, ORG-07a, ORG-08 | Exclusion constraint per period table: `(owner_id with =, berlaku with &&)` |
| No two units share a code on the same date; same for positions | ORG-03, ORG-07 | Exclusion constraint `(kode with =, berlaku with &&)` |
| One definitive or Plt holder at a time; one Plh at a time | ORG-12 | Two partial exclusion constraints on `pemegang_jabatan` |
| Parent type allowed | ORG-02 | `AturanOrganisasi`, reading `aturan_induk` |
| No unit its own ancestor; no position reporting to itself | ORG-04, ORG-08 | `AturanOrganisasi`: a recursive query over the links, keeping the dates on which the whole chain holds |
| A period lies within its owner's validity (name within unit, holding within position) | ORG-04, ORG-14 | `AturanOrganisasi`: `owner.berlaku @> row.berlaku` |
| Names, parent, unit of a position cover their owner's whole validity | ORG-05, ORG-07a, ORG-24 | `AturanOrganisasi`, after the last item |
| A dissolved unit leaves nothing open after its end | ORG-06a, ORG-24 | Follows from containment: children, positions, holdings end within the unit |
| A Plh holding lies within an absence of the holder | ORG-12b | `AturanOrganisasi` |
| Only an employee holds a position with a Tawqi code | ORG-10b | `AturanOrganisasi` |
| Employee has NIP, email, phone | ORG-10 | `check (jenis <> 'pegawai' or (nip is not null and …))` |
| A change set's basis is stated | ORG-11a | `not null` on `jenis_dasar`, `keterangan_dasar`; no default |
| Term limit, Plh beyond the maximum | ORG-15, ORG-12c | Not constraints: warnings computed by queries (policy rules, R9) |

### Queries for a date

All "as of" questions (ORG-06, ORG-16 to ORG-19, ORG-20a) are range lookups `berlaku @> :tanggal` joined across the period tables; the tree is a recursive query over `unit_induk` restricted to the date. They are written once as SQL functions (for example `nama_unit_pada(unit_id, tanggal)` for ORG-19), so other modules ask the database rather than repeating the joins.

## 4. Approval steps (built after Access)

ORG-25a to ORG-25g, with ACC-16 from Access. Migration `V2026.12.10.7`.

### Routes as data

A route row says, for a kind of change item, which position proposes (*usul*), which position gives the Senate's consideration (*pertimbangan*, optional), and which position decides (*putusan*). A row may name a target position (`jabatan_sasaran`): it then applies only to items about that position, which is how appointing a KPS gets the Senate step while appointing a section head does not (ORG-25b). For an item, the row for its position wins over the row without one. An item kind with no row on the submission date refuses the submission (`rute_tidak_ada`); there is no fallback route.

Routes change through a change set like any other fact, with the item `tetapkan_rute`, so every route has an effective date and a basis, and a route change follows the route set for `tetapkan_rute` itself. The import route carries the routes of the statute for history.

The route of a change set is the union of its items' routes: every distinct proposing position, then every distinct considering position, then every distinct deciding position, one step each.

### Steps are fixed at submission

Submitting writes the steps as `langkah_persetujuan` rows of round (*putaran*) n. A route changed afterwards does not alter an approval in progress. Returning a change set closes the round and puts it back to draft; submitting again opens round n + 1 from the first step (ORG-25e). Earlier rounds stay as history.

States: `draf` → `diajukan` (submitted, first step pending) → `dalam_persetujuan` (at least one step approved) → `diberlakukan`; or `ditolak`, or `ditarik` (withdrawn by the proposer, from draft or during approval). A submitted change set is not a draft, so every edit is refused with `perubahan_bukan_draf`.

### Who acts, in which capacity

- The step is offered to whoever exercises its position on the day of the step (`jabatan_berwenang`, ACC-14): the holder, or the Plh while the holder is recorded absent (ORG-25c). The step records the holding through which they acted, so it reads "Plh. Ketua" (TS-47).
- A position held by someone who cannot sign in (the chair of the Foundation, an external person) is recorded by an organization data administrator on the holder's behalf, citing the document that carries the decision (Q9). The step records `atas_nama`.
- A Senate step cites the minutes (`rujukan`) whoever records it (ORG-25c).
- *Proposer* in ORG-25d and ORG-25f is the person who submitted the change set. They cannot act on any step of it (`pengaju_tidak_memutuskan`). Recording the Foundation's decree on its behalf is not acting: the Foundation decided, so the administrator who submitted may record it.
- Return and reject require a note (`catatan_wajib`), checked by the database.
- ACC-16: each step names one position, and a person exercises a position through one holding on a day, so the capacity of a step is never ambiguous. The choice of capacity is needed where one action can be done under several positions (signing, in the Decrees module).

### Enactment at the final approval (revises ORG-25a)

ORG-25a says an approved change set is enacted on its effective date. Implementing it showed two costs: enactment would run in a scheduled job, at night, with nobody to see a refusal (a change set enacted in the meantime may conflict with it), and every write needs an actor (Access design, section 3), which a scheduled job does not have. The final approval therefore enacts the change set in the same transaction. A future effective date still leaves every view before that date unchanged (ORG-25), so nothing is visible early. If the rules refuse the change set at that moment, the approval is refused with the rule, and the decider returns the change set with a note.

Confirmed by the product owner on 10 Dec 2026, for now: enactment at the final approval stays until operation shows a need for enactment on the effective date.

### Notifications

ORG-25f is met inside the application: a `pemberitahuan` row per person, listed on their notifications page and counted in the menu. The persons due to act on a step are those who exercise its position that day; for a step recorded on behalf of an external holder, the organization data administrators. Email goes through the group's notification service once the integration phase builds that client.

### Record-only route (ORG-25g)

A change set on the record-only route may contain only items about the Foundation: its unit, its positions, their holders and absences, and persons recorded for them. Anything else refuses enactment with `catat_saja_bukan_yayasan`. The Foundation is the unit of the root type (a type with no allowed parent).

## Design questions

| # | Question | Why it matters | Decision |
|---|---|---|---|
| D1 | *Found while designing.* Titles are printed in signature blocks and change (a new doctorate), but the requirements did not list persons among the facts with history. Keep titles over time? | Without it, a decree signed before the doctorate shows the new title (ADR-0005, rule 6) | Yes: `orang_gelar` with periods; other person fields are corrected, not versioned |
| D2 | Can a unit change its type, or does a change of type mean a new unit that succeeds the old one? | A type change would need its own history and re-checking of every parent and child | New unit, linked as successor |
| D3 | Draft items stored as typed JSON records, or one table per item kind? | JSON: one table, foreign keys checked only when applied. Tables: about twelve tables, foreign keys checked while drafting | JSON; every item is re-checked by the database when applied, and the preview runs on every save |
| D4 | The acting policy's document-type rules (ORG-12d) need document types, which arrive with the Register module. Keep only the Plh maximum in Module 1? | Avoids inventing document types in the wrong module | Yes; the rules are added with the Register module |

### Found while implementing

Running the scenarios against the services showed four gaps in the design. Each was closed in migration `V2026.12.10.5`; earlier migrations were already pushed and stay as they are.

| # | Gap | Found by | Change |
|---|---|---|---|
| D5 | The term-limit warning (ORG-15) needs to know which positions have a limit and how many terms | TS-25 | `jabatan.periode_maks`; null where the statute sets none |
| D6 | Proposing a Plh (ORG-12b) needs the statute's order of stand-ins, as data that can change | TS-26 | `urutan_plh`, a period table changed by the item `tetapkan_urutan_plh` |
| D7 | A change set had no lifecycle, and its items had no table | TS-33, TS-34 | `perubahan.status` (draf, diberlakukan, ditarik; approval states come with the Access module) and `item_perubahan` |
| D8 | A person's first titles need a change set as their basis (`orang_gelar.perubahan_buka`), but recording a person was not an item | Import of the dataset | Item `catat_orang`: a person is recorded in the change set where they first appear |

Services: `LayananPerubahan` (draft, preview, enact), `PenerapanItem` (items into period rows), `KueriOrganisasi` (everything as of a date, warnings, facts without a decree), `LayananKoreksi` (corrections, removals), `ImporSejarah` (the import route). Preview and enactment run the same code; preview runs in its own transaction and always rolls back.

## Glossary of names

| Name | Meaning |
|---|---|
| `jenis_unit`, `aturan_induk` | Unit type; allowed parent type |
| `unit`, `unit_nama`, `unit_induk`, `unit_pendahulu` | Unit; its code and name over time; its parent over time; units it succeeds |
| `jabatan`, `jabatan_nama`, `jabatan_unit`, `garis_lapor` | Position; its code and name; its unit; its reporting line, all over time |
| `orang`, `orang_gelar` | Person; titles over time |
| `pemegang_jabatan`, `ketidakhadiran` | Holding; absence of a holder |
| `urutan_plh`, `periode_maks` | Order of Plh stand-ins for a position; consecutive terms allowed |
| `perubahan`, `item_perubahan` | Change set; its items |
| `rute_persetujuan`, `langkah_persetujuan` | Approval route; approval step |
| `usul`, `pertimbangan`, `putusan` | Proposal, consideration (Senate), decision (Foundation): the three roles of a route |
| `putaran`, `atas_nama`, `rujukan` | Approval round; recorded on behalf of a holder who cannot sign in; document cited for the decision |
| `pemberitahuan` | Notification |
| `kebijakan_pelaksana` | Acting policy |
| `koreksi` | Correction log |
| `berlaku` | Validity period (`daterange`, half-open) |
| `perubahan_buka`, `perubahan_tutup` | Change set that opened, and that closed, a period row |
