# Module 5: Activities and evidence — requirements

Status: **reviewed by the product owner, 11 Dec 2026.** The review is in `review.md`: internal documents issued here and signed in Tawqi, documents for the government signed by hand (R1), a recorder role per unit (R2), evidence read by the unit and the participants (R3), follow-ups kept here and tracked to closure (R4) by their owner without verification (R5), recording through an agent instead of reading files in the application (R6).

## Sources

| Source | Used for |
|---|---|
| `kegiatan/` in the institution's document repository: 7 activities (three benchmarking visits 2024, meeting minutes 2025, RTM 20 May 2026, two LAM INFOKOM field assessments 8 Oct 2026) | What an activity holds: incoming files (assignment letter, rundown), outgoing files (participant list), results (signed berita acara, statement letters, photos), and a summary of findings |
| `mutu/siklus/<year>/` (AMI report, RTM minutes, satisfaction survey report) and `tridharma/` | Records of recurring activities, filed by function instead of by activity |
| `registri/pemetaan-bukti.json`: 78 hand mappings of a document to accreditation slots, 5 of them from `kegiatan/` | How evidence is staged today: a file is present or absent; its state is not checked |
| Architecture notes of the institution (§3.3 "Activities, evidence, records, reminders", §9 S2 traces) | Activity held by a unit on a date, linked to what it executes; evidence with state and hash; required artefacts per activity type; completion deadline; follow-ups; breaks reported, not hidden |
| Module 1 (units, positions, holders on a date), Module 2 (roles, audit, notifications), Module 3 (file storage by SHA-256, incoming-document agenda, numbers), Module 4 (decrees, readers per decree) | Who holds an activity, who records it, where files live, what a numbered document attached as evidence is |

## Problem in the current records

- Evidence is assembled before an assessment. Files are filed by function (`mutu/siklus/`, `tridharma/`, `kegiatan/`), so the invitation, attendance list, minutes, and report of one activity are not found together.
- A file's presence is taken as evidence. The three benchmarking berita acara of 2024 were generated from a template and never completed: date, participants, and discussion are still placeholders. They are staged for LAM INFOKOM K1 #25, which the checklist marks done, while the 35-page grant report that records the visits is not staged at all.
- What an activity executes is cited as text. Each benchmarking berita acara cites a Renstra strategy that the Renstra does not contain.
- What changed after an activity is not recorded. After the benchmarking visits nothing shows what changed in the institution's SPMI; RTM decisions are written in minutes only.
- Nobody is told when an activity's records are missing. Records are collected, if at all, when an assessment asks for them.

## Actors

