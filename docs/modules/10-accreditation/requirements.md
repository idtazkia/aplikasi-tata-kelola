# Module 10: Accreditation — requirements

Status: **reviewed by the product owner, 12 Dec 2026.** The review is in `review.md` (R1 to R4); corrected against the sources while designing (R5).

## Sources

| Source | Used for |
|---|---|
| `rujukan/akreditasi/lam-infokom-iaps-2.1-checklist.json` (from the LAM's xlsx) | The evidence list of LAM INFOKOM IAPS 2.1, S1: 56 items in five criteria (K1 Budaya Mutu 25, K2 Relevansi Pendidikan 14, K3 Penelitian 7, K4 PkM 5, K5 Akuntabilitas 5); 30 items institution-wide, 26 per program. Each item: indicator code (1.a … 5.a), sub-criterion, indicator, evidence description. No scoring |
| `akreditasi/laminfokom-iaps-2.1/{si,ti}/instrumen-terakreditasi-*.xlsx` (the LAM's form, filled) | The 15 scored indicators of IAPS 2.1 with their keys: K1 a–e and K5 a score 4 if met, 1 if not; ratios score by bands (lecturers to students ≤ 1:60 → 4; doctorate share > 50% → 4; JFA > 30% → 4; research and publication per DTPR ≥ 1.0 → 4, PkM per DTPR > 1.0 → 4, and so on). A program above 200 is *Terakreditasi*, but the form states no weights, so the total cannot be derived from it. Evidence is linked by 35 Google Drive and 3–4 shortened links per program |
| `rujukan/akreditasi/lam-infokom-s1-{matriks-penilaian,led-template,lkps-template}.pdf`, `lam-infokom-naskah-akademik.pdf`, `lam-infokom-prosedur-baku.pdf`, SE 02/2026 and 03/2026 | IAPS 2.0 for the next full accreditation: 80 butir weighted out of 400 in six criteria plus external conditions, profile, and supplement, each criterion in PPEPP elements, rubric 1–4; ranks Unggul ≥ 361, Baik Sekali ≥ 301, Baik ≥ 200; 31 LKPS tables over TS-2..TS; LED chapters per criterion in PPEPP order. Process: submission in SALAM, desk assessment (AK) by two assessors, field assessment (AL) of three days ending in a berita acara, validation, plenary decision; from 2026 one cycle a year (Feb registration, May submission, Jun AK, Jul AL, Aug decision). The official 2.0 matrix contradicts itself (80 or 82 butir; some weights differ between its sections) |
| `perban-pt-13-2025-iaps-5.0.pdf`, `perban-pt-36-2025-iaps-5.1.pdf` | BAN-PT instruments, for the institution's accreditation and for programs no LAM covers |
| `registri/pemetaan-bukti.json`, `tools/typesetting/scripts/stage-submissions.py`, `tools/scripts/akreditasi/build_checklist_report.py` | Today's evidence mapping: 78 documents mapped to (program, criterion, item, slot) targets, 158 slot references; documents for the institution are mapped once per program. Staging copies the PDFs into folders; an item is *SELESAI* when its folder holds any PDF |
| `akreditasi/laminfokom-iaps-2.1/{si,ti}/CHECKLIST.md`, `CROSS-REFERENCE.md`, `DOCUMENT-TODO.md`, `OPERATIONAL-DATA-TODO.md`, `CATATAN-TINDAK-LANJUT.md` | Four status trackers kept by hand: 44 of 56 done; 0 done, 49 in progress; 82 of 82 unchecked; 32 not done. Working notes of 16 Aug 2026 with about ten open points |
| `akreditasi/rekap-pddikti/` | Computed evidence: student–lecturer ratio, doctorate share, JFA, cohort status, from a PDDikti snapshot of 18 May 2026 and the lecturer list |
| `kegiatan/2026-10-08-al-laminfokom-{si,ti}/` | The field assessment of 8 Oct 2026: assessors' assignment letter, rundown, signed berita acara with findings per criterion (TI: indicators and targets not adopted, SOTK without job descriptions), a draft follow-up table. It belongs to batch 1 of 2027, whose decision has not arrived |
| `akreditasi/sk/`, `tata-kelola/legalitas/historical-legal-status.md` | Decisions: institution BAN-PT 184/2026 *Terakreditasi* to 14 Apr 2027 (certificate only, the decree is missing); SI 296 (25 Jun 2026) and TI 286 (11 Jun 2026)/LAM-INFOKOM *Baik* to 31 Dec 2027 |
| `registri/dokumen-publik.json`, `tools/situs-akreditasi/` | The accreditation site: 106 documents, 104 public, 2 restricted and not uploaded (diplomas, UU PDP); grouped by category, not by item; a document's address is built from its sequence number and name, so renaming changes it |
| `akreditasi/ban-pt/led-2025/` | An empty folder tree for a BAN-PT LED by weighted section, and a plan of LED roles |
| Modules 4 (decrees, external decrees), 5 (activities, evidence, references, follow-ups), 6 (accreditation decisions per program and institution, PRG-31 to PRG-34, reminders), 8 (indicators, attainment), 9 (standards, audits, RTM, cycle report; checklist item structure) | What this module reuses |
| Decisions recorded ahead of this module: Access R1 (assessors have no account; they read exports on the accreditation site), `docs/03-modules.md` (instrument items state their evidence as audit checklist items do) | Constraints |

## Problem in the current records

- *Done* means "a PDF sits in the folder". K1 #25 counts as done from three unfilled template berita acara; K2 #34 from a disclosure that contradicts the register.
- Four trackers give four different counts, all edited by hand, and none is the record.
- The same document is listed in three registers under three id schemes; 36 of 78 mapped documents are published, 70 published documents are mapped to nothing.
- Evidence is a copy of a file, so it goes stale: the submitted forms link to Drive, the site's address changes with a rename, merged PDFs are rebuilt by hand.
- Twelve items per program have no evidence and K4 none at all, but nothing says whether that is a gap or structural (no cycle has run yet, CLAUDE.md gotcha 8).
- Figures disagree: the ratio target is 1:25–1:30, 1:25–1:35, or ≤ 1:60 depending on the file; the form claims 6 DTPR, the assessor counted 5.
- An assessment leaves a berita acara and nothing after it: findings are not follow-ups with owners and due dates.

## Actors

| Actor | Does |
|---|---|
| Whoever carries `penjaminan_mutu` (at STMIK the LPM) | Loads instruments, maps evidence, reviews items, prepares packages, records assessment events |
| Head of a program | Answers the program's items, reads its readiness |
| Owner of an evidence record | The unit or position that holds the activity, decree, or document cited (Modules 4, 5) |
| Administrator of organization data | Records accreditation decisions (Module 6) and external documents |
| Any employee | Reads instruments, readiness, and assessment events |
| Assessor | Has no account (Access R1); reads the package published on the accreditation site |
| An agent with a person's token | Loads instruments and the existing mapping; reads readiness |

## Glossary

| Term | Meaning |
|---|---|
| Instrument | A set of criteria and items published by an accreditor for a level and scheme, in a version (LAM INFOKOM IAPS 2.1, S1, *Terakreditasi*) |
| Item | A line of an instrument asking for evidence; institution-wide or per program |
| Scored indicator | An item, or group of items, with a scoring key and a weight; its score adds to the total |
| Accreditation round (*pengajuan*) | One accreditation of one unit under one instrument: submission, AK, AL, decision |
| Batch (*gelombang*) | Rounds under one instrument prepared together, sharing the institution-wide evidence and the period it covers (SI and TI, batch 1 of 2027) |
| Package | The evidence of one round as exported for assessors: per item, the cited records with permanent addresses |

## Requirements

### Instruments

- **AKR-01** An instrument records its accreditor (Module 6 `lembaga_akreditasi`), name, version, level, the scheme it serves, the rank thresholds of its total, and its criteria in order. Instruments are data: a new version is loaded, not coded.
- **AKR-02** An item records its number, criterion, indicator code, sub-criterion, indicator text, evidence description, scope (institution or program), and its evidence kind as audit checklist items do (QC-23): records of this application found by a named search, or a document held outside described for upload.
- **AKR-03** A scored indicator records its weight where the instrument states one, its scoring key (bands of a figure, met / not met, or a rubric read by a person), and the items it rests on. A figure comes from a Module 8 indicator (the ratio, the doctorate share, research per DTPR), so it has one definition and one value per period.
- **AKR-04** An instrument item may cite the standard statements and indicators that answer it (Module 8, Module 9): the item-to-statement mapping. An item no statement answers is listed.

### Evidence and readiness

- **AKR-10** Evidence for an item in a round is a list of references to records (`keputusan:`, `kegiatan:`, `dokumen:`, `pernyataan:`, `indikator:`, `temuan:`, `prodi:`, Module 5 A7), not a copy of a file. A document held outside is uploaded once as evidence of an activity and cited from there.
- **AKR-11** Institution-wide evidence is mapped once and appears in the package of every program round that uses the instrument.
- **AKR-12** Readiness of an item in a round is one of: *no evidence*; *evidence not final* (a cited activity incomplete, a decree not yet signed, a controlled document superseded); *to review* (every cited record final); *accepted* by the quality unit, with who and when (R1); *returned* with a note; *structurally absent* with a reason (no cycle has run yet), shown apart from gaps. Any change to the cited evidence returns an accepted item to *to review*.
- **AKR-13** A readiness report per round lists items by criterion with state, evidence, owner, and the estimated score of each scored indicator and of the total against the rank thresholds, labelled as an estimate (R2): band keys computed from figures, met / not met and rubric keys scored by the reviewer. A total is shown only when every scored indicator has a weight and a score; otherwise the report names what is missing (R5). Nobody edits a status by hand.
- **AKR-14** A figure used by a scored indicator shows its value, period, source, and the band it falls in; a figure with no value for the period is a gap, not a zero.
- **AKR-15** The program's head cites evidence for program items of the program's round; the quality unit for institution items and for any item; only the quality unit accepts or returns (R4).

### Rounds and assessment events

- **AKR-20** A round records the unit, instrument, accreditor, and its stages with dates: registration, submission, desk assessment, field assessment, decision. Each stage that produces documents is an activity of the quality unit (Module 5) with its artefacts (assignment letter, rundown, berita acara).
- **AKR-21** Findings of the desk and field assessments are recorded per criterion; a finding that needs action becomes a follow-up with owner and due date (ACT-40), as audit findings do.
- **AKR-22** A round ends with the accreditor's decision, recorded as an accreditation decision of Module 6 (PRG-31, PRG-34); its expiry reminders open the next round.

### Packages and the accreditation site

- **AKR-30** A package of a round is exported as files and an index: per criterion and item, the cited documents with permanent addresses built from record ids, not from names or sequence numbers. The export replaces `registri/dokumen-publik.json` and `registri/pemetaan-bukti.json` as the site's input (R3).
- **AKR-31** Each document in a package carries a zone, public or restricted; personal data (diplomas, identity cards) is never public (UU 27/2022 Ps. 65(2)). The decision of Access R1 holds: the site, not this application, serves assessors.
- **AKR-32** A package can be compared with the previous export: documents added, removed, changed (hash).

### Reading

- **AKR-40** *(changed 12 Dec 2026, in force with Module 13:)* Every employee reads instruments, rounds, stages, and decisions. Readiness, scores, findings, and the contents of a package are read as UI-35 and UI-36 state. Packages and restricted documents follow the readers of each cited record.
- **AKR-41** The state of a round and an item's evidence can be cited by reference (`akreditasi:<id>`), for the LED and for the quality cycle report.

### Starting data

- **AKR-50** LAM INFOKOM IAPS 2.1 (56 items, 15 scored indicators) is loaded from the checklist and the LAM's form; IAPS 2.0 (80 butir, weights out of 400) when the next full accreditation is prepared.
- **AKR-51** The 78 mappings of `pemetaan-bukti.json` are loaded as evidence of the rounds of SI and TI, each source file resolved to the record that holds it (decree, activity evidence, controlled document); a file with no record is reported, not loaded.
- **AKR-52** Two batches of SI and TI are recorded as archive: the one decided in June 2026 (296 and 286), and batch 1 of 2027 with its field assessment of 8 Oct 2026, berita acara and findings, left open until the decision arrives (R5). Which batch the 78 mappings belong to is settled when they are loaded.

### Test data

- **AKR-60** An invented instrument with both scopes, each evidence kind, a scored indicator of each key kind, and an item answered by no standard; no text of the LAM's instrument.

## Out of scope for this module

- Assessor accounts (Access R1).
- Writing the LED narrative; the application supplies references and figures the LED cites.
- LKPS tables whose data live in other applications (students, courses, finance, lecturers' workload): Q4.
- Submission to SALAM INFOKOM, SAPTO, or SIAGA portals (Integration phase).
- Building and deploying the accreditation site (Q5 decides what this module hands it).

## Questions for the product owner

| # | Question | Decision |
|---|---|---|
| Q1 | ~~Which instruments are loaded now?~~ | R4: IAPS 2.1 now; IAPS 2.0 and BAN-PT later as data (AKR-50) |
| Q2 | ~~Ready when final, or after acceptance?~~ | R1: final and accepted by the quality unit (AKR-12) |
| Q3 | ~~Estimate the score?~~ | R2: yes, labelled as an estimate (AKR-13) |
| Q4 | ~~LKPS tables~~ | R4: out of scope |
| Q5 | ~~How does a package reach the site?~~ | R3: the application's export replaces the site's registers (AKR-30) |
| Q6 | ~~Who answers program items?~~ | R4: program head and quality unit; acceptance by the quality unit (AKR-15) |
