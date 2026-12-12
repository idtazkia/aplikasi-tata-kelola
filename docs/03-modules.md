# Modules

The application is one deployable unit divided into modules. A module owns its tables and is the only code that writes them; other modules read through its Java interface, never by querying its tables directly. This keeps a later split into separate services possible without forcing it now.

| Module | Owns | Depends on |
|---|---|---|
| Organization | Unit types, units and their parent links over time, positions, persons, position holders | — |
| Register | Numbering sequences per document type, issuer, and year; allocated numbers and their status | Organization (issuer is a unit or position) |
| Decrees | Decrees (SK) with their decisions, legal basis, amends/revokes relations, validity; signing state | Register, Organization, Tawqi |
| Activities and evidence | Activities held by a unit on a date; evidence files with state and hash | Organization, Register (numbered artefacts) |
| Study programs | Program records from proposal to closure: dossier, ministry submissions and their revisions, permit, PDDikti code, accreditation status and expiry, closure and teach-out | Organization (the program's unit, established by change set when the permit takes effect), Decrees (permit and closure), Activities and evidence (dossier documents) |
| Obligations | Recurring duties from standards, procedures, and regulations; reminders; generated activities | Activities |
| Strategy and indicators | Vision, mission, goals, targets as linked records; indicators with targets and realization | Organization, Decrees (adoption) |
| Quality cycle | Standards, monitoring, internal audit, findings, corrective actions, management review | Strategy, Activities, Obligations |
| Accreditation | Instruments, item-to-statement mapping, readiness, assessment events, export packages | Strategy, Quality cycle, Activities, Study programs |
| Access | Login, roles, audit trail | Organization (persons, positions) |
| Reference data | Sheets of facts a unit declares for a date, with the signed document they rest on; interview material per round and audience | Activities, Register, Accreditation, Quality cycle, Integration |
| Home page | Nothing: shows each person's work and the institution's calendar, which the modules supply through two shared interfaces | — |

```mermaid
flowchart BT
  org[Organization]
  reg[Register] --> org
  dec[Decrees] --> reg
  dec --> org
  act[Activities and evidence] --> org
  act --> reg
  prd[Study programs] --> org
  prd --> dec
  prd --> act
  obl[Obligations] --> act
  str[Strategy and indicators] --> org
  str --> dec
  qc[Quality cycle] --> str
  qc --> act
  qc --> obl
  acc[Accreditation] --> str
  acc --> qc
  acc --> act
  acc --> prd
  access[Access] --> org
```

Arrows point from a module to what it depends on. The graph has no cycles; a change that would add one means a responsibility is in the wrong module.

Access is drawn as a module, but every other module is affected when it arrives: pages require login, and changes record who made them.

## Decisions recorded ahead of their module

**Quality cycle: self-assessment before the audit (product owner, 11 Dec 2026).** Each auditee answers the audit checklist before the visit, and auditors review the answers before the onsite session, so the session covers only the gaps. Evidence for an answer is cited by reference to a record this application already holds (an activity with its evidence, a decree, a controlled document, a numbered document); the auditor opens the record itself and sees its current state. Uploading a file is only for evidence held outside the application, never a screenshot or export of a page of this application. Shortfalls become follow-ups (Activities and evidence, ACT-42). Reason: the university's SPMI application has a self-assessment step, but its answers are text without evidence (none of 883 checklist items had a document attached), so auditors judged claims; citing records that already exist removes the re-upload work that kept evidence out.

**Quality cycle: the checklist states its evidence (product owner's proposal, 11 Dec 2026; detailed in the Module 9 requirements).** The author of an audit checklist (LPM) states for each item what evidence answers it, as one of two kinds:

- *From the application*: a kind of record and its conditions, for example an activity of type RTM held by the auditee's unit in the audit period with its required artefacts final, a decree on a given subject in force, a controlled document of a given code at its current revision, follow-ups of the previous audit closed. The auditee's form lists the matching records for the auditee to pick; none matching is itself shown to the auditor before the visit.
- *Uploaded*: a description of a document held outside the application (a ministry report, a partner's letter); only these items take a file.

The auditee cannot upload a file for an item of the first kind. The same item structure serves accreditation instrument items (Module 10), which state their evidence the same way.
