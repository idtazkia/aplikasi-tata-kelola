# Module 13: User interface — requirements

Status: **reviewed by the product owner, 12 Dec 2026.** Based on the decisions D1 to D5 in [`docs/ux/05-role-screen-matrix.md`](../../ux/05-role-screen-matrix.md).

## Problem

Who may do what is written in the code, role by role, and the menu is fixed in the page layout. Everyone sees almost all of the menu: a lecturer gets 36 entries and needs 10. Changing it for one role takes a programmer and a release, while the right division is only found by using the application.

The application has a page where a system administrator grants a person one of the two stored roles (`/akses`). It has no page that says what a role may do.

## Roles, permissions, and records

Three questions are kept apart:

| Question | Answered by | Kept in |
|---|---|---|
| Which roles does this person have today? | Positions, functions, audit teams, and the two granted roles (`docs/ux/03-roles-and-features.md`) | Computed on every request (ACC-10); the two granted roles in `peran_orang` |
| What may this role do? | Permissions of the role | Permissions are an enum in the code; role and permission are linked many to many in a table |
| On which records? | The unit, the step, the state of the record | Code, covered by tests |

Permissions are an enum because each one is a check in the code: a permission added on a page would do nothing. The link to roles is data because it is what changes with experience.

The third question stays in code. A head of unit with the permission to answer findings answers those of their own unit, and only while the finding is open. Where a role reads all records and another only those of its unit, these are two permissions.

## Requirements

### Permissions of a role

- **UI-01** Permissions are an enum: one per thing the code checks, such as reading a list, drafting a decree, reading the findings of one's own unit, reading all findings. Each names the menu entry it opens, if any. Roles are an enum as well, the ten of `docs/ux/03-roles-and-features.md` and the Wakil Ketua (R3).
- **UI-02** Role and permission are linked many to many in a table. Each link also states whether the entry appears in that role's menu, because a role may read more than it needs every day.
- **UI-03** The matrix of `docs/ux/05-role-screen-matrix.md` gives the starting values, loaded once by a migration: the marks (W, w, R, r) give the permissions, the bold cells give the menu. Where D4 and D5 close something the code still opens today, the decision counts, not the mark (UI-30 to UI-36).
- **UI-04** A system administrator edits the links on one page: permissions as rows, roles as columns, with three states: none, allowed, allowed and in the menu.
- **UI-05** A person has the sum of the permissions of the roles they have on that day, and the sum of the menu entries. One exception for the menu only: the recorder's entries are not added for the Ketua (D1).
- **UI-06** The menu entries of quality assurance and planning are added to the administrator of organization data while nobody exercises that function, and leave when somebody does (D3).
- **UI-07** The permissions to edit this page and to grant roles cannot be taken from the system administrator, who could otherwise not undo a mistake.
- **UI-08** Each change records who, when, the role, the permission, and the state before and after, in the audit trail. It applies from the next request.
- **UI-09** Pages, forms, and the agent API check permissions, never a role by name. A page without its permission answers 403 and names the missing permission in the log.
- **UI-09a** At startup the table and the enum are compared. A link to a permission or role the code does not know, or a permission no role has, stops the application with a message naming it.

### Navigation

- **UI-10** Entries are grouped by kind of work instead of by module, in the seven groups of the mockup (`docs/ux/06-mockup.md`, R4).
- **UI-11** One to-do list on the home page replaces looking in five places (home, notifications, approvals, my obligations, follow-ups). The separate lists stay as filters of the same list.
- **UI-12** The to-do list gains what it lacks today: a unit's yearly plan waiting for approval, and an indicator whose value is due.
- **UI-13** A form a person may not save is refused when it is opened, not when it is saved.
- **UI-14** *Kegiatan* opens on the activities the person took part in when they record for no unit, with a switch to all activities.
- **UI-15** Pages on which an official decides (a change set, a decree under review, an audit plan, a yearly plan) are complete and usable at a width of 360 pixels.
- **UI-16** One search field in the top bar finds people, decrees, register numbers, and activities. It returns only what the person may open.

