# Module 6: Study programs — requirements

Status: **draft, 11 Dec 2026**, for review by the product owner. Questions are at the end.

## Sources

| Source | Used for |
|---|---|
| Architecture notes of the institution, §3.3.3 "Prodi lifecycle" (decision 10 Dec 2026) | Four stages (proposal, submission, operation, closure); a program becomes a unit of the organization tree only when its permit takes effect; transfer from another institution as a second origin |
| `docs/01-vision-and-scope.md` (scope change 10 Dec 2026) | Opening and closing programs is routine; the dossier needs a permanent home as evidence |
| `struktur.json` and `proyek/perubahan-bentuk-ut/prodi-usulan/` in the document repository | Seven programs: SI and TI active; AI, Bisnis Digital, DKV, Film dan Televisi, Manajemen Bisnis Syariah proposed for Universitas Tazkia |
| `proyek/perubahan-bentuk-ut/siaga/RUNBOOK.md` | Submissions through the ministry portal SIAGA (Perubahan Bentuk PTS): AI `bp` 38262, Bisnis Digital 16708, DKV 16706, each with curriculum forms 1.1 to 1.5 and lecturer data; Film dan Televisi not yet submitted |
| `tata-kelola/legalitas/historical-legal-status.md` and the decrees beside it | The programs' legal history: permit 72/D/O/2003 (STMIK Samudra Bitung, both programs), transfer of management 918/E/O/2023, change of name and location 933/E/O/2023, minimum accreditation 078 and 090/SK/LAM-INFOKOM/Ak.Min/2024 |
| `akreditasi/sk/` | Program accreditation: SI 296/SK/LAM-INFOKOM/Ak.S/S/VI/2026, TI 286/SK/LAM-INFOKOM/Ak.S/S/VI/2026, both *Baik*, valid from June 2026 to 31 Dec 2027, each declaring the previous LAM decree void |
| `proyek/perubahan-bentuk-ut/studi-kelayakan/` | The feasibility study, one chapter per proposed program |
| Module 1 (units with types, change sets), Module 4 (external decrees, decree relations), Module 5 (activities, evidence, artefact lists, agent API) | Where the program's unit, its permit and accreditation decrees, and its dossier documents live |

## Problem in the current records

- A program's state is spread over a narrative file, a decree folder, a project folder, and the repository's instructions. They disagree: the instructions still describe the LAM INFOKOM accreditation of SI and TI as in progress, while both decrees were issued in June 2026.
- Expiry dates are not tracked. Both program accreditations end on 31 Dec 2027; the institution's accreditation certificate ends on 14 April 2027. Nothing reminds anyone, and re-accreditation takes months.
- The proposal dossiers live in a project folder (`proyek/perubahan-bentuk-ut/`) that ends with the conversion project, while the ministry asks for revisions afterwards, accreditation asks for founding documents, and the next proposal reuses the last.
- The portal ids of the SIAGA submissions are recorded only in the repository's instructions and a runbook. What the ministry asked to revise, and what was answered, is not recorded.
- A program is a unit of the organization tree (Module 1), but nothing connects the unit to the permit that created it or to its accreditation.

## Actors

