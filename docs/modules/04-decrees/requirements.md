# Module 4: Decrees — requirements

Status: **reviewed by the product owner, 11 Dec 2026.** The review is in `review.md`: a generic template here with the institution's letterhead in the installation repository (R1), Q2–Q5 as proposed (R2), and read access set per decree (R3).

## Sources

| Source | Used for |
|---|---|
| `keputusan/` in the institution's document repository: 33 decrees of 2024–2026, 15 drafts, 3 Foundation decrees about the institution, each with a JSON source, a Typst source, and a signed scan | Parts of a decree (considerations, legal basis, decision clauses, signer, copies), volume (27 in 2024, 1 in 2025, 5 in 2026), how drafts become decrees |
| `registri/PENOMORAN-NASKAH.md`, `registri/dokumen.json`, `registri/arsip-sk-lama.json` | Numbers, amendments by a new number with `mengubah`/`mencabut`, the archive index |
| Architecture notes of the institution (§3.3, §3.3.2, §4, §7) | Decrees as data: establish or dissolve a unit or position, appoint a person for a term, adopt a version of a standard; current structure and holders computed from decrees in force; no hand-signed path for decrees issued here; every assignment decree kept here permanently, with a per-person index |
| Tawqi developer guide (`docs/developer-guide/README.md` in Tawqi) | Signing contract: submission by position code, webhook with HMAC, polling, rejection kinds, revocation, positions API |
| Module 1 (change sets, approval routes, holders on a date, acting policy ORG-12d, Tawqi code ORG-07c, review R12–R13), Module 2 (roles, audit), Module 3 (allocation, inserted numbers, cancellation, controlled documents) | What a decree changes, who signs, which number it carries |

## Problem in the current records

- Who held which position on a date is read from scanned decrees; the application now records holdings (Module 1), but each one cites its decree as text.
- A decree that amends or revokes another says so only in its text. Which decrees are in force today cannot be listed.
- Terms stated in decrees (five years for a Ketua, a semester for a committee) end without anyone being reminded.
- Drafts carry placeholders (`<NOMOR>`, `<TANGGAL PENETAPAN>`, `<NAMA DOSEN SI>`) that must be filled by hand at signing; the number, date, and signer's name can disagree with the register and with the signed scan.
- Decrees are signed by hand and scanned. From Tawqi's go-live, every decree issued by this application is signed in Tawqi; there is no paper path.

## Actors

| Actor | Does |
|---|---|
| Administrator of organization data | Drafts a decree, attaches its decisions, submits it for signing, records an external decree, imports the archive |
| Drafting unit: whoever may record for the unit (Module 5, R2) | Drafts a decree for the unit, names its reviewers, sends it for review, corrects it when it is returned (DEC-60) |
| Reviewer: whoever exercises a named position | Approves the text or returns it with comments, before it is signed (DEC-62) |
| Signer (the official exercising the issuing position, ORG-12b) | Signs or rejects in Tawqi; never signs in this application |
| Readers of a decree | Read the decrees given to them (DEC-50) |
| Officials on the approval route (Module 1) | Approve the change set a decree carries, before it is signed |
| Any employee | Reads the decrees naming them |
| Tawqi | Signs, reports the outcome by webhook, serves the signed PDF and today's signers |

## Glossary

| Term | Meaning |
|---|---|
| Decree (*Keputusan*, SK) | A document of type `SK` (Module 3) issued by the Ketua or the Senate, or received from the Foundation or an external body |
| Decision clause (*diktum*) | A numbered clause: KESATU, KEDUA, … Either text only, or text with a decision as data |
| Decision as data | A clause the application acts on: appoint, end a holding, a structural change item (Module 1), adopt a revision of a controlled document (REG-31) |
| Effective date | The date the decree takes effect. Usually the date it is set; may be earlier for a confirming decree (Module 1 review R6) |
| In force | Set, effective, not past its end date, not revoked, and not entirely amended |

## Requirements

### The decree as a record

- **DEC-01** A decree records: issuer (Module 3 code), subject (*tentang*), considerations (*menimbang*), legal basis (*mengingat*), matters noted (*memperhatikan*), decision clauses in order, place, date set, effective date, end date when it has one, signer, copies (*tembusan*), and attachments. Each list item is its own row, so a legal basis can link to another decree (DEC-21).
- **DEC-02** Names and titles printed in a decree (the signer, appointees, positions, units) come from Module 1 as of the date set (ORG-19, D1), not typed. A rename later does not change a decree already set.
- **DEC-03** A draft has no number and no date. Nothing in a draft is a placeholder to be filled by hand: the number, date, and signer are filled when the decree is set (DEC-10).
- **DEC-04** A decree is never edited once set. A typing error is corrected by an erratum letter (REG-21); a change of substance by an amending decree (DEC-20).

### Setting and signing