### Summary for every employee

- **UI-20** One page, *Ringkasan kinerja*, per year: indicators with target, result, and outcome; number of audits held; number of findings per category and how many are closed; survey index per aspect; stage of each accreditation round; obligations met, late, and missed. Figures for the institution, and per unit where the figure exists.
- **UI-21** The summary holds no text of a finding, no name of a person, and no comparison that identifies the respondent of a survey.

### Closing the details

- **UI-30** Audit reports, findings, corrective plans, monitoring judgements, and management reviews are read by: the unit concerned (its officials and recorders) and the units above it, the audit team for its auditees, the Ketua and Wakil Ketua, quality assurance, and the administrator of organization data. The owner of a follow-up reads the finding or decision it came from.
- **UI-31** The rule holds wherever the text appears: pages, search, the follow-up list, references shown on other pages, the calendar, the agent API, and notifications.
- **UI-32** To anyone else such a record answers as not found. A reference to it on a page they may read shows its kind and number only.
- **UI-33** Standards, plans, indicators, targets, results, and survey results stay open to every employee.
- **UI-34** Nothing written in these records before the change becomes readable by fewer people than the rule states: the unit concerned keeps its own history after its head changes.
- **UI-35** The contents of an accreditation package, titles included, are read by quality assurance, the head of the program, and the administrator.
- **UI-36** Readiness, estimated score, and assessors' findings of an accreditation round are read by the readers of UI-35, the Ketua and Wakil Ketua, and the owners of evidence cited in the round (R2).

### Structure of pages

Added 14 Dec 2026, after the first real data was loaded. Structure, names and language: `docs/ux/07-redesign.md`.

- **UI-40** A page is a list, a record, a procedure or a report, and only one of them. A list that would mix kinds of record has a tab for each kind.
- **UI-41** A list that grows with use shows 25 rows a page, with the number of rows found. Going to another page or tab keeps the filters. Filters stand in one row above the list.
- **UI-42** A task that asks for input has a page of its own, reached from the list or record it belongs to. Opening it without the right answers 403 (UI-13).
- **UI-43** A form that is refused comes back with the reason and what was typed, files excepted.
- **UI-44** Nobody types an internal id: records are chosen by number, code or name.
- **UI-45** The look belongs to the installation: its theme restyles every page without a change in the templates (ADR-0008).
- **UI-46** Opening a record that does not exist, e.g. through an old link, answers 404 with the page that says so.
- **UI-47** Several values are chosen by ticking them in a list, never with a key held down. A long list can be searched, and the values chosen are named below it.
- **UI-48** A count in a table opens the list of exactly the records it counts, with the filter shown there. Zero, and a count whose records the reader may not read, is plain text.

## Out of scope

| Item | Why |
|---|---|
| Adding a permission on a page | A permission is a check in the code (UI-01) |
| Editing which records a role reaches | See *Roles, permissions, and records* |
| Roles created by the administrator | The eleven roles follow from facts the application holds; a new one needs a rule |
| A menu chosen per person | Roles change with the position; personal menus would have to be maintained by hand |
| Interview material | Module 14 |

## Decided in review

| # | Subject | Decision |
|---|---|---|
| R1 | Where permissions live | Product owner, 12 Dec 2026: permissions as an enum in the code, or a table without a page; roles and permissions many to many in a table. The enum is taken. An earlier draft made only the menu editable and left all rights in code |
| R2 | Accreditation rounds | Readiness, estimated score, and assessors' findings close as well (UI-36); the summary shows the stage only |
| R3 | Wakil Ketua | 13 Dec 2026: an eleventh role, held through the position, with what the Ketua and a head of unit read |
| R4 | Mockup | 13 Dec 2026: accepted, with its seven groups, the single to-do list, and the search field (UI-16) |
| R5 | Positions attached to the institution's unit | 13 Dec 2026: their holders, such as the PDDikti operator and the chair of the Senate, read every unit's audit details. The institution's unit stands above all others, so UI-30 includes them |
