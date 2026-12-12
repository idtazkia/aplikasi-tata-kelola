# Module 9: Quality cycle — requirements

Status: **reviewed by the product owner, 12 Dec 2026.** The review is in `review.md` (R1 to R4).

## Sources

| Source | Used for |
|---|---|
| `mutu/dokumen/standar-mutu/` in the institution's document repository (signed copies S09, S33) | The standards in force: 34 standards in four groups (A SN Pendidikan 8, B Penelitian 8, C PkM 8, D Standar PT 10), 205 statements. Each standard is a table of indicator and statement in ABCD form; no code, rationale, measurement method, frequency, or owner per standard. 48 indicators state only that a document exists; 98 contain no number |
| `mutu/dokumen/{kebijakan-mutu,manual-mutu,pedoman-ppepp}/` | The PPEPP stages and roles. Manual: evaluation by monitoring, self-evaluation, AMI (at least yearly), assessment, other means (survey, FGD); control by corrective action recorded and discussed at RTM; improvement turns audit results and benchmarking into a new standard version. Pedoman: four evaluation outcomes (*mencapai, melampaui, belum mencapai, menyimpang*), each with its control step; the AMI report goes to the RTM, which sets the follow-up plan (RTL). The three documents list 7, 8, and 22 standards, none matching the 34 of the standards book |
| `mutu/dokumen/{standar,siklus-ppepp}-kepuasan-pemangku-kepentingan/` (drafts 0.1) | Satisfaction surveys: six respondent groups, five aspects, scale 1–5, index target ≥ 3.50, any aspect below 3.00 a finding, minimum response rate per group, report within 30 days, dissemination within 14 days, RTL per unit within 14 working days, closed at the RTM; raw data with identities not archived (UU PDP) |
| `tata-kelola/sop/` SOP/TAZ/009 *Prosedur AMI* (in force from 20 May 2026) and SOP/TAZ/012 *Survei Kepuasan* (draft) | AMI: at least once per academic year over every unit and program; at least two auditors independent of the auditee, appointed by decree; checklist from the standard's indicators; notice at least 7 days ahead; categories major NC, minor NC, observation, good practice; report per auditee and a consolidated report to the Ketua; RTL within 14 working days; monitoring; RTM |
| `mutu/formulir/` | Forms per PPEPP stage (FM-LPM-01..05), questionnaire (FM-LPM-SKP-01), AMI report (finding: code, clause, category, description, evidence, recommendation, owner, due date), monev report (indicator, target, realization, status, evidence) |
| `mutu/siklus/2024-2025/` (AMI report, RTM S36) | AMI 2024/2025: 10 auditees on one day, one report per auditee, no consolidated report, two teams of one auditor, 39 findings (major 4, minor 30, observation 5), each with a corrective plan and owner, every due date 19 Jun 2025 whatever the category, no record of verification or closure. RTM 25 Jun 2025: six agenda items, six decisions, five action items with owner and target, no status afterwards; no input from the previous RTM or the survey |
| `mutu/siklus/2025-2026/survei/` | Student survey: 40 of 47 respondents, one mean per aspect, four recommendations without owner or date, not linked to the RTM held six days earlier |
| Permendiktisaintek 39/2025 Ps. 64–68; Pedoman Implementasi SPMI Akademik 2026 | Standards set by the head after Senat consideration and approval of the *badan penyelenggara*; PPEPP mandatory; evaluation by monitoring, self-evaluation, AMI, assessment; quality data triangulated with PDDikti; the SPMI reporting portal holds links to the cycle's records |
| The SPMI application of Universitas Tazkia (aggregates only, local copy 12 Dec 2026) | 200 indicators: no formula, no baseline, 148 without a numeric target. AMI: 883 checklist rows, 420 never assessed, none with evidence; 60 findings, none with evidence, 18 without a corrective plan (2 of 4 majors); 25 of 26 open plans past target, none verified; 0 of 6 reports ratified. RTM: no input recorded, 17 of 20 decisions past target with no evidence. Survey module unused. Standard revisions never recorded |
| Modules 1 (functions, ORG-09d: `penjaminan_mutu`), 3 (controlled documents, REG-31), 4 (decrees adopt revisions, DEC-30), 5 (activities, evidence, follow-ups ACT-40 to ACT-43, references A7), 7 (AMI, RTM, survey as obligations, OBL-41), 8 (indicators, targets, attainment, STR-20 to STR-24, STR-52) | What this module reuses instead of keeping its own |
| Decisions recorded ahead of this module (`docs/03-modules.md`, 11 Dec 2026) | Self-assessment by the auditee before the visit; evidence cited by reference to records of this application; each checklist item states its evidence kind; uploading only for evidence held outside |

