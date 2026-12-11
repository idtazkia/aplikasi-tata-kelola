# Module 1: Organization — requirements

Status: **reviewed by the product owner, 10 Dec 2026.** Written from the institution's documents, then revised in review; the challenges, responses, and decisions are in `review.md`. All questions at the end are decided.

## Sources

| Source | Used for |
|---|---|
| Statuta STMIK Tazkia, Pasal 7, 9, 10, 13, 17, 20, 22, 25 | Powers of the Foundation, terms of office, acting arrangements, who appoints whom |
| Peraturan tentang SOTK STMIK Tazkia, Pasal 6, 7 | Units and reporting lines |
| `docs/01-vision-and-scope.md`, `docs/04-quality-attributes.md` | History never rewritten, no conflicting facts, a faculty level added without migration |
| Architecture notes of the institution (typed unit tree, decided 9 Dec 2026) | Unit types with allowed parents instead of fixed levels |

## Problem in the current records

Structure and appointments are known only from documents, and the documents disagree:

- The statute names the deputies *Wakil Ketua I (Akademik, Kerjasama & Kemahasiswaan)* and *Wakil Ketua II (Sarpras, Administrasi Umum & Keuangan)*; the SOTK names them *Wakil Ketua Bidang Akademik dan Kemahasiswaan* and *Wakil Ketua Bidang Sumberdaya dan Kerjasama*. Cooperation moved from one deputy to the other, and no record says when.
- The SOTK calls the head of a study program both *Koordinator Program Studi* and *Kepala Prodi*.
- "Who was head of this unit on that date" is answered by searching scanned decrees.
- One person holding two positions at once (common in a small institution) is visible only by reading both decrees.

## Actors

| Actor | Does |
|---|---|
| Administrator of organization data (a staff member of the secretariat) | Maintains unit types, units, positions, persons, holders |
| Any staff member | Looks up the structure and who holds what, now or on a past date |
| Other modules (Register, Decrees, Access) | Read units, positions, holders |
| Other applications (SILINCAH, HRIS) | Read units and holders through an API, built in the integration phase (Q6) |

Who may change what is decided in the Access module; until then every page is open on the developer's machine.

## Glossary

| Term | Meaning |
|---|---|
| Unit (*unit*) | A part of the organization: the institution itself, a study program, a section (*bagian*), a laboratory, a faculty later |
| Unit type (*jenis unit*) | Category of a unit; decides which types it may sit under |
| Position (*jabatan*) | A role in a unit that a person holds: Ketua, Wakil Ketua I, Kepala Bagian, Koordinator Program Studi |
| Holder (*pemegang jabatan*) | A person holding a position for a period, with a status |
| Definitive (*definitif*) | Appointed holder for a term |
| Acting (*Pelaksana Tugas*, *Pejabat*) | Appointed while the position is vacant, until a definitive holder is appointed (Statuta Pasal 10: Pejabat Ketua) |
| Daily acting (*Pelaksana Harian*, Plh; the statute writes PH) | Stands in while the holder is temporarily unable to act; the holder stays in office (Statuta Pasal 10) |
| Validity period | Dates from which and until which a fact holds; open-ended when the end is unknown |

## History: changes, corrections, and deletion

The module keeps a stable historical record. For any past date it must answer three questions: what the structure was, who held each position, and what each unit and position was called, so that a document issued on that date is shown with the names it carried.

The general rules are in ADR-0005: edits are changes or corrections, facts in effect have no free edit, changes are grouped with an effective date and a basis, corrections are deliberate, nothing in effect is deleted, and any record can be seen as of a date. This module's specifics:

| Specific | In this module |
|---|---|
| Attributes with history | Unit: name, code, parent. Position: name, code, unit, reporting line. Holder: period and status. Absences. Acting policy |
| Change items | Establish, rename, move, dissolve a unit; establish, rename, move, abolish a position; change a position's reporting line; merge and split units; change the acting policy |
| Erratum | A typo in a name or code; a wrong date entered |
| Printed on documents | Names and codes of units and positions, holders' names and titles |
| Approval route | Ketua proposes, Senate considers where the statute requires, Foundation decides (ORG-25b) |

## Requirements

Each requirement has an ID used in tests and commit messages.

### Unit types

