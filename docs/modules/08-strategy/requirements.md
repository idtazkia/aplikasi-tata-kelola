# Module 8: Strategy and indicators — requirements

Status: **reviewed by the product owner, 11 Dec 2026.** The review is in `review.md` (R1 to R9).

## Sources

| Source | Used for |
|---|---|
| `tata-kelola/perencanaan/visi-misi-tujuan/` in the institution's document repository | The canonical vision, six missions, six goals, as an appendix to the statute; declares that every other document quotes it verbatim and that a revision takes a Senat decree approved by the foundation |
| `tata-kelola/perencanaan/rip-2024-2049/` | Long-term plan: four strategic focuses, five phases of five years |
| `tata-kelola/perencanaan/renstra-2024-2029/` | Phase 1 strategic plan: four strategic objectives (*sasaran*), each with IKU (six with a baseline and yearly targets 2025–2029, the rest as "at least N per year" sentences) and three programs with dated actions; RTM each semester evaluates IKU attainment |
| `tata-kelola/perencanaan/renja-2024-2029/` | Work plan per academic year 2024/2025 to 2029/2030, per field, with quarterly actions and some targets ("40% of lecturers certified") that restate Renstra IKU; requires each unit to break IKU into its own measures, with a person in charge and a budget |
| `mutu/dokumen/standar-mutu/standar-mutu.typ` | Quality standards with indicators and statements per standard; indicators meant to be measured from PDDikti where possible |
| Architecture notes of the institution, §3.3 (alignment, trace) and §9 S2 with its worked example | Statements as records with stable codes and versions; `derives from` links with a contribution statement; one indicator record shared by plans, standards, and accreditation items; realization computed where possible so a value opens to its source rows; breaks reported. Worked example on STMIK's own documents: no Renstra objective links to a mission or goal; programs and IKU are not linked; IKU 1.5 cites goal T5 while its content is mission M5; IKU 1.5 and IKU 3.2 have no measurement method |
| The SPMI application of Universitas Tazkia (aggregates only, local copy 11 Dec 2026) | 9 Renstra, 94 objectives, 314 IKU (67 marked IKT), 285 of them without a formula, 243 with yearly targets, **0 realizations**; 6 renop with 247 quality targets, 0 realizations. Targets are entered; nothing is ever measured against them |
| Modules 1 (units, positions, functions on a date), 4 (decrees adopt controlled documents, DEC-30), 5 (activity sources, ACT-02), 6 (accreditation status), 7 (duties kept apart from targets, OBL-04) | Who owns a plan line or an indicator, how a plan is adopted, what realizes a plan line |

## Problem in the current records

- Vision, missions, and goals are copied into the statute, RIP, Renstra, quality documents, and curricula; two quality standards quote a shortened vision. Nothing checks a copy against the canonical text.
- Links between levels are absent or written as text. No Renstra objective names the mission or goal it serves; programs and IKU hang from the same objective with no link between them; one IKU cites the wrong goal.
- IKU are written two ways: a table with baseline and yearly targets, or a sentence ("at least one MoU per year"). Neither states how the value is measured, from what data, by whom.
- Targets are never measured. The university's application holds 314 IKU and 0 realizations; STMIK has no record at all. RTM is meant to evaluate IKU attainment each semester and has nothing to read.
- Activities cite the plan they execute as text, sometimes a strategy the plan does not contain (benchmarking minutes, Module 5).

## Actors

| Actor | Does |
|---|---|
| The administrator of organization data and whoever carries the function `perencanaan` (Module 1, ORG-09d; R4) | Enters plans and their statements, links, indicators, and targets as adopted |
| Head of a unit | Prepares the unit's yearly Renop and its plan lines; approves the Renop of each child unit (R5) |
| Person in charge of an indicator (a position or function) | Reports realization of an indicator measured by hand, with its evidence |
| Whoever carries quality assurance (Module 1, ORG-09d) | Reads alignment gaps and attainment; the RTM reads attainment (Module 9) |
| Recorders of a unit (Module 5) | Link an activity to the plan line it executes |
| Any employee | Reads statements, plans, indicators, targets, attainment |
| An agent with a person's token | Enters the current plans from the document repository |