| Actor | Does |
|---|---|
| Recorder of a unit (R2): the officials exercising a position in the holding unit or a unit above it, the administrator, and persons granted the recorder role for that unit | Registers the unit's activities, attaches evidence, records follow-ups |
| Head of the holding unit (the official exercising the unit's head position, ORG-07d) | Is told when an activity of the unit is overdue |
| Administrator of organization data | Maintains activity types and artefact kinds; records on behalf of any unit; enters the archive through an agent (ACT-60) |
| Any employee | Reads activity records; reads evidence where named as a participant (R3) |
| Owner of a follow-up (the official exercising the named position) | Closes the follow-up with what was done |
| Signers of an internal document (officials, by position) | Sign or reject in Tawqi, in any order |
| Tawqi | Signs internal documents; reports the final outcome by webhook and each signer's status on request |

## Glossary

| Term | Meaning |
|---|---|
| Activity (*kegiatan*) | Something a unit holds on a date or over a date range: a meeting, a visit, an audit, an assessment, a training |
| Holding unit | The unit responsible for the activity (Module 1); one per activity |
| Activity type | A closed list (benchmarking, RTM, AMI, rapat, asesmen lapangan, …) stating the artefacts an activity of that type must have and the days allowed to complete them |
| Artefact kind | A closed list of the records an activity produces: undangan, surat tugas, daftar hadir, notulen, berita acara, laporan, foto, rekaman, surat masuk, materi |
| Evidence (*bukti*) | One file, or one reference to a numbered document or an incoming document, attached to one activity as one artefact kind |
| Evidence state | `draf` or `final`; a signed document is `final` and carries its signature. Only final evidence counts |
| Source (*dasar*) | What the activity executes: a plan line (Module 8), an obligation (Module 7), or an external source (grant, regulation, invitation, partner request, external assessment) |
| Follow-up (*tindak lanjut*) | An action an activity's outcome requires (a recommendation, a meeting decision), with an owner and a due date, closed by a later activity or a decree |
| Complete | Every required artefact of the activity's type has final evidence |

## Requirements

### The activity

- **ACT-01** An activity records: holding unit, type, title, start and end date (one day when they are equal), place, mode (on site, online, hybrid), a description, and the person in charge. The unit and person are records of Module 1, not text.
- **ACT-02** An activity names its sources: zero or more plan lines (once Module 8 exists), obligations (once Module 7 exists), and external sources. An external source has a kind and a reference, and may point to an incoming document of the agenda (REG-30) or a decree (Module 4). An activity with no source is recorded and reported (ACT-50), not refused.
- **ACT-03** An activity is registered by its holding unit before it starts or on its start date. Registered later, it needs a reason, and the late registration is reported (ACT-50).
- **ACT-04** Statuses: `direncanakan` (registered, not started), `terlaksana` (start date reached), `batal` (cancelled, with a reason). Whether an activity is complete is computed from its evidence (ACT-20), not stored. A cancelled activity keeps its evidence and is excluded from completeness reports.
- **ACT-05** Dates, unit, and type can be corrected while the activity is `direncanakan`; afterwards a correction records who, when, and why, as Module 1 corrections do.

### Types and artefacts

- **ACT-10** Activity types and artefact kinds are closed lists maintained by the administrator, with history: a code in use is never deleted or given another meaning; it is closed with an end date.
- **ACT-11** An activity type lists its artefacts, each as required or optional, and the number of days after the end date by which the required ones must be final. Changing a type's list applies to activities registered afterwards; an activity keeps the list it was registered with.
- **ACT-12** The lists start with (R4): rapat (undangan, daftar hadir, notulen); RTM (undangan, daftar hadir, notulen, berita acara; follow-ups expected); AMI (surat tugas, laporan; follow-ups expected); benchmarking (surat tugas, berita acara, laporan, foto); asesmen lapangan (surat masuk, berita acara; follow-ups expected); pelatihan and kuliah tamu (undangan, daftar hadir, laporan, foto). Seven days to complete; fourteen for AMI and external assessments.

### Evidence

- **ACT-20** A file is stored once, under its SHA-256, in the storage of Module 3; the record keeps the hash, original name, media type, size, who attached it, and when. A file is never replaced: a newer version is a new evidence record that supersedes the earlier one, which stays visible as superseded.
- **ACT-21** Evidence is `draf` or `final`. A document file is marked final by a person who has read it, and marking it final records what the document says (ACT-82): its date, the number printed on it, who signed it, and a summary. The application does not read the file's text; no placeholder check (R6). Photos and recordings are final when attached.
- **ACT-22** A numbered document issued or recorded in this application (a decree of Module 4, a number of Module 3 with its signed file) and an incoming document of the agenda (REG-30) are attached by reference, not uploaded again. Their state follows the source: a decree in force or a set number with its signed file is final; a draft or a cancelled number is not.
- **ACT-23** Evidence belongs to exactly one activity. The same file needed by two activities (a joint report) is attached to each; the hash shows that both are the same file.

### Completeness and deadlines

- **ACT-30** An activity is complete when every required artefact of its type has final evidence that is not superseded. The activity page shows each artefact with its state.
- **ACT-31** An activity past its end date plus the type's days and not complete is overdue. The head of the holding unit is notified on the day it becomes overdue (in-app, as approval tasks are), and the administrator sees every overdue activity.

### Follow-ups

- **ACT-40** A follow-up is recorded on the activity that produced it: what must be done, the owning position (Module 1), and a due date. The owner is whoever exercises that position on a given day, so a follow-up survives a change of holder.
- **ACT-41** A follow-up is closed by its owner, or by the administrator on their behalf, with a note and a reference to the activity, decree, or controlled-document revision (REG-31) that carried it out. Past its due date and still open, it is reported, and its owner is notified.
- **ACT-42** AMI findings and accreditation findings are follow-ups with more fields; Modules 9 and 10 extend this record instead of keeping their own (R4).
- **ACT-43** A follow-up is tracked to closure (R4): it stays open, and listed, until its owner closes it citing what carried it out (ACT-41). Closing needs no verification by another person (R5). A follow-up closed in error is reopened by its owner or the administrator with a reason. Every state change keeps who, when, and why.

### Reading and reports

- **ACT-50** The application lists, per unit and period: activities without a source; activities registered late; overdue activities; evidence in draft; follow-ups past due; activities with no follow-up where their type expects one (RTM, AMI, external assessment).
- **ACT-51** Every employee reads an activity's record: title, unit, dates, sources, completeness, follow-ups. Evidence files are read by the holding unit's officials and recorders, the administrator, and the persons named as participants (R3), and the persons carrying quality assurance for the holding unit (Module 1, ORG-09e; added 11 Dec 2026 with Module 6 design A3); Module 10 adds assessors during an assessment.
- **ACT-52** Every registration, correction, cancellation, attachment, change of state, and follow-up action is in the audit trail with its actor and capacity (ACC-21).
- **ACT-53** An activity, a follow-up, and a piece of evidence each have a stable reference that other modules' records cite (an audit self-assessment answer, an accreditation item). A citation shows the record's current state (complete, final, superseded, cancelled) when read, not a copy taken when cited, so no one uploads a screenshot or export of a record this application holds (`docs/03-modules.md`, decisions recorded ahead of their module).

### The archive

- **ACT-60** The activities in `kegiatan/` and the records in `mutu/siklus/` are entered once through the agent API (ACT-80), by an agent that reads each folder and file and states each file's state and content (R6). The 2024 benchmarking berita acara are entered as `draf`, since they still hold placeholders. A file whose activity cannot be told (a stand-alone report) is entered as an activity of its own, marked as reconstructed from the archive.

### Internal documents (R1)

- **ACT-70** A document of an activity is either internal or for the government. An internal document (undangan, surat tugas, notulen and berita acara of internal meetings) is issued here and signed in Tawqi. A document that must be legally accepted by the government or an external body (a report to the ministry, a statement for an accreditor, a berita acara signed with external parties) is signed by hand, scanned, and attached as evidence (ACT-20): Tawqi is not a certified electronic certificate provider (PSrE). The artefact kind states the default; the recorder chooses per document when drafting.
- **ACT-71** An internal document is drafted from a template per artefact kind, rendered with the institution's letterhead as decrees are (DEC-17: generic template in this repository, letterhead in the installation repository). Names, titles, and positions come from Module 1 as of the date set, not typed (DEC-02).
- **ACT-72** Signers are positions, one or more, each with its signature box. Each must have a Tawqi code, be exercised on the day of submission, and be ready in Tawqi (DEC-11); the acting policy applies: a Plt signs, a Plh signs no activity document (revised 11 Dec 2026: Tawqi holds one holder per position and has no Plh; making the Plh the holder would end the definitive holder and reject their waiting documents). One signer is submitted as `SINGLE`, two or more as `ANY_ORDER`. Every box is sized to hold the QR code, since it is drawn in whichever box is signed first.
- **ACT-73** A document whose kind is numbered takes its number from Module 3 when it is set (undangan, surat tugas, berita acara: `S`, `ST`, `BA`); notulen carry no number. The number is allocated when the document is submitted for signing, as for decrees (DEC-10).
- **ACT-74** While a document waits, its page shows each signer's status and time, read from Tawqi. Signed by all, it becomes final evidence of the activity, with its number set (REG-20).
- **ACT-75** A signer's rejection ends the document for all signers: its number is cancelled with the reason and the document returns to draft, as a decree does (DEC-14). A signer leaving office while the document waits (`HOLDER_ENDED`, `TERM_ENDED`) also ends it in Tawqi, and signatures already applied are lost; the outcome is accepted and the document waits for the new signer with its number kept. It is re-rendered for the new holder and resubmitted, with every signer signing again, once someone exercises the position here and Tawqi has that person as an activated holder: checked when the outcome arrives, by the scheduled check, and from the document's page. Until then the page shows why it waits, and the person who submitted it is told. Tawqi mirrors appointments made here, so its holding ends only after this application's change set; that change set's page lists the documents it will send again (decided 11 Dec 2026). A document waiting for signatures cannot be withdrawn; it ends by signature or rejection.
- **ACT-76** Revoking a signed internal document (issued in error) revokes it in Tawqi with a reason; it stays attached, marked revoked, and no longer counts as evidence.

### Recording through an agent (R6)

- **ACT-80** Every recording action of this module is also offered as a JSON API: look up units, positions, persons, activity types, and activities; register, correct, and cancel an activity; attach evidence with its original file and its content; mark evidence final; record, close, and reopen follow-ups. The API applies the same rules and refusals as the pages, with the same rule codes.
- **ACT-81** A request acts as a person, through a personal API token the person creates for themselves, named, with an end date, shown once, stored only as a hash, and revocable at any time. The token carries that person's rights on the day of each request (ACC-10), never more. The audit trail records the person and the token's name. There is no token shared by several people and no token without a person.
- **ACT-82** Evidence of a document kind carries its content: the date and number printed on it, its signatories as printed, and a summary; it is required to mark the evidence final, through the pages and the API alike. The content is what a reader saw in the file, so a later search finds what the document says without opening it.
- **ACT-83** The API is described for agents in this repository (`docs/api/`, and an OpenAPI description served by the application): the workflow (read the file, resolve ids by lookup, show the reading to the person and wait for confirmation, then submit the record and upload the original), each endpoint, and a worked example. An agent never writes to the database.

## Out of scope for this module

| Item | Where |
|---|---|
| Plan lines and their links (renop, RKAT, renstra) | Strategy and indicators (8); ACT-02 gains the link then |
| Recurring obligations and the activities they generate on schedule | Obligations (7) |
| Accreditation instrument items, evidence packs per item, trace view to visi | Accreditation (10); the 78 hand mappings of `pemetaan-bukti.json` are converted there |
| AMI findings, corrective actions, management review | Quality cycle (9), on the follow-up record of ACT-42 |
| Teaching, research, and community service activities | SIAKAD and LPPM keep them and expose them by reference |
| Reminders by email or calendar | In-app notifications only (Module 2); email once the group notification service (`aplikasi-notifikasi`) is connected |

## Questions for the product owner

| # | Question | Why it matters | Proposed answer |
|---|---|---|---|
| Q1 | ~~Does this module issue the documents of an activity (undangan, surat tugas, berita acara, notulen) from templates and send them to Tawqi, or are they attached as files?~~ | | Decided in review (R1): internal documents issued here and signed in Tawqi, with several signers in any order; documents for the government signed by hand and attached (ACT-70 to ACT-76) |
| Q2 | ~~Who may register and record a unit's activities?~~ | | Decided in review (R2): the unit's officials and those above it, the administrator, and a recorder role granted per unit |
| Q3 | ~~Who reads activities and their evidence?~~ | | Decided in review (R3): activity records for every employee; evidence for the unit, the administrator, and participants (ACT-51) |
| Q4 | ~~Are follow-ups kept here, or in the Quality cycle module?~~ | | Decided in review (R4, R5): here, tracked to closure by its owner, without verification (ACT-42, ACT-43) |
| Q5 | ~~Which activity types and artefacts come first?~~ | | Accepted in review (R4) as proposed |