## Problem in the current records

- The standards are a document, not records: no codes (the audit used `STD/SPMI-TAZ/A.n`, and audited LPM against an accreditation criterion code), no measurement, and four documents disagree on which standards exist.
- An audit item is answered with a claim. Neither the 2025 audit nor the university's application holds evidence for any item or finding.
- Findings are not tracked to closure: one due date for all, no verification, no status after the RTM; in the university's application most corrective plans are overdue and unverified.
- The RTM does not read what it should (previous decisions, audit status per finding, survey results, attainment), and its decisions are not followed.
- Improvement leaves no record: no standard has been revised from a finding, an RTM decision, or a benchmarking.

## Actors

| Actor | Does |
|---|---|
| Whoever carries `penjaminan_mutu` (Module 1, ORG-09d; at STMIK the LPM) | Maintains standards and checklists, plans the AMI, runs surveys, prepares the RTM, monitors follow-ups |
| The Ketua | Approves the AMI plan, appoints the audit team by decree, adopts standards by decree, chairs the RTM |
| Senat and Yayasan | Consider and approve standards before adoption (QC-03) |
| Auditor | A person appointed to an audit team; reviews self-assessments, conducts the visit, records findings |
| Auditee | The head of an audited unit; answers the checklist, agrees findings, plans and carries out corrective action |
| Owner of a follow-up | The position named on it (Module 5, ACT-40) |
| Any employee | Reads standards, audit results, RTM decisions, and the cycle report |
| An agent with a person's token | Enters the current standards and past cycles; reads the cycle for analysis |

## Glossary

| Term | Meaning |
|---|---|
| Standard (*standar*) | A group of statements under one code (`A.6`), part of the standards book, a controlled document (REG-31) |
| Standard statement | One statement of a standard (`A.6.3`), with its text, the indicators that measure it, and the statements of Module 8 it derives from |
| Audit (AMI) | One internal audit cycle: plan, team, auditees, checklists, visits, findings, reports |
| Checklist item | A question for an auditee, tied to a standard statement, stating the evidence that answers it |
| Finding (*temuan*) | An auditor's conclusion on an auditee: a nonconformity (major, minor), an observation, or good practice (QC-31) |
| RTL (*rencana tindak lanjut*) | The auditee's corrective plan for a finding: cause, action, owner, due date |
| RTM | Management review: a meeting of the leadership that reads the cycle's results and decides |

## Requirements

### Standards (Penetapan)