## Glossary

| Term | Meaning |
|---|---|
| Statement (*pernyataan*) | One vision, mission, goal, value, strategic objective, program, or plan line, with a stable code (M5, T1, S3, P3.1), its text, and its validity |
| Plan (*rencana*) | A document that groups statements for a scope and period: RIP (long term, 25 years in phases), Renstra (medium term, 5 years), Renop (short term, one unit, one year). The institution's yearly plan, called Renja in the current documents, is the Renop of the institution unit (R3) |
| Link (*turunan*) | A lower statement `derives from` one or more higher ones, with a one-line contribution statement |
| Indicator (*indikator*) | A measure with a definition, unit, direction (higher or lower is better), method of measurement, data source, and person in charge; IKU (key) or IKT (additional) is the plan's classification of it |
| Target | The value an indicator should reach for a scope (institution or unit) and period |
| Realization (*capaian*) | The measured value for a scope and period, with what it was measured from |
| Plan line | The lowest statement of a Renop: an action a unit commits to in a year, which activities execute (Module 5, ACT-02) |

## Requirements

### Statements and plans

- **STR-01** A statement records its kind, code, text, the plan it belongs to, and the period it is in force. Codes are stable across versions; a revised text is a new version of the same statement from a date (ADR-0005), and older versions stay readable.
- **STR-02** The chain starts at the statute, whose appendix states the vision, missions, goals, and values. These belong to the institution and have no plan period; they change only by decree (R1). Strategic objectives and programs belong to a Renstra; RIP focuses and phases to the RIP; plan lines to a Renop. Three kinds of plan, no more (R3).
- **STR-03** A plan records its kind, scope (the institution, or one unit for a Renop), period, and what adopted it (R5): for the RIP, the Renstra, and the institution's Renop, a decree (Module 4, DEC-30, adopting the plan's controlled-document revision); for a unit's Renop, prepared by the head of the unit, the approval of the head of the parent unit in this application (ADR-0005), without a decree. A plan without adoption is a draft and is not used by checks, targets, or links from activities.
- **STR-04** Statements show the unit structure at their date (Module 1): when faculties are inserted, a faculty Renstra and faculty Renop take their place between the institution's and the programs' without a change to the model.
- **STR-05** A study program (and later a faculty) has its own vision and missions, as statements of the unit, each deriving from the institution's vision or missions (R8). They are adopted by decree of the head of the institution, as the institution's plans are; accreditation assesses them (LAM INFOKOM criterion 1).

### Links and alignment

- **STR-10** A statement below the vision derives from one or more statements of the level above, each link with a contribution statement. The allowed levels: mission → vision; a unit's vision → the parent's vision; a unit's mission → a mission or goal of the parent; goal → mission; RIP focus → goal; objective → goal or RIP focus; program → objective; plan line → program, or a plan line of the parent unit's Renop for the same year; indicator → objective, program, or standard (Module 9).
- **STR-11** A link is part of the lower statement's version: it is adopted with the lower plan and is not changed outside a new version.
- **STR-12** A new version of a higher statement marks every link to it for re-confirmation by whoever maintains the lower plan, and lists the documents that quote it (STR-30).
- **STR-13** Inconsistencies in the chain are handled in three tiers (R9):
  - **Refused at entry**: a link that breaks the levels of STR-10; a code used twice in a plan; two versions of a statement in force on one date; a reference to a statement, indicator, or plan that does not exist. Links point only one level up, so a cycle cannot be entered.
  - **Found by query**, computed on reading, never stored, listed per plan and per unit: a statement with no link upward; a statement with nothing derived from it (for a program, no plan line in any Renop of a year, counted at the institution only, R3); a link to a superseded version or waiting for re-confirmation (STR-12); a plan line or target dated outside its plan's period; two plans setting different targets for one indicator, scope, and period; unit targets that cannot reach the parent's target under the indicator's aggregation rule; a target that moves against the indicator's direction from one period to the next; an indicator without a method; a target without realization after its period; a realization short of its target; a plan line without an activity in its year; an activity without a source (Module 5, ACT-50).
  - **Suspected, judged by a person**: indicators or statements whose text is near another's (text similarity in the database), duplicates to merge; a contribution statement that is empty, very short, or copied from another link; and findings filed through the agent API (STR-15). A person confirms or dismisses each with a reason; a dismissal is kept and holds until one of the texts changes. The application never decides whether a link fits.

  Each finding shows what is missing or conflicting, never a guessed link.