- **DEC-10** Submitting a draft for signing sets the decree: the number is allocated from the issuer's `SK` register (Module 3), the date set is that day, the signer is whoever exercises the issuing position that day, and the PDF is rendered with the institution's letterhead and submitted to Tawqi (pattern A, `SINGLE`, by the position's Tawqi code, ORG-07c). The PDF carries the number, so the number is allocated before signing.
- **DEC-11** The application refuses to submit when Tawqi would refuse, and says why: no Tawqi code on the issuing position, nobody exercising it, or `GET /positions/{code}` reports no holder in term (`409`) or a holder not yet activated.
- **DEC-18** A decree and its attachments are one document (decided 12 Dec 2026): the attachments follow the decree in the PDF sent to Tawqi, so one signature covers both and a change on any page shows. Each attachment page names the decree it belongs to, with its number and date. An attachment is a PDF that can be joined without losing anything; a locked file, or one with form fields or a digital signature of its own, is refused when it is added. A decree larger than Tawqi accepts is refused before a number is allocated.
- **DEC-12** The acting policy for decrees (ORG-12d, as decided in review R4): a Plt signs every decree, since a Plt fills a vacancy and holds the position's authority; a Plh signs no decree. A decree due while a Plh exercises the position waits until the holder returns, and the application says so. This is the institution's policy, not a limit of Tawqi, which has acting holders since release 2026.12.12.
- **DEC-13** While Tawqi has not signed, the decree is shown as waiting for signature and its unsigned PDF is never offered as the decree.
- **DEC-14** The outcome arrives by Tawqi's webhook, verified by its HMAC signature and taken once per delivery ID; a decree waiting longer than expected is checked by polling `GET /documents/{id}`. `SIGNED`: the signed PDF is stored, the register entry becomes `ditetapkan` with that file (REG-20), and the decree's decisions take effect (DEC-30). `REJECTED` by the signer: the reason is shown, the number is cancelled with that reason (REG-20), and the decree returns to draft; it takes a new number when submitted again (R2). `REJECTED` because the holder's holding or term ended: the outcome is accepted and the decree waits for the new signer with its number kept. It is re-rendered for the new holder and resubmitted, with every signer signing again, once someone exercises the position here and Tawqi has that person as an activated holder: checked when the outcome arrives, by the scheduled check, and from the decree's page. Until then the page shows why it waits, and the person who submitted it is told. Tawqi mirrors appointments made here, so its holding ends only after this application's change set; that change set's page lists the decrees it will send again (decided 11 Dec 2026).
- **DEC-15** Tawqi is unavailable: nothing is issued, the failure is shown to the administrator and logged; no retry in the background and no unsigned issue (Tawqi developer guide, Errors).
- **DEC-16** A decree signed in error is revoked in Tawqi with a reason (`POST /documents/{id}/revoke`) only together with the decree that revokes it (DEC-20); the verify page then shows it as revoked.
- **DEC-17** The PDF is rendered with Typst from the decree template in this repository. The template's letterhead is generic (an invented institution); an installation supplies its own letterhead from its installation repository (ADR-0002), and the application refuses to start when the configured letterhead is missing (R1).

### Drafting by units and review

Added 12 Dec 2026 (review R5). A change set has its approval route (DEC-31); the text of a decree had no check between the administrator and the signer.

- **DEC-60** A unit drafts its own decrees. Whoever may record activities for a unit (officials of the unit or of a unit above it, and persons granted the recorder role) drafts for it, reads its drafts, and edits them; the administrator drafts for any unit or for none, and edits every draft. Change sets stay with the administrator, and so do allocation of the number and submission for signing.
- **DEC-61** A draft names its reviewers as positions, each with one of two roles: *telaah* (checks the text) or *pertimbangan* (a body, the Senate, considers it in a meeting). There is no default list.
- **DEC-62** Sending a draft for review locks it. All reviews are open at once; considerations open after every review is approved, so the body considers the final text. Each step is decided by whoever exercises the position that day, a Plh included, as approval or as return with a comment. A consideration names the minutes of the meeting.
- **DEC-63** One return ends the round and makes the decree a draft again, with the comment shown. Sent again, it starts a new round in which every reviewer decides anew, since the text may have changed. Earlier rounds stay visible.
- **DEC-64** The person who sent the decree for review decides none of its steps. A draft whose reviewer could only be its sender is refused when it is sent, and so is one whose reviewer position nobody who can sign in exercises.
- **DEC-65** A decree is submitted for signing after its review. The administrator may submit a draft of no unit without one, stating why; the reason is kept with the decree and in the audit trail. A unit's draft is always reviewed.
- **DEC-66** The drafting unit or the administrator takes a decree back from review, or from an approved review, with a reason. It is a draft again and needs a new round.
- **DEC-67** A decree rejected by its signer is a draft again (DEC-14) and needs a new round, or a new reason.
- **DEC-68** Until it is sent to its signer, a decree is read by the administrator, its drafting unit, and its reviewers, not by the readers chosen for it. The drafting unit, and the persons who decided a step, read it afterwards too. A unit that drafts sees only the decrees it may read when it cites, amends, or revokes one.

### Amendment, revocation, validity

- **DEC-20** A decree may amend (*mengubah*) or revoke (*mencabut*) earlier decrees, wholly or by clause. The relation is recorded as data, not only in the text, and an earlier decree's page shows what amended or revoked it.
- **DEC-21** A legal basis that is a decree of this institution links to it. A decree that is not in force on the date set cannot be cited as basis without a warning.
- **DEC-22** The application lists the decrees in force on any date, and the history of each subject (all decrees on the statute, on the curriculum of a program).
- **DEC-23** A decree with an end date, or with an appointment whose term ends, is listed to the administrator a set number of days before (configuration of the installation, no default).

### Decisions as data

- **DEC-30** A decision clause may carry decisions the application acts on: appoint a person to a position with status and term; end a holding; the structural change items of Module 1 (ORG-21); adopt a revision of a controlled document (REG-31). A decree with such clauses carries one change set (Module 1) whose basis is the decree itself, not text, with the decree's effective date. The change set is enacted when Tawqi reports `SIGNED`.
- **DEC-31** The change set's approval route (Module 1, ADR-0005) runs before the decree is submitted for signing: a decree cannot be signed while its changes are not approved. When the route's last step belongs to the decree's issuing position, the signature in Tawqi completes that step; the official does not decide twice (R2).
- **DEC-32** Revoking or amending a decree does not undo its decisions silently. A revoking decree that should end an appointment carries an explicit "end holding" decision; the application lists the holdings and units whose basis is a decree no longer in force, for the administrator to act on.
- **DEC-33** Each person's assignments are listed from the decrees naming them: appointments, terms, ends, with the decree of each (architecture §3.3.2).

### External decrees and the archive

- **DEC-40** A decree received from the Foundation, the ministry, or an accreditation body is recorded with its own number (agenda entry, REG-30), file, date, effective date, and its decisions as data, which take effect through Module 1's record-only route (ORG-25g) (R2).
- **DEC-41** The 2024–2026 decrees are imported as hand-signed scans, marked as such, with their number linked to the register archive (REG-50) and their text and relations as far as the document repository has them. Holdings and change sets imported in Module 1 that cite one of them as text are linked to the imported decree after the administrator confirms each match. Full text is imported where a JSON source exists (R2).

### Reading and reconciling

- **DEC-50** A decree is issued with whatever the decision needs, personal data included. Who reads it is chosen for each decree when it is submitted, with no default: all employees, holders of named positions, members of named units, or named persons. The signer and the persons the decree names always read it; the administrator of organization data reads every decree (R3).
- **DEC-53** The readers of a decree can be widened after it is set, never narrowed; each widening is recorded with its actor and reason. Lists and searches show only decrees the user may read, their existence included (R3).
- **DEC-51** For each position with a Tawqi code, the application compares today's holder here with `GET /positions` in Tawqi and lists every mismatch, an early end not yet recorded in Tawqi first (Module 1 review R12). The holders are sent from here: [tawqi-integration.md](tawqi-integration.md), "Pushing holders to Tawqi".
- **DEC-52** Every draft, submission, signing outcome, revocation, and import is in the audit trail with its actor and capacity (ACC-21); webhook calls are recorded with their delivery ID.

## Out of scope for this module

| Item | Where |
|---|---|
| Decrees requested by other applications (SILINCAH's academic calendar, LPPM, HRIS) | Integration phase: content in, numbered and signed decree out (`docs/05-build-order.md`) |
| Committees and teams with several members (multi-seat positions) | Deferred in Module 1 (review R9); a team decree is text only until then |
| Batch signing | Not built in Tawqi (`POST /batches`) |
| Drafting from a decision by an AI layer | Architecture §6, later |
| Letters, minutes, and other numbered documents | Activities and evidence (5); their numbers come from Module 3 |

## Questions for the product owner

| # | Question | Why it matters | Proposed answer |
|---|---|---|---|
| Q1 | ~~Who renders the decree PDF, and from which template?~~ | | Decided in review (R1): Typst, from a generic template with a generic letterhead in this repository; the institution's letterhead lives in the installation repository (DEC-17) |
| Q2 | ~~When the signer rejects a decree, what happens to its number?~~ | | Decided in review (R2): cancelled with the signer's reason; a new number on resubmission (DEC-14) |
| Q3 | ~~Is a decree's change set approved before signing, and does the signature count as the final step?~~ | | Decided in review (R2): yes to both (DEC-31) |
| Q4 | ~~Are external decrees recorded here as decrees with decisions?~~ | | Decided in review (R2): yes (DEC-40) |
| Q5 | ~~How far is the archive imported?~~ | | Decided in review (R2): scans, numbers, subjects, dates, relations, full text where a JSON source exists; links to Module 1 facts confirmed one by one (DEC-41) |
| Q6 | ~~Are some decrees restricted, and to whom?~~ | | Decided in review (R3): every decree is issued with the personal data it needs; readers are chosen per decree with no default (DEC-50, DEC-53) |
