# 4. Screens

Every page of the application as of 12 Dec 2026, from the controllers: 94 screens, 55 of them in the menu. Left out: the API, file downloads and previews, one address that only redirects (`/akreditasi/temuan/{id}`), and the error page.

This is the inventory the redesign started from. On 14 Dec 2026 every page was rebuilt (`07-redesign.md`): the addresses stayed, forms inside lists and records became procedures on pages of their own (`?aksi=`), long records got tabs, and *Daftar keputusan*, *Daftar kegiatan*, *Daftar kewajiban*, *Cari nomor*, and *Temuan rantai rencana* are now *Keputusan*, *Kegiatan*, *Kewajiban*, *Nomor naskah*, and *Temuan rencana*.

Titles are the Indonesian names a user sees, with *(rincian)* added here to tell a detail page from its list.

| Kind | Meaning | Number |
|---|---|---|
| list | Find a record and open it | 24 |
| detail | Read one record, act on it | 26 |
| form | Enter or edit | 21 |
| report | Answer a question from many records | 12 |
| reference | Lists that other pages choose from | 4 |
| task | What waits for the person signed in | 4 |
| import | Load existing data, mostly once | 3 |

The menu column marks screens with a menu entry; the others are reached from a list, a link, or the to-do list.

## Home and account

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| HOM-1 | Beranda | `/` | task | To-do list by urgency and the institution calendar | yes |
| HOM-2 | Masuk | `/masuk` | form | Sign in with the office Google account |  |
| HOM-3 | Akses saya | `/saya` | detail | Own positions, roles, and what they allow |  |
| HOM-4 | Pemberitahuan | `/pemberitahuan` | task | Messages from the application, marked as read | yes |
| HOM-5 | Token API | `/akun/token` | form | Own tokens for an agent | yes |

## Organization

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| ORG-1 | Struktur organisasi | `/organisasi` | list | Unit tree, positions and holders on a date | yes |
| ORG-2 | Unit | `/organisasi/unit/{id}` | detail | One unit: names, parent, positions, head, holders |  |
| ORG-3 | Orang | `/organisasi/orang` | list | Find a person | yes |
| ORG-4 | Orang (rincian) | `/organisasi/orang/{id}` | detail | A person's positions over time; personal data for the person and the administrator |  |
| ORG-5 | Fakta tanpa SK | `/organisasi/fakta-tanpa-sk` | report | Facts recorded without a decree | yes |
| ORG-6 | Tugas persetujuan | `/persetujuan` | task | Approval steps waiting for the person | yes |
| ORG-7 | Perubahan organisasi | `/perubahan` | list | Change sets and their state | yes |
| ORG-8 | Buat perubahan | `/perubahan/baru` | form | Start a change set |  |
| ORG-9 | Perubahan (rincian) | `/perubahan/{id}` | detail | Items, approval route, decide a step, enact |  |
| ORG-10 | Tambah item perubahan | `/perubahan/{id}/item/baru` | form | One change of unit, position, holder, body, or function |  |
| ORG-11 | Impor sejarah | `/impor` | import | Load the organization's history from a file | yes |
| ORG-12 | Jenis unit | `/jenis-unit` | reference | Unit types and the order they nest in | yes |
| ORG-13 | Tambah jenis unit | `/jenis-unit/baru` | form | New unit type |  |
| ORG-14 | Ubah jenis unit | `/jenis-unit/{id}/ubah` | form | Edit a unit type |  |

## Discrepancies

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| DQ-1 | Perlu dibereskan | `/masalah` | list | What is wrong or missing in the data, by kind and person responsible | yes |
| DQ-2 | Masalah (rincian) | `/masalah/rinci` | detail | Assign, close with a reason, open again |  |
| DQ-3 | Catat masalah | `/masalah/catat` | form | A problem the application cannot find |  |

## Register

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| REG-1 | Nomor naskah | `/register` | list | Search numbers by subject, issuer, date, state | yes |
| REG-2 | Nomor (rincian) | `/register/nomor/{id}` | detail | One number: document, state, file, corrections |  |
| REG-3 | Dokumen terkendali | `/register/dokumen` | list | SOP, forms, standards with their valid revision | yes |
| REG-4 | Alokasikan nomor | `/register/alokasi` | form | Reserve a number for a document written elsewhere | yes |
| REG-5 | Surat masuk | `/register/masuk` | list | Agenda of incoming documents | yes |
| REG-6 | Kode register | `/register/kode` | reference | Document types, classifications, issuers | yes |
| REG-7 | Impor register | `/register/impor` | import | Load hand-kept numbers | yes |