- **STR-14** The whole chain can be revised at once (R1): a new set of plans (statute appendix, RIP, Renstra, Renop) is prepared as drafts beside the set in force, the checks of STR-13 run on the drafts before adoption, and each plan takes effect from its adoption. The set it replaces stays readable with its gaps, for periods it covered. A draft with a second-tier finding about itself or the statements it derives from, or an unjudged finding of the third tier, cannot be adopted (R9). Findings about what lies below it (a statement nothing derives from yet, a program without a plan line) and about realization are reported but do not block, since lower plans are adopted after it and realization comes after adoption; the current documents recorded under STR-60 are exempt, since they are recorded as they were in force.
- **STR-15** The application has no AI service of its own (R9). An agent with a person's token reads the whole chain through the agent API (statements with codes, versions, and texts; links with their contribution statements; indicators, targets, realizations; plans and their adoption; the findings of STR-13) and files suspected findings (STR-13): the subjects, the kind (duplicate, contradiction, poor fit, text of a document differing from the record), and the reason. They enter the third tier of STR-13 for a person to judge.
- **STR-16** Copies of statements in documents outside this application (controlled documents, curriculum files, the website) are checked by such an agent against the canonical text (STR-30), not by this application.

### Indicators, targets, realization

- **STR-20** An indicator is defined once and cited by every plan, standard (Module 9), and accreditation item (Module 10) that uses it. Its definition records: name, unit (percent, count, score, grade on an ordered scale), direction, method of measurement, period kind (year, academic year, semester), person in charge, and its aggregation from units to their parent (sum, weighted average with its weight, minimum, none).
- **STR-21** The method of measurement is one of (R2):
  - **Computed**: a named query over this application's records (activities of a type with complete evidence, decrees in force, a program's accreditation status from Module 6, occurrences of Module 7 fulfilled on time). The value opens to the rows it counts.
  - **Reported**: entered by the person in charge for a scope and period, with what it was measured from: references to records of this application (A7 of Module 5), or a file held outside it (a PDDikti export, a tracer-study report).
  - **From another application** (PDDikti, SISTER, SILINCAH, HRIS): reported until that application is integrated; the indicator states the source so the switch needs no new definition.
- **STR-22** A target records the indicator, the scope (institution or unit), the period, and the value, with the plan that set it. A plan revision that changes a target is a new version from its date; realization is compared with the target in force for its period. A baseline is the realization of the period before the first target, entered as such.
- **STR-23** Targets may be set per unit below the institution (R6); the aggregation rule of STR-20 is required, with no default. Realization of a scope with an aggregation rule is computed from its units; a scope with rule *none* is reported directly.
- **STR-24** A realization entered by hand can be corrected with a reason; the earlier value stays readable. A computed realization for a closed period is frozen when the RTM of that period reads it (Module 9) and keeps the rows it counted.
- **STR-25** A sentence such as "at least one MoU per year" is recorded as an indicator with a target (count, at least 1, per year), not as text.

### Canonical text

- **STR-30** The canonical text of the vision, missions, goals, and values is read from this application: a page, a printable extract per date, and, after the integration phase, an API for the website and other applications. A list of documents that quote a statement (controlled documents of Module 3, curricula held outside) is kept with the statement so a revision lists what to re-issue.

### Plan lines and activities

- **STR-40** A plan line records the unit, year, program it derives from, its description, its person in charge (a position), its planned quarter or dates, and optionally the indicators it is expected to move.
- **STR-41** An activity cites plan lines as its source (Module 5, ACT-02, widened now). A plan line's page lists its activities with their completeness; a plan line with none in its year is a gap (STR-13).
- **STR-42** A unit's Renop covers the programs and indicators that apply to the unit, not every one of the institution's; a program with no plan line in any Renop of a year is a gap at the institution, not at each unit (R3).
- **STR-43** The Renop carries the year's targets for the unit (STR-23), so each plan line and its targets are read together.

