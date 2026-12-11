# Module 8: Strategy and indicators — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TS` (test, strategi). The service tests are `SkenarioStrategiTest`, one test per scenario named after its ID; the API by `ApiStrategiTest`; the pages by `StrategiUiTest` for what a page adds: a draft with its findings, the trace of a statement, the attainment report, a Renop's approval.

## Starting point

Module 1's fabricated history with its bodies and functions, Module 5's activity types, Module 6's programs. Added for this module:

- by change set dated 1 Jan 2027: the function `perencanaan` assigned to the Wakil Ketua I (Budi Contoh), scope the institution; the heads of the institution (Ketua, Rina Contoh), TI (KPS TI, Dedi Contoh), and SI (KPS SI, Sari Contoh, Plt) recorded;
- activity types `pkm` and `kunjungan_industri` in `src/test/resources/strategi/jenis-kegiatan-strategi.yaml`, each requiring a report (`laporan`);
- an invented chain in `src/test/resources/strategi/rantai-contoh.yaml`, recorded as drafts. None of its text is the institution's:

| Plan | Statements |
|---|---|
| VMTS of the institution | V (vision); M1 teaching, M2 research, M3 partnership; T1 graduates (from M1), T2 research output (from M2), T3 partners (from M3) |
| RIP 2024–2049 | F1 graduates (from T1), F2 networks (from T3); phases 1 (2024–2029) and 2 (2029–2034) |
| Renstra 2027–2031 | S1 graduates (from T1 and F1), complete branch; S2 partnerships (no link up: broken); programs P1.1 (from S1), P2.1 (from S2), P2.2 (from S2) |
| Renop of the institution 2027 | B1 certification workshop (from P1.1, Budi in charge, Q2); B2 industry visit (from P2.1, Q3); B3 alumni forum (from P2.1, dated 2028: outside the year) |
| VMTS of TI | V-TI (from V); M-TI1 (from M1); M-TI2 (from M2) |
| Renop of TI 2027 | B-TI1 lab certification (from B1); B-TI2 PkM with a partner (from P2.2) |

Indicators, invented:

| Code | Measures | Method | Aggregation | Targets in the Renstra |
|---|---|---|---|---|
| `IND-DOSEN` | Number of lecturers | Reported, count | Sum | none |
| `IND-SERTIFIKASI` | Lecturers certified, percent | Reported | Weighted by `IND-DOSEN` | 2027: institution 40, TI 40, SI 40 |
| `IND-PKM` | Community service activities | Computed: complete activities of type `pkm` | Sum | 2027: institution 2 |
| `IND-AKREDITASI` | Program accreditation rank | Computed: `akreditasi_prodi` | Minimum | 2028: institution Baik Sekali; TI Baik |
| `IND-MOU` | Jumlah MoU baru dengan mitra industri | Reported, count | Sum | 2027: institution 1 |
| `IND-MOU-TAHUN` | Jumlah MoU baru dengan mitra industri per tahun | Reported, count | Sum | none |
| `IND-CPL` | Attainment of TI K2024 CPL-07 | From SILINCAH | None | 2027: TI 70 |

The Renstra ties S1 to `IND-SERTIFIKASI` (IKU) and `IND-CPL` (IKU), S2 to `IND-MOU` (IKU). The institution's Renop 2027 sets `IND-SERTIFIKASI` 2027 to 45 (against the Renstra's 40). The trigram threshold is 0.6.

The clock stands at 1 March 2027 09:00, Jakarta, and moves where a scenario says so. Wati Contoh is the administrator of organization data; Fajar Contoh carries quality assurance; Eko Contoh is an employee with no role here.

## Plans and versions (STR-01 to STR-05; A1)