## Decrees

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| DEC-1 | Keputusan | `/keputusan` | list | Decrees the person may read, and drafts of their units | yes |
| DEC-2 | Keputusan (rincian) | `/keputusan/{id}` | detail | Text, decisions, relations, review, signing state |  |
| DEC-3 | Susun keputusan | `/keputusan/baru` | form | Start a draft | yes |
| DEC-4 | Draf keputusan | `/keputusan/{id}/ubah` | form | Write the draft: 10 sections, 17 forms |  |
| DEC-5 | Catat keputusan pihak luar | `/keputusan/eksternal` | form | Record a decree of the Foundation or the ministry | yes |
| DEC-6 | Impor arsip keputusan | `/keputusan/impor` | import | Load scanned decrees | yes |
| DEC-7 | Tautan arsip | `/keputusan/tautan` | form | Link change sets to archived decrees | yes |
| DEC-8 | Pemeriksaan Tawqi | `/keputusan/tawqi` | report | Holders here against signers in Tawqi | yes |

## Activities and evidence

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| ACT-1 | Kegiatan | `/kegiatan` | list | Activities by unit, type, period, completeness | yes |
| ACT-2 | Kegiatan (rincian) | `/kegiatan/{id}` | detail | Record, evidence, documents, follow-ups |  |
| ACT-3 | Daftarkan kegiatan | `/kegiatan/baru` | form | Register an activity | yes |
| ACT-4 | Ubah kegiatan | `/kegiatan/{id}/ubah` | form | Edit a planned activity |  |
| ACT-5 | Susun naskah | `/kegiatan/{id}/naskah/baru` | form | Write minutes, a report, a memo |  |
| ACT-6 | Naskah kegiatan | `/kegiatan/naskah/{id}` | detail | Draft, preview, signers' progress |  |
| ACT-7 | Tindak lanjut | `/tindak-lanjut` | list | Follow-ups by owner and deadline | yes |
| ACT-8 | Tindak lanjut (rincian) | `/tindak-lanjut/{id}` | detail | Close with what carried it out, reopen |  |
| ACT-9 | Laporan kegiatan | `/kegiatan/laporan` | report | Late, incomplete, without source, per unit | yes |
| ACT-10 | Jenis kegiatan | `/kegiatan/jenis` | reference | Activity types and required evidence | yes |

## Study programs

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| PRG-1 | Program studi | `/prodi` | list | Programs with permit and accreditation on a date | yes |
| PRG-2 | Program studi (rincian) | `/prodi/{id}` | detail | Proposal, submission, permit, accreditation, closure |  |
| PRG-3 | Catat usulan | `/prodi/baru` | form | Record a proposal | yes |
| PRG-4 | Akreditasi institusi | `/akreditasi-institusi` | detail | The institution's accreditation decisions | yes |
| PRG-5 | Laporan program studi | `/prodi/laporan` | report | Accreditations ending, revisions past due | yes |

## Strategy and indicators

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| STR-1 | Visi dan misi | `/strategi/vmts` | detail | Vision, mission, goals in force | yes |
| STR-2 | Rencana | `/strategi` | list | Plans: strategic, operational, units' yearly | yes |
| STR-3 | Rencana (rincian) | `/strategi/rencana/{id}` | detail | Versions of one plan |  |
| STR-4 | Versi rencana | `/strategi/versi/{id}` | detail | Statements, indicators and targets, findings as three tabs; 13 procedures on pages of their own |  |
| STR-5 | Jejak pernyataan | `/strategi/pernyataan/{id}` | report | From a statement up to its source and down to activities |  |
| STR-6 | Jejak kegiatan | `/strategi/kegiatan/{id}` | report | From an activity up to the vision |  |
| STR-7 | Indikator | `/strategi/indikator` | list | Indicators by responsible position | yes |
| STR-8 | Indikator (rincian) | `/strategi/indikator/{kode}` | detail | Definition, targets, report a value |  |
| STR-9 | Laporan capaian | `/strategi/capaian` | report | Targets against realization | yes |
| STR-10 | Temuan rencana | `/strategi/temuan` | report | Findings counted per plan and kind; suspected findings | yes |

## Quality cycle

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| QUA-1 | Standar mutu | `/strategi?jenis=standar` | list | The standards book and its versions | yes |
| QUA-2 | Monev | `/mutu/monev` | report | Judge deviations of the semester | yes |
| QUA-3 | Audit mutu internal | `/mutu/audit` | list | Audit plans per year | yes |
| QUA-4 | Rencana audit | `/mutu/audit/{id}` | detail | Auditees, teams, checklist, approval |  |
| QUA-5 | Audit unit | `/mutu/auditi/{id}` | form | Self-assessment, scores, findings, report |  |
| QUA-6 | Temuan audit | `/mutu/temuan` | list | Findings and the state of their correction | yes |
| QUA-7 | Temuan audit (rincian) | `/mutu/temuan/{id}` | detail | Accept or dispute, corrective plan, verification |  |
| QUA-8 | Survei kepuasan | `/mutu/survei` | list | Surveys and their results | yes |
| QUA-9 | Rapat tinjauan manajemen | `/mutu/rtm` | list | Management reviews | yes |
| QUA-10 | RTM (rincian) | `/mutu/rtm/{id}` | detail | Frozen inputs, decisions, follow-ups |  |
| QUA-11 | Laporan siklus | `/mutu/siklus` | report | The year's cycle, stage by stage | yes |