### Curriculum

- **STR-45** The curriculum stays in its source (the curriculum files of the document repository, and SILINCAH): graduate profiles, CPL, CPMK, RPS, and the links between them. It cites the program's missions and goals by their codes (STR-01), published by this application (STR-30); this application holds no copy of the curriculum (R8).
- **STR-46** CPL attainment is an indicator measured in another application (STR-21), cited by program, curriculum version, and CPL code (for example `SI K2024 CPL-11`), so a Renstra IKU on learning outcomes names the program and curriculum it measures.

### Reading and reports

- **STR-50** Every employee reads the statements, plans, links, indicators, targets, and attainment.
- **STR-51** Trace in both directions, as one page per statement: up to the vision through its links; down to programs, plan lines, indicators with target and realization per period, and the activities with their evidence. From an activity, up to the plan lines and statements it executes.
- **STR-52** An attainment report per period lists, per indicator and scope: target, realization, met or not, and how it was measured. It is what the RTM reads (Module 9) and what accreditation cites (Module 10). Statements, indicators, and targets can be cited by reference (`pernyataan:<id>`, `indikator:<id>`, Module 5 A7).

### Starting data

- **STR-60** The current documents are recorded as they are, without repair (R1): the vision, missions, goals (statute appendix 2026), RIP 2024–2049, Renstra 2024–2029 with its IKU and yearly targets, and Renja 2024–2029 as the institution's Renop for each of its years, through the agent API, each plan adopted by the decree that adopted it. Links the documents do not state are not invented: they appear as gaps. A revised, fully linked set follows right after (STR-14), so the current set is the record of what was in force, not a base to edit.

### Test data

- **STR-61** Tests use an invented chain, not the institution's documents (R1): one branch linked completely from the statute down to evidence, and branches with one break of each kind that STR-13 checks, so every gap shows on the pages and in the reports.

## Out of scope for this module

| Item | Where |
|---|---|
| Quality standards, their statements, monitoring, audit, RTM | Module 9; standards cite indicators defined here |
| Accreditation instrument items and their mapping | Module 10; items cite indicators and statements defined here |
| Recurring duties | Module 7 (OBL-04) |
| Budget lines (RKAT) and their link to plan lines | The finance application, after integration |
| Computing indicators from PDDikti, SISTER, SILINCAH, HRIS data | After the integration phase (STR-21) |
| Rendering the RIP, Renstra, or Renop document from the records | Not planned; the documents remain controlled documents (Q1) |

## Questions for the product owner

| # | Question | Proposal |
|---|---|---|
| Q1 | ~~How are statements adopted, and does this application write the plan documents?~~ | R1: current documents recorded as they are; a revised set aligned from the statute to evidence follows at once; tests use an invented set with complete and broken links |
| Q2 | ~~How is realization measured?~~ | R2: one method per indicator, as proposed |
| Q3 | ~~Which plan levels are recorded?~~ | R3: RIP, Renstra, Renop per unit per year; the institution's Renja is the Renop of the institution unit |
| Q4 | ~~Who maintains the institution's plans?~~ | R4: the administrator and whoever carries the new function `perencanaan` |
| Q5 | ~~Who adopts a unit's Renop, and how?~~ | R5: the head of the parent unit approves it in the application; the institution's plans by decree |
| Q6 | ~~Targets per unit, and roll-up?~~ | R6: yes, with a required aggregation rule per indicator |
| Q7 | ~~Starting data~~ | Settled by R1: the current documents recorded as they are |
| Q8 | ~~The chain below indicators reaches curriculum~~ (R1: "to IKU/IKT, RPS, and evidence"): program learning outcomes (CPL), course outcomes (CPMK), RPS. These live in the curriculum JSON of the document repository and in SILINCAH. How does this application hold that link? | R8: program vision and missions recorded here; profile, CPL, CPMK, RPS stay in the curriculum source and cite them by code; CPL attainment from SILINCAH |
