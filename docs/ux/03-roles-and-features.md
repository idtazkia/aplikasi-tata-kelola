# 3. Roles and features

A stakeholder is a person; a role is what that person is doing at the moment. The same person takes several roles, so the roles are defined by what they do and by the fact that grants them.

## Roles

Only two roles are stored and granted by hand (`bersama/Peran.java`). The others follow from facts the application already holds, on the date of the request: when a position changes holder, the role moves with it and nobody maintains it.

| Code | Role | Held by | Comes from |
|---|---|---|---|
| E | Employee | Everyone who signs in | Employee record and office account |
| N | Named official | Whoever exercises a position named on a record: an approval step, a review, a signature, a follow-up, an obligation, an indicator; also the person in charge of an activity | Position held today, including Plt and Plh; or the record itself |
| C | Recorder of a unit | Officials of the unit and of the units above it; persons granted the right | Positions; grant by the system administrator |
| H | Head of a unit | Whoever exercises the unit's head position | Head position of the unit (ORG-07d) |
| K | Ketua | Head of the institution unit | As H, for the top unit |
| Q | Quality assurance | Whoever carries the function `penjaminan_mutu` | Function assigned by decree (ORG-09d) |
| P | Planning | Whoever carries the function `perencanaan` for the institution | Function assigned by decree |
| A | Auditor | Member of an audit team | The audit plan; only for the units assigned |
| O | Administrator of organization data | Secretariat | Granted by the system administrator |
| S | System administrator | Information system unit | Granted by the system administrator |

Not given a column of its own: the function `kalender_akademik`. Whoever carries it writes one document a year, the academic calendar, as a recorder does (C).

Two consequences of the recorder rule are easy to miss. An official in the institution's top unit, such as a Wakil Ketua, may record for every unit. A lecturer without a position may record for none, unless granted.

## Which stakeholder takes which roles

| Stakeholder | Roles |
|---|---|
| Lecturer or staff member without a position | E; sometimes A, or N as person in charge of an activity |
| Administrative staff of a unit | E, C |
| Head of a supporting unit | E, N, C, H |
| Head of a study program | E, N, C, H |
| Wakil Ketua | E, N, C |
| Ketua | E, N, C, H, K |
| Head of the quality assurance unit | E, N, C, H, Q |
| Other officials of the quality assurance unit | E, N, C, Q |
| Holder of the planning function | E, P, usually with N, C |
| Internal auditor | E, A, plus the roles of their own position |
| Secretariat | E, O |
| System administrator | E, S |

## Features

*Does* is the role that performs the feature. *Decides* approves or judges the result. *Reads* needs the result for its own work; any employee may read most records, and that is not repeated here.

| # | Feature | Does | Decides | Reads |
|---|---|---|---|---|
| | **Everyday** | | | |
| F01 | See what is due and what waits for me | E | | |
| F02 | See the institution's calendar | E | | |
| F03 | Find a person, a unit, a holder on a date | E | | |
| F04 | Find a number, a controlled document, a decree | E | | |
| | **Organization** | | | |
| F05 | Change units, positions, holders, bodies, functions | O | N, K on the approval route | E |
| F06 | Correct a name or a person's data | O | | |
| F07 | Load the history | O | | |
| | **Register** | | | |
| F08 | Reserve a number, file the signed document, cancel | O | | |
| F09 | Keep the agenda of incoming documents and the list of controlled documents | O | | E |
| | **Decrees** | | | |
| F10 | Draft a decree | C, O | N reviews | |
| F11 | Submit for signing | O | N signs in Tawqi | E if named |
| F12 | Record an external decree, load the archive | O | | |
| | **Activities** | | | |
| F13 | Register an activity, attach evidence | C, N | | H |
| F14 | Write and send an internal document | C, N | N signs in Tawqi | |
| F15 | Close a follow-up | N | Q or A verifies, for an audit finding | H |
| F16 | Watch late and incomplete activities | H, Q | | K |
| | **Study programs** | | | |
| F17 | Record a proposal, submission, permit, accreditation decision, closure | O | | H, Q, K |
| | **Strategy** | | | |
| F18 | Enter the institution's plans, indicators, targets | P, O | K by decree | H, Q |
| F19 | Prepare a unit's yearly plan | H | H of the parent unit, or K | P |
| F20 | Report the value of an indicator | N, H | | K, Q |
| F21 | Judge gaps between plans | P, Q | | |
| | **Quality cycle** | | | |
| F22 | Maintain the standards book | Q | Senate, Foundation, K by decree | E |
| F23 | Judge deviations of the semester | Q | | H, K |
| F24 | Plan an audit | Q | K | H, A |
| F25 | Answer a self-assessment, accept or dispute a finding, plan its correction | H | A; Q for a dispute | |
| F26 | Score, record findings, complete the report | A | | Q, H |
| F27 | Record a survey | Q | | H, K |
| F28 | Prepare the management review and record its decisions | Q | K, chairing the meeting | H |
| F29 | Read the year's cycle | K, Q | | E |
| | **Accreditation** | | | |
| F30 | Load an instrument and map its items to standards | Q | | |
| F31 | Cite evidence for an item | H, Q | Q accepts or returns | |
| F32 | Follow readiness, record stages and findings, export the package | Q | | K, H |
| | **Obligations** | | | |
| F33 | Maintain the list of recurring duties | Q, O | | E |
| F34 | Fulfil a duty by its activity | N, C, H | | H, K |
| F35 | Enter semester dates of the archive and holidays | O | | E |
| | **System** | | | |
| F36 | Grant roles and recorder rights, block an account, read the audit trail | S | | |
| F37 | Register an application, its keys and permissions | S | | |
| F38 | Handle documents sent by other applications | O | N signs in Tawqi | |

## What the mapping shows

- **O may do nearly everything Q and P do** in quality, accreditation, strategy, and obligations. The right exists so that a vacant function does not block the work. It is a reserve, not the secretariat's daily work, so the menu should not present it as such.
- **N has no module of its own.** A named official's work is always one item in someone else's process: approve this, review this, close this. N needs a list of items with links, not a menu.
- **H reads far more than it writes**, and the writing is seasonal: yearly plan, audit, accreditation.
- **K adds two decisions to H** (change sets and audit plans) and otherwise reads reports that now sit in six menu groups.