| ID | Scenario | Expected |
|---|---|---|
| TS-01 | The chain is imported | Six plans, each one draft version, with their statements, links, indicators, and targets |
| TS-02 | A `sasaran` in the VMTS; a second `M1` in the same VMTS; two versions of the Renstra in force on one date | Refused, each with its rule |
| TS-03 | The institution's VMTS is adopted by a decree (the Ketua's, effective 1 Mar 2027) signed in Tawqi | In force from 1 Mar 2027; the VMTS page shows it on that date and nothing on 28 Feb |
| TS-04 | Budi opens a revision of the VMTS: M2 reworded | A draft version 2 beside version 1, with the statements and links of version 1 copied; on 1 Mar the page shows version 1; codes V, M1–M3, T1–T3 kept |
| TS-05 | The draft revision is cancelled | Status `batal`, kept and readable; version 1 still in force |
| TS-06 | The current documents are recorded as `arsip`, adopted by an archive decree of 2024, with S2 unlinked | In force from the decree's date with its gaps listed; not refused |

## Links (STR-10 to STR-12)

| ID | Scenario | Expected |
|---|---|---|
| TS-10 | P1.1 linked to T1 (a goal, skipping the objective); M-TI1 linked to a mission of SI's VMTS; a link without its contribution statement | Refused, each with its rule |
| TS-11 | B-TI1 (TI's Renop 2027) linked to B1 (the institution's Renop 2027); then to a line of the institution's Renop 2028 | Accepted; refused (another year) |
| TS-12 | VMTS version 2 (M2 reworded) is adopted on 1 Apr 2027 | TI's link M-TI2 → M2 is stale and listed for re-confirmation in TI's VMTS; links to M1, M3, T1 to T3 from other plans are not (their texts did not change) |
| TS-13 | Dedi re-confirms M-TI2 → M2 against version 2 | The new link is confirmed against version 2, the old one kept; the finding is gone; M-TI2's text unchanged |

## Findings by query (STR-13, second tier)

| ID | Scenario | Expected |
|---|---|---|
| TS-20 | Findings of the Renstra draft | S2 without a link upward; nothing else on S1's branch |
| TS-21 | Findings of the institution's Renop 2027 draft | B3 dated outside the plan's year; `IND-SERTIFIKASI` 2027 set to 45 here and 40 in the Renstra: conflicting targets |
| TS-22 | Findings on targets | `IND-AKREDITASI` 2028: TI's target Baik is below the institution's Baik Sekali under the minimum rule; flagged |
| TS-23 | `IND-PKM` targets 2 in 2027 and 1 in 2028 (higher is better) | Target moving against the indicator's direction, flagged |
| TS-24 | An indicator entered without a method | Refused at entry (STR-20 requires it); an `arsip` indicator recorded without one is listed as a finding |
| TS-25 | P2.2 with no plan line in any Renop of 2027 once B-TI2 is removed from TI's draft | Listed at the institution, not at SI or TI (R3) |
| TS-26 | The clock moves to 5 Jan 2028; B2 had no activity in 2027 | B2 listed as a plan line without activity; `IND-MOU` 2027 without realization listed |

## Suspected findings (STR-13, third tier; STR-15; A5)

| ID | Scenario | Expected |
|---|---|---|
| TS-30 | Budi checks the Renstra draft | `IND-MOU` and `IND-MOU-TAHUN` filed as a suspected duplicate (similarity at or above 0.6), source `kemiripan` |
| TS-31 | P2.1 and P2.2 carry the same contribution text to S2 | Filed as `kontribusi_kosong` (copied) |
| TS-32 | Fajar dismisses the duplicate with the reason "the second counts renewals"; the check runs again | Not filed again; the dismissal shows who, when, why |
| TS-33 | `IND-MOU-TAHUN` is renamed; the check runs again | The dismissed finding is open again (the text changed) |
| TS-34 | An agent with Fajar's token files "S1 contradicts T1" through the API; one with Eko's token files the same | Filed with source `agen` and its reason; refused for Eko |
| TS-35 | Budi judges the agent's finding: accepted, then fixes S1's text | Status `diterima`; after the fix, the finding stays judged and the text change is shown beside it |

## Adoption (STR-14, STR-03; A6)

| ID | Scenario | Expected |
|---|---|---|
| TS-40 | A decree adopting the Renstra draft is sent to Tawqi while S2 is unlinked | Refused, listing the open findings |
| TS-41 | S2 linked to T3; TI's 2028 accreditation target raised to Baik Sekali and the `IND-PKM` 2028 target set to 2; the similarity check run and its suspected findings judged; the decree sent and signed on 15 Mar 2027 | The Renstra in force from the decree's effective date; the version it names is the one adopted |
| TS-42 | Dedi submits TI's Renop 2027; Sari (head of SI) tries to approve it; Rina (head of the parent, STMIK) returns it with "B-TI2 needs a partner"; Dedi submits again; Rina approves | Refused for Sari; returned with the note; then in force from the approval, without a decree |
| TS-43 | SI's Renop submitted while the institution has no head recorded on that day | Refused; the administrator is told once |

