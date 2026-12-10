# Module 4: Decrees — requirements

Status: **draft, 11 Dec 2026**, for review by the product owner. Open questions are at the end.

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
| Signer (the official exercising the issuing position, ORG-12b) | Signs or rejects in Tawqi; never signs in this application |
| Officials on the approval route (Module 1) | Approve the change set a decree carries, before it is signed |
| Any employee | Reads decrees in force and their history, and the decrees naming them |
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

- **DEC-10** Submitting a draft for signing sets the decree: the number is allocated from the issuer's `SK` register (Module 3), the date set is that day, the signer is whoever exercises the issuing position that day, and the PDF is rendered with the institution's letterhead and submitted to Tawqi (pattern A, `SINGLE`, by the position's Tawqi code, ORG-07c). The PDF carries the number, so the number is allocated before signing (Q2).
- **DEC-11** The application refuses to submit when Tawqi would refuse, and says why: no Tawqi code on the issuing position, nobody exercising it, or `GET /positions/{code}` reports no holder in term (`409`) or a holder not yet activated.
- **DEC-12** The acting policy (ORG-12d) is enforced: a Plh signs no decree; a Plt does not sign decrees on structure, appointments, or budget. A decree that the person exercising the position may not sign waits until the holder returns, and the application says so. Tawqi binds a request to the definitive holder or Plt of the position code; it has no acting holder yet (Module 1 review R13, item 2).
- **DEC-13** While Tawqi has not signed, the decree is shown as waiting for signature and its unsigned PDF is never offered as the decree.
- **DEC-14** The outcome arrives by Tawqi's webhook, verified by its HMAC signature and taken once per delivery ID; a decree waiting longer than expected is checked by polling `GET /documents/{id}`. `SIGNED`: the signed PDF is stored, the register entry becomes `ditetapkan` with that file (REG-20), and the decree's decisions take effect (DEC-30). `REJECTED` by the signer: the reason is shown and the decree returns to draft (Q2 for its number). `REJECTED` because the holder's term ended: the decree is resubmitted to the next holder of the position.
- **DEC-15** Tawqi is unavailable: nothing is issued, the failure is shown to the administrator and logged; no retry in the background and no unsigned issue (Tawqi developer guide, Errors).
- **DEC-16** A decree signed in error is revoked in Tawqi with a reason (`POST /documents/{id}/revoke`) only together with the decree that revokes it (DEC-20); the verify page then shows it as revoked.

### Amendment, revocation, validity

- **DEC-20** A decree may amend (*mengubah*) or revoke (*mencabut*) earlier decrees, wholly or by clause. The relation is recorded as data, not only in the text, and an earlier decree's page shows what amended or revoked it.
- **DEC-21** A legal basis that is a decree of this institution links to it. A decree that is not in force on the date set cannot be cited as basis without a warning.
- **DEC-22** The application lists the decrees in force on any date, and the history of each subject (all decrees on the statute, on the curriculum of a program).
- **DEC-23** A decree with an end date, or with an appointment whose term ends, is listed to the administrator a set number of days before (configuration of the installation, no default).

### Decisions as data

- **DEC-30** A decision clause may carry decisions the application acts on: appoint a person to a position with status and term; end a holding; the structural change items of Module 1 (ORG-21); adopt a revision of a controlled document (REG-31). A decree with such clauses carries one change set (Module 1) whose basis is the decree itself, not text, with the decree's effective date. The change set is enacted when Tawqi reports `SIGNED`.
- **DEC-31** The change set's approval route (Module 1, ADR-0005) runs before the decree is submitted for signing: a decree cannot be signed while its changes are not approved (Q3).
- **DEC-32** Revoking or amending a decree does not undo its decisions silently. A revoking decree that should end an appointment carries an explicit "end holding" decision; the application lists the holdings and units whose basis is a decree no longer in force, for the administrator to act on.
- **DEC-33** Each person's assignments are listed from the decrees naming them: appointments, terms, ends, with the decree of each (architecture §3.3.2).

### External decrees and the archive

- **DEC-40** A decree received from the Foundation, the ministry, or an accreditation body is recorded with its own number (agenda entry, REG-30), file, date, effective date, and its decisions as data, which take effect through Module 1's record-only route (ORG-25g) (Q4).
- **DEC-41** The 2024–2026 decrees are imported as hand-signed scans, marked as such, with their number linked to the register archive (REG-50) and their text and relations as far as the document repository has them. Holdings and change sets imported in Module 1 that cite one of them as text are linked to the imported decree after the administrator confirms each match (Q5).

### Reading and reconciling

- **DEC-50** Every employee can read decrees in force and their history, except decrees marked restricted (Q6).
- **DEC-51** For each position with a Tawqi code, the application compares today's holder here with `GET /positions` in Tawqi and lists every mismatch, an early end not yet recorded in Tawqi first (Module 1 review R12). Pushing holders to Tawqi waits for the change request of review R13.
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
| Q1 | Who renders the decree PDF, and from which template? | The architecture keeps Typst as the rendering engine (§7). The template and letterhead live in the document repository today; this repository is public, and the letterhead's address and logo are institution data | The application renders with Typst, from its own decree template in this repository; letterhead logo, name, and address are installation data loaded at deployment, not committed |
| Q2 | When the signer rejects a decree, what happens to its number? | The number is printed on the PDF before signing (DEC-10). Keeping it would put a different text under the same number; cancelling it leaves a gap, explained by the cancellation (REG-20) | Cancel the number with the signer's reason; the corrected draft takes a new number when it is submitted again |
| Q3 | For a decree carrying a change set, is the change set approved before signing, and does the signature count as the final approval step? | Module 1 routes a change set through approval steps ending with the decider (Ketua, or the Foundation recorded by the administrator). The decider of most routes is the decree's signer; two separate actions for one decision is double work | The route runs before submission, except its last step when that step's position is the decree's issuing position: the signature in Tawqi completes that step |
| Q4 | Are external decrees (Foundation, ministry, accreditation bodies) recorded here as decrees with decisions, or only as incoming documents? | The Foundation appoints the Ketua; the ministry grants program permits (Module 6); LAM and BAN-PT set accreditation status (Module 10). Without them as records, those facts cite text again | Recorded here as decrees with decisions (DEC-40); the agenda number stays in the Register |
| Q5 | How far is the archive imported: scans and numbers only, or text and relations too? | 33 decrees and 3 Foundation decrees, most with JSON sources; relations (amends, revokes) are only in their text | Scans, numbers, subject, dates, and relations; full text where a JSON source exists; links to Module 1 facts confirmed one by one |
| Q6 | Are some decrees restricted, and to whom? | Decrees naming employees carry personal data (NIDN, sometimes NIK); disciplinary or ethics decrees concern one person. UU PDP 27/2022 asks for a basis to disclose | All decrees readable by every employee except a decree marked restricted when set, readable by the administrator, the signer, and the persons it names. Identifiers such as NIK are never printed in decrees issued here |