| Actor | Does |
|---|---|
| Administrator of organization data | Records programs, proposals, submissions, permits, accreditation decisions, and closures (see Q1) |
| Proposal team (named per proposal) | Assembles the dossier: documents, curriculum reference, proposed lecturers |
| Head of a program (the official exercising the program unit's head position, ORG-07d) | Reads the program's record; is told when its accreditation nears expiry |
| Quality assurance unit (LPM) | Is told when an accreditation nears expiry; prepares re-accreditation (Module 10) |
| Any employee | Reads the list of programs with their status, permit, and accreditation |
| An agent with a person's token (Module 5, ACT-80) | Enters the archive: existing programs and past submissions |

## Glossary

| Term | Meaning |
|---|---|
| Program (*program studi*, prodi) | A course of study at one level (*jenjang*: D3, S1, S2, S3, profesi) with a name from the national nomenclature, from proposal to closure |
| Nomenclature | The program name, its scientific cluster, and the graduate's degree title as listed in Permendikbudristek 16/2024 |
| Proposal | The internal process up to the decision to submit: rationale, feasibility study, curriculum, proposed lecturers, required documents |
| Dossier | The documents of a proposal and of its revisions, as the ministry's form asks for them |
| Submission | The proposal sent through a ministry portal (SIAGA), with the portal's id, and the revisions the ministry requests |
| Permit (*izin penyelenggaraan*) | The ministry's decree allowing the program to operate; from its date the program is a unit |
| Accreditation decision | A decree of the accreditor (a LAM, or BAN-PT) giving the program a rank (*peringkat*) for a period |
| Teach-out | The period after intake stops during which enrolled students finish or transfer |

## Requirements

### The program

- **PRG-01** A program is recorded once, from its proposal or from its operating state at installation, with: level, name from the nomenclature, degree title, scientific cluster, origin (new proposal, existing at installation, transferred from another institution), and the unit it belongs to once operating (Module 1).
- **PRG-02** The program's stage is derived from its dated facts, never set by hand: *usulan* (proposal recorded), *diajukan* (submitted), *beroperasi* (permit in effect), *penutupan* (closure decree in effect, students remaining), *ditutup* (unit dissolved). A refusal ends a proposal as *ditolak*.
- **PRG-03** Name, degree title, and level changes are dated and carry the decree that made them; the program's name on a past date is the name in force then.
- **PRG-04** The PDDikti program code is recorded when assigned and is unique among programs.

### Proposal and dossier

- **PRG-10** A proposal records the planned parent unit (which may not exist yet, such as a faculty of the future university), the rationale, the proposal team, and the decision to submit with its date and the decree or minutes that took it.
- **PRG-11** The dossier is a set of documents, each of a kind from a list the administrator maintains per portal form (for SIAGA: feasibility study, curriculum forms 1.1 to 1.5, lecturer statements, and so on). A document is stored as evidence (Module 5, ACT-20): by hash, with its state, superseded by a newer version, never replaced.
- **PRG-12** The curriculum is referenced, not copied: the path of its source and the tag or commit of the document repository from which the submitted PDFs were built.
- **PRG-13** Proposed lecturers are persons of Module 1 with the role they are proposed for. Their personal documents (identity card, diplomas) are not stored here; the dossier records that they were submitted (see Q4).

### Submission and revisions

- **PRG-20** A submission records the portal, the portal's id (`bp` id for SIAGA), the date, and who submitted.
- **PRG-21** A revision request from the ministry records its date, what it asks, and its deadline; its answer records the date and the dossier documents changed. A request past its deadline without an answer is reported.
- **PRG-22** The outcome is the permit decree (recorded as an external decree, Module 4) or a refusal letter (agenda of incoming documents, Module 3).

### Operation

- **PRG-30** When the permit takes effect, a change set of Module 1 founds the program's unit (type *prodi*) under its parent from the permit date, with the permit decree as its basis. The program record links to that unit.
- **PRG-31** Accreditation decisions are recorded in order: accreditor, decree number, rank, valid from, valid until, and the decision it replaces. Each is an external decree (Module 4). The program's accreditation on a date is the decision in force that day.
- **PRG-32** An accreditation nearing its end is reported to the program's head and to LPM, once at each lead time the administrator sets (see Q3). An expired accreditation without a newer decision is reported to the administrator.
- **PRG-33** The accreditor responsible for a program is recorded (LAM INFOKOM for SI and TI), with its validity, since a program may move between accreditors.

### Closure

- **PRG-40** Closure records the closure decree, the date intake stops, and the teach-out plan (transfer arrangements, the expected end). The count of remaining students is entered by hand until the academic system provides it (integration phase).
- **PRG-41** The program's unit is dissolved by a change set when the last student has left; the program then reads *ditutup*. Its record, dossier, and accreditation history remain.

### Reading and reports

- **PRG-50** Every employee reads the list of programs with stage, permit, accreditor, accreditation rank and validity, and head of program, on any date.
- **PRG-51** A report lists, for a date range: accreditations ending, revision requests open, proposals without a decision, and programs in teach-out.
- **PRG-52** The state of a program record can be cited by reference (`prodi:<id>`), as other records are (Module 5, ACT-53), for accreditation (Module 10).

### The archive

- **PRG-60** The existing programs and submissions are entered through the agent API (Module 5, ACT-80): SI and TI with the permit of 2003, the change of name and location of 2023, and their accreditation decisions of 2024 and 2026; AI, Bisnis Digital, and DKV with their SIAGA ids and submitted dossiers. Film dan Televisi and Manajemen Bisnis Syariah are entered as proposals not yet submitted.

## Out of scope for this module

| Item | Where |
|---|---|
| Curriculum content, courses, and RPS | The document repository until the academic system takes them |
| Filling the ministry portal | The SIAGA scripts of the document repository; this module records what was submitted |
| Student counts, intake quotas, enrollment | SIAKAD (SILINCAH); read in the integration phase |
| Accreditation instruments, readiness, LED and LKPS | Module 10 (Accreditation) |
| Accreditation of the institution itself (BAN-PT) | See Q6 |

## Questions for the product owner

| # | Question | Proposed answer |
|---|---|---|
| Q1 | Who records program records, submissions, and accreditation decisions? | The administrator of organization data, as for decrees; the proposal team attaches dossier documents to its own proposal |
| Q2 | Is a proposal's dossier kept as a Module 5 activity (one activity per proposal, the required documents as its artefact list), or in a dossier store of its own? | A Module 5 activity of a new type, so evidence, states, supersession, the agent API, and readers are reused; the submission and revisions are records of this module that point to it |
| Q3 | How long before an accreditation ends should the head of program and LPM be told? | 18 and 12 months, then 6: a LAM process (submission, desk evaluation, field assessment) takes most of a year |
| Q4 | Who reads a dossier? It names proposed lecturers and refers to their personal documents | The proposal team, the administrator, LPM, and the officials of the program's parent unit; personal documents stay in the HR records and are never uploaded here |
| Q5 | For a program transferred from another institution (the planned absorption under the Ministry of Religious Affairs), what must the record hold beyond origin and transfer decree? | The previous institution, its permit, its accreditation in force at transfer, and the students transferred, entered by hand |
| Q6 | Does this module also hold the institution's own accreditation (BAN-PT: 184/SK/BAN-PT/AK.S/2.0/PT/IV/2026, certificate until 14 April 2027)? | Yes, as an accreditation decision of the institution unit with the same reminders, since its expiry comes first |