## Accreditation

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| ACR-1 | Pengajuan akreditasi | `/akreditasi` | list | Rounds and submissions | yes |
| ACR-2 | Buka gelombang | `/akreditasi/gelombang/baru` | form | Open a round of assessment |  |
| ACR-3 | Gelombang | `/akreditasi/gelombang/{id}` | detail | Institution-wide items and the submissions of a round |  |
| ACR-4 | Instrumen | `/akreditasi/instrumen` | list | Assessment instruments | yes |
| ACR-5 | Instrumen (rincian) | `/akreditasi/instrumen/{id}` | detail | Criteria, items, mapping to standards |  |
| ACR-6 | Pengajuan (rincian) | `/akreditasi/pengajuan/{id}` | detail | Readiness, score estimate, stages, findings |  |
| ACR-7 | Butir akreditasi | `/akreditasi/isian/{id}` | form | Cite evidence, accept or return it |  |
| ACR-8 | Paket akreditasi | `/akreditasi/paket/{id}` | detail | Contents of an export package; download |  |

## Obligations

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| OBL-1 | Kewajiban saya | `/kewajiban/saya` | task | Occurrences the person owns | yes |
| OBL-2 | Jatuh tempo | `/kewajiban/kalender` | list | Occurrences by period, unit, state | yes |
| OBL-3 | Kewajiban | `/kewajiban` | list | Recurring duties with source and owner | yes |
| OBL-4 | Kewajiban (rincian) | `/kewajiban/v/{kode}` | detail | Terms, versions, occurrences |  |
| OBL-5 | Tambah kewajiban | `/kewajiban/baru` | form | New recurring duty |  |
| OBL-6 | Jatuh tempo (rincian) | `/kewajiban/jatuh-tempo/{id}` | detail | One occurrence and the activity that meets it |  |
| OBL-7 | Laporan kewajiban | `/kewajiban/laporan` | report | Met, late, missed, per unit | yes |
| OBL-8 | Kalender dan hari libur | `/kewajiban/libur` | reference | Semester dates and holidays | yes |

## Integration

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| INT-1 | Permintaan naskah | `/permintaan` | list | Documents sent by other applications, failed deliveries | yes |
| INT-2 | Permintaan (rincian) | `/permintaan/{id}` | detail | One request and its outcome |  |

## System

| Id | Screen | Address | Kind | Purpose | Menu |
|---|---|---|---|---|---|
| SYS-1 | Akses | `/akses` | list | Accounts, roles, blocks | yes |
| SYS-2 | Akses orang | `/akses/orang/{id}` | detail | Grant or revoke a role, block sign-in |  |
| SYS-3 | Jejak audit | `/akses/jejak` | report | Who did what, when | yes |
| SYS-4 | Perekam kegiatan | `/akses/perekam` | form | Grant the recorder right for a unit | yes |
| SYS-5 | Aplikasi lain | `/akses/aplikasi` | list | Applications that use the API | yes |
| SYS-6 | Aplikasi (rincian) | `/akses/aplikasi/{id}` | detail | Keys, permissions, callback |  |

## Features without a screen

Every feature in [step 3](03-roles-and-features.md#features) has a screen, except the parts that happen outside on purpose:

| Part | Where it happens |
|---|---|
| Signing (F11, F14, F38) | Tawqi |
| Reading evidence as an assessor (F32) | Accreditation site |
| Answering a survey (F27) | The survey tool; only results are recorded |
| Approval of a standards book by the Foundation (F22) | On paper; its decree is recorded |

## What the list shows

- **Four task screens** answer the same question, "what do I have to do": HOM-1, HOM-4, ORG-6, OBL-1. ACT-7 does too, for the owner of a follow-up.
- **Twelve reports** are spread over eight groups. Someone who reads reports, such as the Ketua, has to know which module holds which.
- **Three import screens** serve the first weeks only, yet stand in the menu for good.
- **Two pages are very long**: DEC-4 and STR-4, with 17 forms each. PRG-2 has 12, QUA-4 has 9, ACT-2 and QUA-5 have 8 each.
- **One page serves two menu entries**: STR-2 and QUA-1 are the same list with a different filter.
