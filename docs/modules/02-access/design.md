# Module 2: Access — design

Status: **decided by the analyst, 10 Dec 2026**, from `requirements.md` (reviewed the same day). Three gaps found while designing are decided below with the analyst's choice (A1 to A3); one of them changes a reviewed requirement and is recorded in `review.md` (R3). The product owner may overturn any of them.

The design answers four questions in order:

1. **Sign-in**: how a Google identity becomes a user of this application, and how tests sign in without Google.
2. **Authority**: how each request learns what the user may do.
3. **Audit trail**: how every row learns who wrote it without each service passing the user along.
4. **Schema**: the tables, and where each rule is enforced (ADR-0003).

## 1. Sign-in

Spring Security's OAuth2 client with one registration, `google`. The issuer is Google's in every installation; only the client id and secret are per installation, given in the environment with no default.

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as Application
  participant G as Google
  B->>A: GET /organisasi
  A-->>B: redirect /masuk
  B->>A: GET /oauth2/authorization/google
  A-->>B: redirect to Google
  B->>G: sign in
  G-->>B: redirect /login/oauth2/code/google
  B->>A: code
  A->>G: exchange code, ID token
  A->>A: LayananMasuk.terima(claims): admit or refuse (ACC-02 to ACC-05)
  A-->>B: session cookie, redirect to the page first asked for
