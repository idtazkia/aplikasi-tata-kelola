# Module 7: Obligations — requirements

Status: **draft, 11 Dec 2026**, for review by the product owner. Questions are at the end.

## Sources

| Source | Used for |
|---|---|
| Architecture notes of the institution, §3.3 "Activities, evidence, records, reminders" | An obligation (*kewajiban*) is a recurring duty from a standard, an SOP, or a regulation (monev, AMI, RTM each semester, PDDikti reporting, SPMI portal, BKD, renewals, tracer study) that generates its activity on schedule; an overdue obligation is one of the breaks the application reports |
| `mutu/dokumen/standar-mutu/standar-mutu.typ` in the institution's document repository | Duties stated per position with a frequency or deadline: RPS and lecture contract one week before lectures start; teaching decrees two working days before; renstra every five years and renop every year; tracer study every year; library collection rotated every year; noise measured every 12 months, air conditioning maintained every 3 months |
| `mutu/dokumen/standar-kepuasan-pemangku-kepentingan/` | Deadlines relative to an earlier step: the survey report within 30 days after data collection closes, dissemination within 14 days after the report, follow-up plans within 14 working days after dissemination |
| `tata-kelola/sop/` (13 SOPs: AMI, satisfaction survey, BKD, monitoring of lectures and RPS, research, cooperation, admission, registration, finance, facilities, ethics) | Procedures that run on a cycle and the steps they require |
| `mutu/siklus/` (AMI and RTM 2024–2025, survey 2025–2026, benchmarking 2024) | Cycles run so far, filed by year, with nothing recording whether each was due, done, or late |
| The SPMI application of Universitas Tazkia (aggregates only, 9 Dec 2026): monitoring and evaluation per unit, filled by 20 of 32 units | A duty per unit is missed by some units and nobody sees which until the cycle closes |
| Modules 1 (positions, functions, units on a date), 5 (activities, types, completeness, reminders), 6 (accreditation reminders) | Who owns a duty, what fulfils it, and the reminders already in place |

## Problem in the current records

- Duties are sentences inside standards and SOPs. Nothing lists what falls due this month, for which unit, and who must do it.
- Whether a cycle ran is known only by finding its files. The SPMI cycle (monitoring, AMI, RTM, survey) is assessed for accreditation as "running every period"; today that can be shown only by assembling folders afterwards.
- A missed duty is noticed late or not at all: 12 of 32 units did not fill in their monitoring in the university's SPMI application, and the gap was visible only to whoever opened that list.
- Many deadlines are relative (one week before lectures start, 30 days after the survey closes) and depend on dates nobody records in one place: the academic calendar, the end of an earlier step.
- Standards mix two different things: duties (run the survey every semester) and targets (30% of research published). Treating targets as duties gives reminders nobody can act on.

## Actors

| Actor | Does |
|---|---|
| Administrator of organization data, and whoever carries quality assurance (Module 1, ORG-09e) | Maintain the list of obligations and their schedules (see Q4) |
| Owner of an obligation: the person exercising the owning position, or carrying the owning function, for the unit | Is reminded before an occurrence is due; holds the activity that fulfils it |
| Head of the owner's unit (Module 1, ORG-07d) | Is told when an occurrence is missed |
| Recorders of a unit (Module 5, R2) | Record the activity that fulfils an occurrence |
| Any employee | Reads obligations, the calendar of occurrences, and their state |
| An agent with a person's token | Enters past cycles from the archive |

## Glossary

| Term | Meaning |
|---|---|
| Obligation (*kewajiban*) | A duty that recurs, stated by a source document: who must do what, for which units, how often, by when |
| Source | The document stating the obligation: a clause of a quality standard, an SOP, a regulation, a decree; cited by reference and version |
| Occurrence (*jatuh tempo*) | One instance of an obligation for one unit and one period, with its due date |
| Fulfilment | The activity of Module 5 that carries out an occurrence, complete with its required evidence |
| Academic calendar | The dates of each semester (start of lectures, mid-term and final exams, end), from which relative deadlines are computed |

## Requirements

### Obligations

- **OBL-01** An obligation records: a title, its source (a reference to the document and the clause, with the version in force), the activity type that fulfils it (Module 5), the owner (a position, or a function such as quality assurance), the units it applies to, and its schedule.
- **OBL-02** An obligation applies either to one unit, or to every unit of a type (every program, every unit with a head) on each date, so a new program gets its occurrences from its first period and a dissolved unit stops getting them.
- **OBL-03** Obligations have history. A new version of the source document changes the obligation from a date; occurrences before that date keep the terms they had.
- **OBL-04** Only duties are obligations. A target with a measure (a share, a count, a rating) belongs to Module 8 (Strategy and indicators). A source clause may give both; each is recorded where it belongs.

### Schedules