- **ORG-01** Unit types are maintained as data (done in Module 0).
- **ORG-02** For each unit type, the types it may sit under are maintained as data. The governing body type (the Foundation, *Yayasan*) sits under nothing; the institution sits under it.
  - *Acceptance:* with rules "prodi under institusi" and "prodi under fakultas", placing a study program under a section (*bagian*) is refused with a message naming both types.
  - *Acceptance:* adding the type *fakultas* and its rules requires no schema change (quality attribute: change of structure without migration).

### Units and the structure over time

- **ORG-02a** The Foundation is one unit at the root of the tree, holding only the positions that act on the institution (the chair of the Foundation, who signs appointments and receives the Ketua's accountability). Its internal structure (patrons, board, supervisors) is not recorded (Q5).
- **ORG-03** A unit has a code, a name, a type, and a validity period (established on, dissolved on).
- **ORG-04** A unit sits under one parent unit at any date. The parent link has its own validity period, so a unit can move.
  - *Acceptance:* a study program sits under the institution until 31 Dec 2027 and under a new faculty from 1 Jan 2028. The structure on 1 Jun 2027 shows it under the institution; on 1 Jun 2028, under the faculty.
  - *Acceptance:* a second parent for an overlapping period is refused.
  - *Acceptance:* a link that would make a unit its own ancestor is refused.
  - *Acceptance:* a parent link outside the validity of either unit is refused.
- **ORG-05** A unit's name and code have their own history. A renamed unit keeps its identity; for any date, the name and code valid on that date are shown.
  - *Acceptance:* a section renamed on 1 Mar 2027 shows its old name for 15 Feb 2027 and its new name for 15 Mar 2027.
- **ORG-06** The structure can be displayed as a tree for any date, with the names valid on that date. Every organization page has an "as of" date, defaulting to today, and each unit and position has a history timeline.
- **ORG-06a** A unit is dissolved by ending its validity, never by deletion. Its positions and parent links end with it or earlier.
  - *Acceptance:* dissolving a unit that still has a child unit or a position with a holder after the dissolution date is refused, listing what is still open.
- **ORG-06b** When units merge or split, each new unit records which dissolved units it succeeds, so a history can be followed across a reorganization.
  - *Acceptance:* sections A and B merge into C on 1 Jan 2028. C lists A and B as predecessors; A and B list C as successor.

### Positions

- **ORG-07** A position has a code, a name, and a validity period. Its name and code have their own history, as for units (ORG-05).
  - *Acceptance:* the statute and the SOTK give the second deputy different portfolios. Recorded as one position renamed on the SOTK's effective date, a decree dated before shows the old title and one dated after shows the new title.
- **ORG-07a** A position belongs to one unit at any date. The link has its own validity period, so a position can move to another unit and keep its identity and current holder.
  - *Acceptance:* a laboratory head position moves from the academic section to a new technical unit on 1 Aug 2027. The structure on 1 Jul 2027 shows it under the academic section; on 1 Sep 2027, under the technical unit; its holder is unchanged.
- **ORG-07b** A position is abolished by ending its validity, never by deletion.
- **ORG-07c** A position that signs documents may carry its position code in the digital signing application (Tawqi), for example `kaprodi.si`. Positions that do not sign have none. Module 1 only stores the code; nothing calls Tawqi yet.

- **ORG-07d** A unit names its head position explicitly, with a validity period: at most one per unit at any date, and the position must belong to that unit for the whole period (ORG-07a). It is set and ended by change set like other organization facts. Modules that need "the head of a unit" (notification of overdue activities, auditees, obligations) read this record and never derive the head from reporting lines, which would resolve differently as the lines change. *Added by Module 5 review R7, 11 Dec 2026.*
- **ORG-08** A position states which position its holder reports to, with a validity period. The reporting line is a second relation, separate from the unit tree: a study program sits under the institution, but its head reports to the Wakil Ketua I (SOTK Pasal 7). Reporting lines change through change sets like every other structural fact.
  - *Acceptance:* cooperation moves from one deputy's portfolio to the other's on the SOTK's effective date. The org chart for a date before shows the cooperation unit's head reporting to the first deputy; for a date after, to the second.
  - *Acceptance:* a reporting line that would make a position report to itself, directly or through others, is refused.
- **ORG-08a** The org chart for a date is drawn from reporting lines, as in the SOTK's appendix; the unit tree is a separate view. Reporting lines also decide who designates a Plh (ORG-12b); letter disposition, the direct superior for appraisal, and escalation may use them later.
- **ORG-09** A position has one seat. Positions with several seats are not modelled; several people sitting together are a body (ORG-09a).

### Bodies and functions (added 11 Dec 2026, from Module 6 design review A3)

Grounding: PP 4/2014 Pasal 28 and 29, restated in Permendikbud 139/2014: an institution consists of five elements (*unsur*: penyusun kebijakan, pelaksana akademik, pengawas dan penjaminan mutu, penunjang akademik, pelaksana administrasi), its minimum organs are bodies with members (Senat, Satuan Pengawas Internal, Dewan Penyantun), and a private institution's organization is set by its foundation (Pasal 31). The 2026 SPMI guideline lets quality assurance be a dedicated unit, the structural officials, an ad-hoc team, or a combination.

- **ORG-09a** A body (*badan*) is a group of members with a period and the decree that formed it: permanent and statutory (Senat, Satuan Pengawas Internal, Dewan Penyantun) or temporary (a task force, an audit team, a committee). It belongs to a unit of the tree (the institution, a faculty) for scope, and is not itself a unit: it has members, not subordinate units.
- **ORG-09b** A membership is dated and has a role: `ketua`, `sekretaris`, or `anggota`. A member sits either ex officio, by a position (whoever exercises the position on the date is the member, as for signing), or in person (an elected lecturer, an external expert, who need not be an employee). Each is set and ended by change set with its decree.
- **ORG-09c** A body's rules on membership are data of that body, checked when a change set is enacted: the roles it must have (one `ketua`, one `sekretaris`), positions that may not hold a role (the Senate's `ketua` and `sekretaris` are not leaders of the institution, Permendikbud 139/2014), and a minimum number of members (Dewan Penyantun: five).
- **ORG-09d** A function (*fungsi*) is a responsibility the institution must carry, independent of who carries it; the list is reference data, starting with `penjaminan_mutu`. A function is assigned, with a validity period, a scope (a unit of the tree; the assignment covers that unit and the units below it), and the decree that made it, to one of: a unit (its officials carry it), a position, or a body (its members). Several assignments may hold at once with different scopes (a QA centre for the institution, a deputy dean for each faculty).
- **ORG-09e** Who carries a function for a unit on a date is answered by Module 1, as the head of a unit is (ORG-07d): the assignment whose scope is nearest above that unit, resolved to persons (the officials of the assigned unit, the person exercising the position, or the body's members). No assignment is an error, logged and reported to the administrator, never an empty answer taken as nobody.
- **ORG-09f** The Senate is a body. Its existing record (a unit of type `senat` with the position Ketua Senat) is migrated: the body takes the unit's period and decree; Ketua Senat becomes the `ketua` membership, held ex officio by that position, so approval routes that name Ketua Senat (ORG-25b) keep working. No installation holds data yet, so the migration is made in the history it imports: Ketua Senat becomes a position of the institution unit, and the Senate is formed as a body with its members.

### Persons and holders

- **ORG-10** An employee is recorded with a minimal employee record: full name, academic titles before and after the name, office email (used for login later), mobile phone, NIP, and NIDN (optional, lecturers only). Job assignments (holdings) and, later, memberships are kept in this application. Payroll, attendance, leave, and the rest of an employee's file are not. When the institution joins an HR application, that application becomes the owner of the employee record and this one reads it; holdings stay here.
  - *Acceptance:* saving an employee without NIP, office email, or mobile phone is refused; without NIDN, accepted.
- **ORG-10a** A person who is not an employee (the Foundation's personnel, ORG-02a) is recorded with full name, academic titles, an email address, and mobile phone; no NIP.
- **ORG-10b** Only an employee may hold a position that carries a Tawqi code (ORG-07c). Tawqi requires the signer's NIP, and the institution's signers are its employees.
  - *Acceptance:* recording the chair of the Foundation without an NIP is accepted; appointing a non-employee to a position with a Tawqi code is refused.
- **ORG-11** A holder record links a person to a position for a period, with a status: definitive, acting (*Pelaksana Tugas* / *Pejabat*), or daily acting (*Pelaksana Harian*).
- **ORG-11a** Every fact with history (a unit's establishment, rename, move, dissolution; a position's establishment, move, abolition; a holding) states its basis, chosen explicitly with no default: a decree (cited as text until the Decrees module exists), other evidence (named: a PDDikti report, minutes, a signed letter), or undocumented (with a note on how the fact is known).
  - *Acceptance:* saving a holding without choosing a basis is refused.
- **ORG-11b** A date may be marked approximate when only the month or year is known. The best-known date is stored for period calculations; the marker shows that it is not exact.
- **ORG-12** A position has at most one definitive or acting holder at any date.
  - *Acceptance:* entering a second definitive Ketua for an overlapping period is refused, naming the existing holder and period.
  - *Acceptance:* a daily acting holder may overlap the definitive holder (that is its purpose), but not another daily acting holder of the same position.
- **ORG-12a** Acting holders, by kind (provisional policy; see the note below):
  - A *Pelaksana Tugas* (Plt; the statute's *Pejabat*) fills a vacancy. It does not overlap a definitive holder, and is designated by decree of whoever appoints the definitive holder of that position (for the Ketua and Wakil Ketua: the Foundation).
  - A *Pelaksana Harian* (Plh) covers an absence of the holder and overlaps that holder. At most one Plh per position at a time.
- **ORG-12b** An absence of a holder is recorded with its period and basis (for example, a travel assignment letter). A Plh holding lies within an absence of the holder it stands in for.
  - For the Ketua the Plh follows from the statute (Pasal 10): on recording the Ketua's absence, the application proposes the Wakil Ketua I, or the Wakil Ketua II when the Wakil Ketua I is absent too.
  - For other positions, the Plh is designated by letter of the position the holder reports to (ORG-08).
  - *Acceptance:* recording an absence of the Ketua from 3 to 7 Mar 2027 proposes the Wakil Ketua I as Plh Ketua for that period; if the Wakil Ketua I is also absent on those dates, the Wakil Ketua II.
- **ORG-12c** A Plh is meant for short absences. A Plh holding longer than the maximum set in the acting policy (30 days at present) is accepted with a warning that a Plt should be designated (policy rule, reported as in ORG-15).
- **ORG-12d** The acting policy states, per document type, whether a Plh and a Plt may sign it. At present: a Plt signs everything except decisions on structure, appointments, and budget; a Plh signs routine documents only. *For decrees this was revised in the Decrees review (Module 4, R4): a Plt signs every decree, a Plh none. For activity documents likewise (Module 5, 11 Dec 2026): Tawqi has no acting holder beside the definitive one, so a Plh signs nothing sent to Tawqi.* This module keeps the policy; the modules that issue documents (Register, Decrees) enforce it, and Tawqi is told who may sign what (review R13).
- **ORG-12e** On documents, an acting holder signs with their own name and the position's title as of the date prefixed by "Plh." or "Plt.", e.g. "Plh. Ketua STMIK Tazkia". ORG-19 returns the prefixed title for an acting holder.
- **ORG-12f** The acting policy (the 30-day maximum, the document types per kind) is data, changed through a change set with an effective date (ADR-0005), not in code.

*Note on the acting policy.* The statute covers only the Ketua (Pasal 10), and the Foundation has no written rule on acting holders. ORG-12a to ORG-12f record a provisional policy chosen in review (R16), modelled on the government's rules for acting officials (UU 30/2014 Pasal 14), which do not bind a private institution. It changes by change request when the institution adopts a written rule.

- **ORG-13** A person may hold several positions at the same time (*rangkap jabatan*).
- **ORG-14** A holder's period lies within the position's validity.
- **ORG-15** Terms of office: Ketua, Wakil Ketua, KPS, Kepala Laboratorium, Kepala Bagian, and LPPM heads serve five-year terms, at most two consecutive (Statuta Pasal 9, 20, 22, 25). The application accepts a holding that breaks the limit and shows a warning on the holder, the position, and a list of warnings; it does not refuse it (Q2).
  - *Acceptance:* recording a third consecutive five-year term for a KPS is saved, and the holding shows "exceeds two consecutive terms (Statuta Pasal 20)".

### Making changes

- **ORG-21** Changes to the structure are made through a change set (*perubahan struktur*) with an effective date and a basis (the decree, cited as text until the Decrees module exists). Its items: establish a unit, rename a unit or position, move a unit, move a position, dissolve a unit, establish or abolish a position, merge or split units with successor links. A single rename is a change set with one item; there is no second path.
- **ORG-22** A change set is drafted first. A draft changes nothing that other users see.
- **ORG-23** Before enactment the change set shows the structure on the day before and on the effective date side by side, with differences marked.
- **ORG-24** Before enactment the change set lists its consequences, and refuses enactment while any is unresolved: a dissolved unit that still has child units or positions after the date, a holder whose term runs past the abolition of the position, a position left without a unit.
  - *Acceptance:* a change set dissolves a section whose head's term ends a year later. Enactment is refused until the change set also ends that holding or moves the position.
- **ORG-25** Enactment applies every item of the change set at once, or none. The effective date may be in the future: views before that date are unaffected.
  - *Acceptance:* a change set enacted on 15 Dec 2027 with effective date 1 Jan 2028 leaves the structure shown for 31 Dec 2027 unchanged and shows the new structure from 1 Jan 2028.
- **ORG-25a** A change set is enacted only after formal approval. It moves through these states: draft, submitted, in approval, approved, enacted; or returned (back to draft with notes), rejected, withdrawn by its proposer. ~~Enactment of an approved change set happens on its effective date.~~ Revised while implementing (design, section 4), confirmed by the product owner on 10 Dec 2026: the final approval enacts the change set; a future effective date still leaves views before it unchanged (ORG-25).
- **ORG-25b** The approval route is data, set per kind of change item, following the statute: the administrator drafts; the Ketua proposes (Statuta Pasal 7); the Senate gives consideration where the statute requires it (appointments of Ketua, Wakil Ketua, KPS, Kepala Laboratorium, LPPM heads: Pasal 9, 17, 22); the Foundation decides (Pasal 7: it sets the structure and its personnel on the Ketua's proposal). A change set containing several kinds of item follows the union of their routes. Changing a route is itself recorded with an effective date.
  - *Acceptance:* a change set that only renames a section skips the Senate step; one that also appoints a KPS includes it.
- **ORG-25c** Each step is performed by the holder of the position the route names, as of the date of the step, including a daily acting holder (*Pelaksana Harian*) while the holder is absent (Statuta Pasal 10). A body (Senate) acts through the position that records its decision (its chair or secretary), citing the minutes.
  - *Acceptance:* while the Wakil Ketua I is recorded as Pelaksana Harian Ketua, the proposal step is offered to the Wakil Ketua I and recorded as "Plh. Ketua".
- **ORG-25d** Every step records who acted, in which capacity, when, the decision (approve, return, reject), and a note; return and reject require a note. The proposer cannot perform an approval step on their own change set.
- **ORG-25e** A submitted change set cannot be edited. Editing requires returning it to draft, after which approval starts again from the first step.
- **ORG-25f** The persons due to act on a step are notified, and so is the proposer when the change set is returned, rejected, approved, or enacted.
- **ORG-25g** Facts the institution does not decide follow a record-only route: the change set is drafted, checked, and enacted by the administrator with its basis cited (the Foundation's deed or decision), without approval steps. It applies to the Foundation's own unit and positions, such as a new chair of the Foundation.
  - *Acceptance:* a change set appointing a new chair of the Foundation, citing the Foundation's deed, is enacted without approval steps; a change set that also renames an institution unit is refused on the record-only route.
- **ORG-25h** History entered at go-live (Q7) follows an import route: change sets enacted by the administrator with the basis as recorded (decree, other evidence, or undocumented), without approval steps, since the approval happened outside this application. The import route is distinct from the record-only route, so that lists and reports can tell imported history from facts entered afterwards.
  - *Acceptance:* a change set on the import route dated 2019 is enacted without approval steps; the list of facts without a decree (ORG-20a) can be filtered to imported facts.
- **ORG-26** Every change to a unit or position links to the change set that made it, so its history shows why and on what basis it changed.
- **ORG-27** Correction is a separate action, not the default edit. It requires a reason and first shows what refers to the value being corrected (for a name: the documents issued under it). It is recorded with the value before and after.
- **ORG-28** Unit types are reference data and keep plain editing (Module 0); a type is not printed on documents. A type used by any unit cannot be deleted.

### Queries

- **ORG-16** Who held a given position on a given date, with status, the position's title on that date, and its unit on that date.
- **ORG-17** Which positions a given person held, now or over time.
- **ORG-18** Vacant positions on a given date: positions without a definitive or acting holder.
- **ORG-19** Names as of a date, for other modules. Given a unit or position and a date, the module returns the name and code valid on that date. Modules that show documents (Register, Decrees, Activities) use it, so a document issued before a rename keeps showing the names it was issued under, in lists and searches as well as in its signed file.
  - *Acceptance:* a decree issued on 10 Jan 2027 by a section renamed on 1 Mar 2027 is listed in March with the section's old name.
- **ORG-20** Removing a record is allowed only when it was entered by mistake: it was never in effect according to anything else in the application and nothing refers to it. Otherwise the user is directed to end its period instead.
- **ORG-20a** Facts without a decree, as of a date: every unit, position, and holding in effect on that date whose basis is other evidence or undocumented. The quality unit uses the list to record a finding and its corrective action.
  - *Acceptance:* a current holder recorded as undocumented appears in the list until a decree is cited as basis.

## Out of scope for this module

| Item | Where |
|---|---|
| Who may edit organization data | Access module |
| Decrees as data (a decree that establishes a unit or appoints a holder) | Decrees module; until then the basis is cited as text |
| Multi-seat positions, bodies, teams, committees | Q1: deferred until single-seat positions have been tried with real data |
| Age limits for positions (Statuta Pasal 9) | Needs birth dates and academic rank from HR; not stored here |
| API offered to other applications | Integration phase (`docs/05-build-order.md`), Q6 |

## Questions for the product owner

| # | Question | Why it matters | Proposed answer |
|---|---|---|---|
| Q1 | ~~Are multi-seat positions and memberships of bodies in this module?~~ | | Decided in review (R9): single-seat positions only for now. Multi-seat positions and bodies are designed after simulating the structure with single-seat positions. Bodies, memberships, and functions added on 11 Dec 2026 (ORG-09a to ORG-09f), when Module 6 needed to name who carries quality assurance |
| Q2 | ~~Is the two-term limit refused, or reported?~~ | | Decided in review (R9): reported as a warning, not refused |
| Q3 | ~~Is the reporting line needed in this module?~~ | | Decided in review (R10): recorded now as a relation between positions with history, shown in the org chart only (ORG-08, ORG-08a) |
| Q4 | ~~Must past names of units and positions be kept?~~ | | Decided in review: yes, names and codes keep history (ORG-05, ORG-07, ORG-19) |
| Q5 | ~~Is the Foundation a unit in this tree?~~ | | Decided in review (R11): one Foundation unit at the root with only the positions that act on the institution (ORG-02a); its own facts follow a record-only route (ORG-25g) |
| Q6 | ~~Does SILINCAH need an API in this module?~~ | | Decided in review (R8): the API this application offers is deferred to the integration phase, which defines one structure for SILINCAH, Tawqi, and the other consumers. Calling other applications' published APIs is not deferred |
| Q7 | ~~How far back is history entered at go-live?~~ | | Decided in review (R6): from the founding. Facts without a decree are recorded with their actual basis (ORG-11a, ORG-11b) and listed (ORG-20a); no document is created afterwards with a past date; where a formal basis is needed now, a confirming decree is issued, dated on its issue date, confirming the appointment from its actual start |
| Q8 | ~~Who enacts a change set?~~ | | Decided in review (R7): enactment follows formal approval in the application (ORG-25a to ORG-25f). Approval steps need user identity, so they are built after the Access module |
| Q9 | ~~*Raised by the answer to Q8 (see review R7).* How does the Foundation act in the approval?~~ | | Decided in review (R11): the administrator records the Foundation's signed decree as the decision step, acting on behalf of the chair of the Foundation; the Foundation has no accounts |
| Q10 | ~~*Raised by reading Tawqi's API for R8.* Tawqi keeps its own positions and holders: which is the source?~~ | | Decided in review (R12): each is the source of its own fact (organizational holding here; signing authority in Tawqi), both based on the same decree. Module 1 stores the Tawqi code (ORG-07c). Module 4 compares today's holders through Tawqi's application API and flags mismatches, an early dismissal not yet ended in Tawqi first. Target after go-live: this application is the only place signer assignments are made; it pushes them to Tawqi, and Tawqi's signer management is locked for this institution's installation. That needs a change request to Tawqi (see review R13) |
| Q11 | ~~*Raised by the answer to Q10 (see review R13).* Should a person carry an NIP?~~ | | Decided in review (R14): yes, as part of a minimal employee record (ORG-10) |
| Q12 | ~~*Raised by the answer to Q11 (see review R14).* Which fields are required for a person who is not an employee?~~ | | Decided in review (R15): two kinds of person; non-employees have no NIP and cannot hold a signing position (ORG-10a, ORG-10b) |
| Q13 | ~~*Raised by the reviewer in R14.* Acting holders: kinds, designation, authority, title on documents, time limit~~ | | Decided in review (R16): provisional policy ORG-12a to ORG-12f |
| Q14 | ~~*Raised by the decision to import history (Q7, R6).* Which route does imported history follow?~~ | | Decided in review (R17): a separate import route without approval steps (ORG-25h) |