## Indicators, targets, realization (STR-20 to STR-25, STR-46; A2 to A4)

| ID | Scenario | Expected |
|---|---|---|
| TS-50 | An indicator without its aggregation rule; a weighted average without its weighting indicator | Refused, each with its rule |
| TS-51 | Dedi reports `IND-DOSEN` TI 2027 = 10 and `IND-SERTIFIKASI` TI 2027 = 50 citing an activity; Sari reports SI 6 and 25; a report with no evidence | Saved; saved; refused |
| TS-52 | Institution `IND-SERTIFIKASI` 2027 | 40.6 (weighted by 10 and 6), computed from TI and SI; against the Renstra target 40: met |
| TS-53 | SI's `IND-DOSEN` 2027 corrected from 6 to 8 with a reason | The earlier value readable with the reason; institution value 38.9; not met |
| TS-54 | Two `pkm` activities of TI in 2027, one complete, one with its report in draft | `IND-PKM` institution 2027 = 1; the value opens to the one activity counted |
| TS-55 | Wati closes period 2027 of `IND-PKM` on 10 Jan 2028; then the second activity's report becomes final, dated 2027 | The closed value stays 1 with its reference; the live figure for the period is not shown once closed |
| TS-56 | `IND-AKREDITASI` 2028 with TI Baik Sekali and SI Baik on 31 Dec 2028 (Module 6) | Institution value Baik (minimum); against Baik Sekali: not met |
| TS-57 | `IND-CPL` | Shows source SILINCAH and `TI K2024 CPL-07`; its 2027 value is reported by its person in charge with a file |

## Plan lines and activities (STR-40 to STR-43)

| ID | Scenario | Expected |
|---|---|---|
| TS-60 | An activity of the institution on 20 May 2027 cites B1 as its source | Saved; B1's page lists it with its completeness |
| TS-61 | An activity cites a plan line of a draft Renop; one starting in 2028 cites B1 (2027) | Refused, each with its rule |

## Canonical text and trace (STR-30, STR-51, STR-52)

| ID | Scenario | Expected |
|---|---|---|
| TS-70 | The VMTS page on 15 Mar and on 15 Apr 2027 | Version 1, then version 2 (M2 reworded); printable |
| TS-71 | The curriculum file of TI and the controlled document of the Renstra are recorded as quoting M2; VMTS version 2 is adopted | Both listed for re-issue on version 2's page |
| TS-72 | The trace of S1 | Up: T1, F1, M1, V; down: P1.1, B1, B-TI1, `IND-SERTIFIKASI` and `IND-CPL` with target and realization per year, the activity of TS-60 with its evidence |
| TS-73 | The trace from the activity of TS-60 | Up to B1, P1.1, S1, T1, M1, V |
| TS-74 | The attainment report 2027 | Per indicator and unit: target, realization, met or not, method; `IND-MOU` without realization shown as such |

## Rights (A7)

| ID | Scenario | Expected |
|---|---|---|
| TS-80 | Budi (`perencanaan`) and Wati (administrator) edit the Renstra draft; Dedi edits it | Saved; saved; refused |
| TS-81 | Dedi edits TI's Renop draft and TI's VMTS draft; Budi edits TI's Renop draft | Saved; refused (the unit's head maintains it) |
| TS-82 | Eko reads every plan, the findings, and the attainment report | Allowed; no edit control shown |

## Agent API (STR-15, STR-60)

| ID | Scenario | Expected |
|---|---|---|
| TS-90 | `GET` a version with Eko's token | Its statements, links with contributions, indicators, targets, and findings |
| TS-91 | The chain of the starting point entered through the API with Budi's token, with `arsip` | Same result as TS-01, versions marked `arsip` |
| TS-92 | The guide `docs/api/strategi.md` | Names every endpoint the controller serves |