```

`LayananMasuk` decides admission from the ID token's claims, in this order; the first failure refuses, records `masuk_ditolak` with the code, and sends the browser to `/masuk?ditolak=<code>`:

| Check | Refusal code |
|---|---|
| `email_verified` is true | `email_belum_terverifikasi` |
| `hd` claim and the email's domain both in `tatakelola.akses.domain` | `domain_tidak_diizinkan` |
| Account found by subject: its person's email equals the token's email | `akun_tidak_cocok` |
| No account for the subject: the email belongs to a person, the person is an employee, and that person has no account under another subject | `bukan_pegawai`, `akun_tidak_cocok` |
| The person is not blocked (A2) | `diblokir` |
| The first administrator's email, not an employee's, after an employee holds the system administrator role (A1) | `instalasi_berakhir` |

`bukan_pegawai` covers both "no person with that email" and "the person is external", so the page never reveals whether an email is recorded (ACC-03).

**Tests and development sign in through the same path.** A container of `mock-oauth2-server` stands in for Google: its login form takes a subject and the claims as JSON, so a test chooses the email, `hd`, and `email_verified` it wants. Tests start it with Testcontainers; `compose.yml` runs it for development on port 8181. There is no other way to sign in: no form login, no test-only filter (ACC-33).

### A1. An empty installation has no employees to sign in

*Found while designing.* ACC-02 admits only employees recorded in Organization, but a new installation has none until the administrator imports the history, which needs a signed-in administrator.

**Decision.** `tatakelola.akses.admin-awal` names the first administrator's email (ACC-15). While no employee holds the system administrator role, a sign-in with that email (verified, allowed domain) that is not an employee's is admitted to an *installation account* without a person, with both roles. Once an employee holds the role, the installation account is refused. If the configured email is an employee's, the installation account is linked to that person at sign-in. Whenever the configured person signs in and no one holds the system administrator role, the role is granted to them, recorded as granted by the installation's configuration. Every later grant goes through the pages.

*Revised while implementing (A4).* The first version ended the installation account as soon as any employee was recorded. The browser test of a failed import (Module 1, TS-02) showed the consequence: the import records employees, so the administrator who ran it was signed out on the next click, before seeing which change set stopped the import. What ends the bootstrap is the institution having its own system administrator, not having employees.

## 2. Authority

Rights are recomputed on every request (ACC-10). A filter placed before Spring's authorization filter loads the user (`Pengguna`) from the account id kept in the session:

- the person, refused if the person was removed, is no longer an employee, or is blocked (ACC-05): the session is invalidated and the browser sent to `/masuk?ditolak=<code>`;
- the session's age, ended after 12 hours (ACC-06; the 30-minute idle limit is the servlet session timeout);
- the roles held now.

Positions are not loaded per request: no action of this module or of Module 1 so far depends on them. They are read where a decision needs them (below).

The filter replaces the request's authentication with one carrying the roles as authorities, so URL rules use `hasAuthority`. The replacement is not saved to the session, so a role revoked at 10:00 is gone at 10:00. Cost: one query per request for roles and positions, acceptable at the institution's size.

**Positions with authority today** (ACC-11, Q1): a definitive or Plt holding valid today, unless the holder has an absence recorded for today; and a Plh holding valid today. Computed by the database function `jabatan_berwenang(orang, tanggal)`. Approval steps (Module 1, ORG-25c) will use it. Until then it is shown on the user's own page (`/saya`), which is also how the rule is tested.

**URL rules.**

| Paths | Who |
|---|---|
| `/masuk`, static assets, `/error`, `/actuator/health` | Anyone |
| `/perubahan/**`, `/impor/**`, `/jenis-unit/**`, correction and removal on `/organisasi/**` | `admin_organisasi` |
| `/akses/**` (roles, blocks, audit trail) | `admin_sistem` |
| Everything else (structure, units, persons, facts without a decree, `/saya`) | Any signed-in user |

Links and buttons a user may not use are not shown; the URL rule is what enforces it.

**Personal data on pages** (ACC-14, ACC-24). The person page shows mobile phone, NIP, and NIDN only to the person and to `admin_organisasi`; the list of persons no longer shows NIP. When `admin_organisasi` opens another person's page, `lihat_data_pribadi` is recorded.

**Capacity** (ACC-16, ACC-21). Every action in this module and in Module 1 so far is done by a role, and the role is the capacity recorded. Choosing between positions arrives with the approval steps, the first action done by a position.

### A2. Nothing records that an employee has left

*Found while designing.* ACC-05 refuses a person who is no longer an employee, but Organization records only the kind of person (employee or external), not when employment ends. Changing the kind would be a correction, which means "the record was wrong" (ADR-0005), not "the person left". Employment periods belong to HR (ORG-10), which the institution has not adopted yet.

**Decision.** The system administrator blocks sign-in for a person, with a reason, and may lift the block; both are recorded with who and when. A block is the Access module's own fact. When an HR application supplies employment periods, the end of employment refuses sign-in on its own, and blocks remain for other cases (suspension, a lost device). Recorded as review entry R3, since it changes how ACC-05 is met.

## 3. Audit trail

### Who wrote each row (ACC-20)

Every table of Module 1 and every new table gets four columns: `dibuat_oleh`, `dibuat_pada`, `diubah_oleh`, `diubah_pada`; the `oleh` columns reference `akun`. On insert the column default of `dibuat_oleh` fills them. SQL has no default for an update, so each update names its author with one shared fragment, `Pelaku.UBAH`; `TanpaPemicuTest` reads the source and fails on an update without it, and on a table without the columns.

The default and the fragment read the acting account from the setting `tatakelola.akun`. The application sets it on every connection it takes from the pool, from `Pelaku`, a holder filled per request by the authority filter. A write with no acting account is refused by the database (the column is not null): no default user (`CLAUDE.md`, no default values). Background work and tests name their actor explicitly with `Pelaku.sebagai(akun, ...)`.

```mermaid
flowchart LR
  f[Authority filter] -->|account id| p[Pelaku, per thread]
  p --> ds[DataSource wrapper:<br/>set_config on each connection]
  ds --> t[dibuat_oleh by column default,<br/>diubah_oleh by Pelaku.UBAH]
```

### What was done (ACC-21 to ACC-24)

`jejak` is the append-only log: time, account (null for a refused sign-in), email given (refused sign-ins only), capacity, action, the object's table and id, and a description written at the time of the action, with the names of that moment. No statement in the code changes or removes an entry, which `TanpaPemicuTest` checks. The database itself does not prevent it: a person with the database password can edit the trail. Closing that needs a database user for the application that may only insert and read this table; not done.

| Action | Recorded by |
|---|---|
| `masuk`, `masuk_ditolak`, `keluar` | `LayananMasuk`, the sign-out handler |
| `beri_peran`, `cabut_peran`, `blokir`, `buka_blokir` | `LayananAkses` |
| `berlakukan`, `impor`, `tarik` | `LayananPerubahan`, `ImporSejarah` |
| `koreksi`, `hapus_orang`, `hapus_jenis_unit` | `LayananKoreksi` |
| `lihat_data_pribadi` | Person page |

### Module boundary

Organization writes `jejak`, and its tables reference `akun`, yet Access depends on Organization for persons. To keep the module graph without cycles (`docs/03-modules.md`), the actor holder, the trail writer, and the connection setting are infrastructure in `bersama`, not Access code: Organization calls `bersama.Jejak`, never an Access class. In the schema, the audit columns of `orang` reference `akun`, which references `orang`: the one cycle, accepted because the audit columns are infrastructure that no Organization query reads.

### A3. Rows written before the audit trail

*Found while designing.* The audit columns are `not null`, but rows created by Module 1 before this migration have no recorded author.

**Decision.** The migration refuses to run on a database that already holds Module 1 rows, with a message saying to recreate it. Nothing has been deployed, so only developer databases are affected, and they hold invented data. Inventing an author for those rows, or allowing null, would make the trail claim less than it appears to.

## 4. Schema

Migration `V2026.12.10.6__akses.sql`.

```mermaid
erDiagram
  orang ||--o| akun : "signs in as"
  orang ||--o{ peran_orang : holds
  orang ||--o{ blokir_masuk : "blocked by"
  akun ||--o{ jejak : acts
  akun ||--o{ peran_orang : "grants, revokes"
  akun {
    uuid id
    varchar subjek "Google sub, unique"
    uuid orang_id "unique, null only for the installation account"
    boolean instalasi
  }
  peran_orang {
    uuid id
    uuid orang_id
    varchar peran "admin_organisasi, admin_sistem"
    timestamptz diberikan_pada
    uuid diberikan_oleh "null: installation configuration"
    text alasan_beri
    timestamptz dicabut_pada
    uuid dicabut_oleh
    text alasan_cabut
  }
  blokir_masuk {
    uuid id
    uuid orang_id
    timestamptz dari
    text alasan
    timestamptz sampai
    text alasan_buka
  }
  jejak {
    uuid id
    timestamptz waktu
    uuid akun_id
    varchar email
    varchar kapasitas
    varchar aksi
    varchar objek
    uuid objek_id
    text uraian
  }
```

### Where each rule lives

| Rule | Where |
|---|---|
| One account per subject, one per person | Unique constraints `akun_subjek_unik`, `akun_orang_unik` |
| Only the installation account has no person, and there is at most one | Check `akun_berorang`, partial unique index `akun_instalasi_tunggal` |
| One active grant per person and role; a revoked grant has who, when, why | Partial unique index `peran_aktif_tunggal`; checks `peran_dicabut_lengkap`, `peran_alasan_isi` |
| One active block per person, with a reason | Partial unique index `blokir_aktif_tunggal`; check `blokir_alasan_isi` |
| Every row knows who wrote it | Column default on insert, `Pelaku.UBAH` on update; not null refuses a row without author |
| The trail is never edited | No statement in the code changes it (`TanpaPemicuTest`) |
| Every entry names who acted: an account, the email of a refused sign-in, or the configuration | Check `jejak_pelaku` |
| A person who signed in is not removed as a mistake | Foreign key `akun_orang_id_fkey`, explained by `PenjelasPenolakan` |
| Grants and blocks only for employees | Service `LayananAkses`; the kind of person is Organization's column, checked when granting |

## Configuration

| Setting | Meaning | Default |
|---|---|---|
| `spring.security.oauth2.client.registration.google.client-id`, `client-secret` | From the institution's Google Cloud project | None; startup fails |
| `tatakelola.akses.domain` | Allowed domains, one or more (Q7) | None; startup fails |
| `tatakelola.akses.admin-awal` | Email of the first administrator (A1) | None; startup fails |
| Session idle timeout, maximum age | 30 minutes, 12 hours (Q4) | Fixed policy in `application.yml` |

## Pages

| Page | Path |
|---|---|
| Sign-in, with the refusal reason | `/masuk` |
| My access: roles, positions with authority today | `/saya` |
| Access of persons: list of roles and blocks; per person, grant, revoke, block, lift | `/akses`, `/akses/orang/{id}` |
| Audit trail: latest entries, filtered by person or action | `/akses/jejak` |

Every form, including those HTMX submits, carries the CSRF token (ACC-31); HTMX reads it from two `meta` elements in the layout. The Content Security Policy moves from its own filter into Spring Security's header configuration, unchanged (ACC-32). The session cookie is HttpOnly, Secure, and SameSite=Lax: Strict would drop the cookie on the redirect back from Google.

## Glossary of names

| Name | Meaning |
|---|---|
| `akun` | Account: a Google subject linked to a person |
| `subjek` | Google's stable identifier of an account (`sub` claim) |
| `instalasi` | The installation account, before persons exist (A1) |
| `peran_orang`, `peran` | Role grant; role |
| `blokir_masuk` | Block on signing in (A2) |
| `jejak`, `uraian` | Audit trail entry; its description |
| `pelaku` | The acting account of a request |
| `kapasitas` | Capacity an action was done in |
| `dibuat_oleh`, `diubah_oleh` | Created by, last changed by |
| `jabatan_berwenang` | Positions a person exercises on a date |