- **QC-01** A standard records its code, name, group (SN-Dikti or set by the institution beyond it), and its statements; a statement records its code, its text in ABCD form where the source gives one, and the indicators that measure it (Module 8, STR-20). Codes are stable across versions.
- **QC-02** The standards book is a controlled document (REG-31). Its content is recorded as standards and statements, versioned as Module 8 statements are (STR-01): a revision is a new version of the book from its adoption, changed statements are new versions of the same codes, and older versions stay readable with the audits that used them.
- **QC-03** A revision of the standards book is adopted after a route of three steps (R1, Permendiktisaintek 39/2025 Ps. 64(3)): `penjaminan_mutu` submits the draft; the Senat considers it (a body's step, Module 1); the Yayasan's approval is recorded as an external document (DEC-40) cited on the revision. Then a decree of the Ketua adopts it (DEC-30). A draft revision is not used by checklists.
- **QC-04** A standard statement derives from statements of Module 8 (a mission, goal, or objective), extending STR-10, and cites the regulation or accreditation criterion it serves where there is one. Indicators of standards and of plans are one set (STR-20): a standard indicator and a Renstra IKU on the same measure are one record.
- **QC-05** Gaps, found by query as in STR-13: a statement without an indicator; an indicator without a method or target (Module 8); a statement that derives from nothing; a standard not covered by any checklist item in an audit year; a statement whose indicator has had no realization in a year.

### Monitoring and evaluation (Pelaksanaan, Evaluasi)

- **QC-10** Monitoring is the attainment report of Module 8 (STR-52) read for the indicators of standards, per unit and period, with the evaluation outcome of the pedoman: *melampaui*, *mencapai*, or *belum mencapai*, computed from target and realization. *Menyimpang* (the standard not carried out as prescribed) is judged by a person with a reason. Each *belum mencapai* and *menyimpang* row needs an analysis and a follow-up (ACT-40) before the monitoring report of that period is final.
- **QC-11** A monitoring report is an activity (Module 5) of type monev, holding the report as evidence; its follow-ups are those of QC-10.

### Internal audit (Evaluasi)

- **QC-20** An audit records its academic year, objective, scope (standards), auditees (units), dates, and team. The plan is prepared by `penjaminan_mutu` and approved by the Ketua (ADR-0005). The team is appointed by decree (Module 4): each auditee gets a lead auditor and at least one other auditor (SOP/TAZ/009); a plan with an auditee audited by one person is refused (R4).
- **QC-21** An auditor may not audit a unit in which they hold a position, are a member, or which they head through the reporting line on the audit dates (Module 1). Both rules are checked when the plan is approved and refused, naming the auditee and the person.
- **QC-22** Each auditee's audit is an activity (Module 5) of type AMI with its artefacts (surat tugas, berita acara, report). The auditee is notified of the dates at least 7 days ahead, counted when the plan is approved.
- **QC-23** A checklist belongs to the audit and is drawn from the standard statements in scope. Each item states its evidence (decision of 11 Dec 2026):
  - *From the application*: a kind of record and its conditions (an activity of a type held by the auditee's unit in the audit period with its required artefacts final; a decree on a subject in force; a controlled document of a code at its current revision; an indicator's realization for the period; follow-ups of the previous audit closed). The auditee's form lists the matching records to pick from.
  - *Uploaded*: a description of a document held outside the application; only these items take a file, never a screenshot or export of a page of this application.
- **QC-24** Self-assessment: before the visit the auditee answers each item (fulfilled or not, a note, the evidence). An item of the first kind with no matching record shows the auditor that none matched; the auditee cannot upload a file for it. The auditor reviews the answers before the visit and marks the items to cover on site.
- **QC-25** After the visit the auditor records an outcome per item (*melampaui*, *mencapai*, *belum mencapai*, *menyimpang*, as QC-10); an item left without an outcome blocks the auditee's report.
- **QC-26** A finding records: a code (`{year}-AMI-{unit}-{NN}`, allocated by the application), the auditee, the standard statement (the criterion), category (QC-31), condition, root cause, effect, recommendation, and the evidence it rests on (references or the checklist items). Nonconformities need every field; an observation needs condition and recommendation; good practice needs condition.
- **QC-27** Findings are confirmed at the closing meeting: the auditee head accepts each, or disputes it with a reason, which goes to `penjaminan_mutu` to decide. The auditee's report is final when every item has an outcome and every finding is accepted or decided.
- **QC-28** A nonconformity or observation is a follow-up of the audit activity (ACT-42), owned by the auditee's head position. The auditee adds the RTL (cause, action, due date) within 14 working days of the report (SOP/TAZ/009); a due date beyond the maximum for its category (QC-31) is refused. A missing RTL past that time is reported and its owner notified.
- **QC-29** Closing a KTS mayor or minor cites what carried it out (ACT-41) and waits for verification (R3), an exception to ACT-43: the lead auditor of that audit accepts it, or returns it with a reason and it stays open. When the lead auditor no longer works at the institution, whoever carries `penjaminan_mutu` verifies. Until accepted the finding counts as open in every report. Observations close as ACT-43 says.
- **QC-31** Categories (R2, SOP/TAZ/009): `kts_mayor`, `kts_minor`, `observasi`, `praktik_baik`. The maximum days from the auditee's report to closure is policy data with an effective date (ADR-0005), starting at mayor 30, minor 90, observasi 180; a standard may set its own (K3L, D.9.5), which then applies to findings against its statements. Good practice has no follow-up.
- **QC-30** The consolidated audit report is computed from the auditee reports: findings per category, unit, and standard; items per outcome; standards in scope without an item; good practice. It is what the RTM reads and what accreditation cites (`audit:<id>`).

### Surveys (Evaluasi)

- **QC-40** Questionnaires and responses stay in the tool that collects them (R4); this application stores no response and no respondent identity (UU PDP). A survey is an activity (Module 5) of type survei kepuasan with its report as evidence; it records the respondent group, period, population, respondents, and response rate.
- **QC-41** Survey results are realizations of indicators (Module 8, method *reported*): the index per aspect and group, and the response rate per group. The standard's thresholds are targets of those indicators, so an aspect below target shows in monitoring (QC-10) and needs a follow-up.
- **QC-42** A response rate below the group's minimum is reported on the survey and in the cycle report; the results stay recorded.

### Management review (Pengendalian)

- **QC-50** An RTM is an activity (Module 5) of type RTM. Its page assembles the inputs for the review period, read from the records and frozen when the RTM is held (STR-24):
  - status of the previous RTM's decisions;
  - audit findings per category and their follow-up status, per finding;
  - monitoring (QC-10) and the attainment report (STR-52);
  - survey results (QC-41);
  - the obligations report (OBL-41);
  - follow-ups past due, from every source (ACT-50);
  - changes since the last RTM: standards revised, units and positions changed (Module 1).
- **QC-51** A decision of the RTM is a follow-up of the RTM activity (ACT-40) with owner, due date, and the input it answers (a finding, an indicator, a previous decision). A decision on a finding (accept the RTL, extend its due date, escalate) is recorded against that finding.
- **QC-52** An RTM whose minutes are not final after the type's days is overdue (ACT-31); the RTM that follows lists every decision of the previous one still open.

### Improvement (Peningkatan)

- **QC-60** A draft revision of the standards book cites what moved each changed statement: a finding, an RTM decision, a benchmarking activity, a regulation, or Module 8 targets. A revision without any cited reason is allowed and listed as such.
- **QC-61** A benchmarking activity (Module 5) records its follow-ups: gaps found and the action for each; a benchmarking with none is listed in the cycle report.

### Cycle report

- **QC-70** A cycle report per academic year shows, per PPEPP stage, the records that show it ran: standards in force and their adoption; monitoring per period; audits with findings and closure rate; surveys with response rates; RTMs with decisions and their status; revisions. A stage with no record is listed as missing. It is the evidence of LAM INFOKOM criterion K1 (cited in Module 10) and the list of links for the ministry's SPMI reporting portal.
- **QC-71** *(changed 12 Dec 2026, Module 13 UI-30 to UI-34: audit reports, findings, monitoring, and RTM close to people not involved; every employee reads a summary. Until that is built:)* Every employee reads standards, audit reports once final, RTM decisions, and the cycle report. Self-assessment answers before the report is final are read by the auditee, the audit team, and `penjaminan_mutu`.
- **QC-72** An agent with a person's token reads standards, checklists, answers, findings, follow-ups, RTM inputs and decisions through the agent API, and files suspected findings of Module 8 (STR-15) on standards: duplicate statements, a statement whose indicator does not measure it, a statement contradicting a plan.

### Starting data

- **QC-80** The standards book in force is recorded as it is, through the agent API, adopted by the decree that adopted it, with codes taken from the audit's usage (`A.6`, `A.6.3`) where the book gives none. Missing indicators, methods, and links appear as gaps (QC-05). A revised book follows (QC-60), as for plans (STR-14).
- **QC-81** AMI 2024/2025 is recorded as it happened: the plan, the ten auditee reports, the 39 findings with their plans and the single due date, and the RTM of 25 Jun 2025 with its decisions. Findings have no closure record, so they are recorded open and appear overdue until their owners close them with what carried them out, or the RTM decides on them. The student survey 2024/2025 is recorded as one survey with its five aspect indexes.

### Test data

- **QC-82** Tests use an invented standards book and cycle: one standard fully linked and measured, and one gap of each kind QC-05 and QC-70 report; an audit with a team breaking QC-21, items of both evidence kinds, findings of each category, an RTL past its time, a closure refused at verification; an RTM with inputs from each source.

## Out of scope for this module

| Item | Where |
|---|---|
| Indicators, targets, realization | Module 8; standards cite them |
| Follow-up records and their lifecycle | Module 5 (ACT-40 to ACT-43); this module adds fields and rules |
| Recurring AMI, RTM, survey duties | Module 7 (OBL-50) |
| Accreditation instruments, items, and findings | Module 10; its items state evidence as QC-23 does |
| Running questionnaires, storing responses | The collecting tool (R4) |
| Submitting to the ministry's SPMI reporting portal | Done by hand from the cycle report (QC-70) |
| Ethics complaints (FM-ETIK-01) | Not planned |

## Questions for the product owner

| # | Question | | Decision |
|---|---|---|---|
| Q1 | ~~Which list of standards is the record (book 34, pedoman 22, kebijakan 8, manual 7)?~~ | | R1: the signed book, as it is (QC-80) |
| Q2 | ~~How is a revision adopted, given Permendiktisaintek 39/2025 Ps. 64(3)?~~ | | R1: LPM, Senat, Yayasan recorded, decree of the Ketua (QC-03) |
| Q3 | ~~Finding categories and due dates~~ | | R2: the SOP's four; 30/90/180 days as policy data (QC-31) |
| Q4 | ~~Is a nonconformity verified before it closes?~~ | | R3: KTS mayor and minor, by the lead auditor (QC-29) |
| Q5 | ~~Do surveys run in this application?~~ | | R4: no (QC-40) |
| Q6 | ~~Single-auditor teams: refuse or warn?~~ | | R4: refuse (QC-20) |