- **OBL-10** A schedule is one of:
  - **Calendar**: every year, semester, quarter, or month, due on a set day of the period (for example, an RTM due by a set date each year).
  - **Academic calendar**: relative to a date of each semester (RPS and lecture contracts one week before lectures start).
  - **Interval**: every N months after the last fulfilment (air conditioning maintained every 3 months).
  - **After another obligation**: N days or working days after the previous step is fulfilled (the survey report 30 days after data collection closes).
- **OBL-11** The academic calendar (start and end of each semester, of lectures, and of mid-term and final exams) is recorded per academic year by the person exercising the position of Kepala Bagian Akademik, who prepares and signs it, with the signed calendar as its basis; until the academic system provides it (see Q1).
- **OBL-12** Working days skip weekends and the holidays recorded for the year.

### Occurrences and fulfilment

- **OBL-20** Occurrences are created ahead of time for every obligation, unit, and period, each with its due date and its owner resolved on that date (Module 1). An occurrence whose owner cannot be resolved is reported as an error and told to the administrator, never left without an owner.
- **OBL-21** An occurrence is fulfilled by an activity of the obligation's type, held by the occurrence's unit, linked to the occurrence. Its state follows the activity: *menunggu* (no activity yet), *berjalan* (activity registered), *terpenuhi* (activity complete, Module 5 ACT-30), *terlambat* (completed after the due date), *terlewat* (due date passed with no complete activity).
- **OBL-22** An occurrence that no longer applies (the unit was dissolved, a semester was cancelled) is closed with a reason, not deleted.
- **OBL-23** The activity for an occurrence is registered in advance, planned, in the unit with the owner as person in charge, a set number of days before it is due (see Q2). The recorder then edits it as for any activity.

### Reminders and escalation

- **OBL-30** The owner is told a set number of days before an occurrence is due, once, and again on the due date if it is not fulfilled.
- **OBL-31** A missed occurrence (*terlewat*) is told once to the owner, the head of the owner's unit, and whoever carries quality assurance for the unit.
- **OBL-32** Reminders that Modules 4, 5, and 6 already send (decrees ending, activities overdue, accreditation ending) are not duplicated here.

### Reading and reports

- **OBL-40** Every employee reads the obligations and the calendar of occurrences for a date range, filtered by unit, owner, and state; an owner reads their own occurrences on one page.
- **OBL-41** A report per period lists, per obligation and unit: fulfilled on time, late, missed, and closed with a reason. It is the evidence that the quality cycle runs every period (LAM INFOKOM criterion K1), cited by reference in Modules 9 and 10.
- **OBL-42** An occurrence can be cited by reference (`kewajiban:<id>`, Module 5 A7).

### The starting list and the archive

- **OBL-50** The starting list of obligations is entered by the administrator from the quality standards, the SOPs, and external regulations (see Q6).
- **OBL-51** Past cycles (AMI and RTM 2024–2025, the survey 2025–2026) are entered through the agent API as occurrences fulfilled by their activities, so the report shows the cycle from its first run.

## Out of scope for this module

| Item | Where |
|---|---|
| Targets and their measurement | Module 8 (Strategy and indicators) |
| Audit findings and corrective actions | Module 9 (Quality cycle) |
| Reminders of decree ends, activity deadlines, accreditation ends | Modules 4, 5, 6 |
| Lecture schedules, BKD content, PDDikti data | The academic system and HR; this module only records that the duty was done |
| MoU registry and renewals | Not yet a module; see Q6 |

## Questions for the product owner

| # | Question | Proposed answer |
|---|---|---|
| Q1 | Where does the academic calendar come from? | Partly answered (11 Dec 2026): the Kabag Akademik prepares and signs it. Proposed: recorded here per academic year by the person exercising that position, with the signed calendar attached as its basis; read from the academic system once the integration phase connects it. Open: is the calendar document issued from this application and signed in Tawqi (an internal document, Module 5 R1), or signed outside and recorded? |
| Q2 | Does the application register the fulfilling activity by itself ahead of the due date, or only remind the owner to register it? | Registers it, planned, 14 days before it is due (the number set per obligation), with the owner as person in charge: the owner then sees a concrete activity with its required evidence, and a missing activity cannot hide a missed duty |
| Q3 | Is an obligation owned by a position, or may it be owned by a function (Module 1)? | Either. Quality assurance duties (AMI, survey, RTM preparation) are owned by the function, so they follow however the institution organizes quality assurance; others (BKD, RPS) by a position such as the program's head |
| Q4 | Who maintains the list of obligations? | The administrator and whoever carries quality assurance for the institution, since most obligations come from the quality standards |
| Q5 | Who is told when an occurrence is missed? | The owner, the head of the owner's unit, and whoever carries quality assurance for the unit, once (OBL-31) |
| Q6 | Which obligations are in the starting list? | From the standards and SOPs: AMI each year, RTM each year, satisfaction survey each semester with its report, dissemination, and follow-up plans, RPS and lecture contracts each semester, monitoring of lectures each semester, renop each year and renstra every five years, tracer study each year. External: PDDikti reporting each semester, BKD each semester. MoU renewal waits for a registry of agreements |
