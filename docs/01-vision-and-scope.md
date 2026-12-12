# Vision and scope

## Problem

A small private institution (STMIK Tazkia: two study programs, a handful of administrative staff) has to show regulators and accreditors that it governs itself: that its decisions follow its statutes and plans, that its quality cycle runs every semester, and that every claim is backed by evidence. Today this lives in folders of documents.

What goes wrong with documents as the record:

| Symptom | Example |
|---|---|
| Facts are copied, then drift | The vision statement appears in the statute, the strategic plan, the quality standards, and the website; some copies are shortened or reworded |
| Decrees exist only as scans | Who holds which position on a given date has to be read from scanned SKs |
| Numbering is kept by hand | OCR of the 2024–2026 archive found decree numbers reused and skipped |
| Evidence is assembled before an assessment | Activities happened (a funded benchmarking visit), but the invitation, attendance list, minutes, and report were not filed together |
| Links between plans and activities are implicit | An assessor asks "which activity realizes this strategic target?" and the answer is searched for, not looked up |

The institution has few administrative staff (tendik) and more programmers than staff. Every manual step the application removes matters more than the cost of building it.

## Vision

Institutional facts are stored once, as data, with the period during which each is valid. Documents are produced from the data and signed digitally; evidence is captured when the activity happens. Any assessment question, "show me how this target is realized" or "who was head of this unit on that date", is answered by a query.

## Stakeholders

| Stakeholder | Interest |
|---|---|
| Officials (Ketua, Wakil Ketua, Kaprodi, unit heads) | Approve and sign from one place; know what is due |
| Administrative staff | Enter each fact once; no retyping, no chasing paper |
| Quality assurance unit (LPM) | Run the quality cycle; find gaps before assessors do |
| Lecturers | Their assignments and decrees available for career and workload reports |
| Accreditors and auditors | Trace from a standard to its evidence and back |
| Other applications (academic system, digital signing, HR) | Read organization structure and position holders; get document numbers |

Who of them uses a screen, in which role: [`docs/ux/`](ux/README.md) (12 Dec 2026).

## In scope

- Organization structure as a tree of typed units, with history.
- Positions, and who holds them in which period.
- Document numbering register for every document type and issuer.
- Decrees (SK) as data: their decisions establish units, positions, appointments, teams, adopted standards.
- Activities and their evidence, linked to the plans or obligations they execute.
- Study programs over their life: proposal and its dossier, submission to the ministry, operating permit, accreditation status, closure with teach-out.
- Recurring obligations and reminders.
- Strategic statements (vision, mission, goals, targets) as linked records; indicators with targets and realization.
- Quality assurance cycle: monitoring, internal audit, corrective actions, management review.
- Accreditation: instruments, mapping, readiness, export packages.

## Out of scope

| Area | Where it lives |
|---|---|
| Academic administration (courses, classes, grades) | The academic system (SILINCAH) |
| Human resources (employment records, attendance, payroll) | HRIS |
| Student admission | Deferred; a separate application later |
| Accounting and budget | Finance application |
| Digital signatures | Tawqi |

## Constraints

- One installation per institution. The institution is expected to become a university with faculties; the design must absorb an extra organizational level without a data migration. The conversion changes the institution's own form, so the same installation carries on (decision 10 Dec 2026).
- Study programs are opened and closed routinely, for business reasons. A proposal is a recurring process, not a one-off project.
- Login through the institution's Google Workspace, which is shared with another institution of the same foundation.
- Personal data is protected under UU 27/2022 (PDP).

## Changes to scope

Scope changes made after the big picture was agreed, with the reason. The commit of each entry shows what else it changed.

| Date | Change | Reason |
|---|---|---|
| 10 Dec 2026 | Study programs added as a module (`docs/03-modules.md`): proposal, ministry submission, permit, operation, closure | Three proposals for the conversion to a university were submitted through the ministry portal (SIAGA) with their dossiers kept in a project folder. Opening and closing study programs is now routine, so the dossiers need a permanent home as evidence: the ministry asks for revisions, accreditation asks for founding documents, the next proposal reuses the last. A planned transfer of programs from another university becomes one more origin of a program, not designed yet |
