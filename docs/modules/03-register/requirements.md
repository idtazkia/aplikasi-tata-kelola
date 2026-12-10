# Module 3: Register — requirements

Status: **draft, 10 Dec 2026, awaiting the product owner's review.** The questions at the end carry proposed answers.

## Sources

| Source | Used for |
|---|---|
| `registri/PENOMORAN-NASKAH.md` in the institution's document repository (adopted 7 Dec 2026, effective for documents signed from 1 Jan 2027) | Number format, closed code lists, one sequence per register, issuing rules, incoming documents, controlled document codes, transition period |
| `registri/arsip-sk-lama.json` and its corrections | Numbers of 2024–2026 read back from the signed archive: 62 entries, 47 numbered, duplicates recorded as conflicts, unreadable numbers left empty |
| Architecture notes of the institution (§3.3, §5, §10 H1, rollout plan) | One register per institution, called by every issuing application; register managers decided 8 Dec 2026 (`MEMO-*` in SILINCAH, `SK-*` here); signer and issuer resolved on the document date; numbering rules as configuration, not code |
| `docs/05-build-order.md` | Deadline 1 Jan 2027; until this module goes live, the register is kept by hand in the same structure, so it can be imported; requests from SILINCAH wait for the integration phase |
| Module 1 (positions, holders on a date, Plh), Module 2 (roles, audit trail) | Issuers are positions; who may allocate; every allocation recorded with its actor |

## Problem in the current records

- `003/SK-KET/STMIK-TZK/II/2024` is printed on two different decrees; `018-B` appears in February and in March 2024.
- Suffixes `-B`, `-C` were used as revision marks across years, so a base number no longer points at one document.
- More than four formats were in use, with no rule for choosing one.
- Numbers were written down after signing. Nothing allocated them beforehand, so nothing could refuse a duplicate.
- Registers are split between this institution's document repository (`SK-*`) and SILINCAH (`MEMO-*`, and `SK-KET` in the old format for the academic calendar), and the two can collide on `SK-KET`.

## Actors

| Actor | Does |
|---|---|
| Register clerk (a staff member of the issuer's office, Q2) | Allocates a number when a document is set; cancels a number that will not be signed; records the signed scan |
| Issuer (the position or organ that signs) | Named in the number; does not operate the register |
| Administrator of organization data | Maintains the code lists: document types, issuer codes, classifications |
| Any employee | Looks up a number: which document, which issuer, which date, which status |
| Other applications (SILINCAH, later HRIS and others) | Request numbers and report numbers they issued, through the API of the integration phase |
| Decrees module (4) | Allocates a decree's number at enactment; owns what a decree amends or revokes |

## Glossary

| Term | Meaning |
|---|---|
| Register | One numbering sequence, identified by document type, issuer, and year |
| Document type (`JENIS`) | Closed list: SK, PER, SE, ST, S, BA, ND, MEMO; each with the issuers allowed to use it |
| Issuer (`PENERBIT`) | The official or organ that signs, as a code (KET, SEN, WK1, …) mapped to a position or unit in Organization |
| Classification (`KLAS`) | Subject of the document (TK, AK, KM, …); for filing and search only, not part of the register's identity |
| Allocation | Giving the next number of a register to a document that is being set (`ditetapkan`) |
| Inserted number | A number such as `014A`, for a document that must be dated between two numbers already issued |
| Register manager | The one system allowed to allocate numbers in a register; others may only record numbers it issued |

## Requirements

### Registers and codes

- **REG-01** A number has the format `{URUT}/{JENIS}-{PENERBIT}/{KLAS}/STMIK-TZK/{TAHUN}`. Each segment is stored separately and the text is composed from them, so a later change of format composes new text without rewriting history. The format and the institution segment are configuration of the installation, not code.
- **REG-02** A register is identified by document type, issuer, and year. Classification does not select the register: the Ketua's decrees of 2027 form one sequence whatever their classification.
- **REG-03** Document types, issuer codes, classifications, and which issuers may use which document type are closed lists maintained in the application, with history (from when to when a code is valid). A code that is retired is never reused for another issuer, since old numbers still refer to it.
- **REG-04** An issuer code points at a position (or, for the Senate, at its unit) in Organization. On the document's date, the application shows who held that position, including a Plh (ORG-12b), and that person is the expected signer.
- **REG-05** Each register has one manager. Registers managed by another system (`MEMO-*` by SILINCAH) accept only the recording of numbers that system issued; the application allocates nothing in them. A register whose manager is undecided (`SK-KET` for the academic calendar, `ST`, `S` for student letters, Q4) accepts neither until decided.

### Allocation

- **REG-10** A number is allocated when a document is set, not when it is drafted. A draft that is abandoned consumes no number.
- **REG-11** Allocation takes the next number of the register, starting at `001` each 1 January. Two allocations at the same moment never receive the same number.
- **REG-12** An allocation records: the segments, the document date, subject (perihal), classification, subtype for `S` letters (invitation, statement, cover letter, request, notice), the expected signer from REG-04, who allocated it and when, and a reference to the document (its folder or, later, the Decrees record).
- **REG-13** The document date may not be earlier than the date of the latest entry in the same register. The only exception is an inserted number (REG-14).
- **REG-14** An inserted number (`014A` after `014`) is allocated only with a stated reason; its date lies between the dates of the numbers around it.
- **REG-15** There are no revision suffixes. A document that amends or revokes another gets a new number; the relation between the two documents is recorded by the Decrees module for decrees, and as a reference to the other number for other document types (Q5).
- **REG-16** A correction of the classification changes only the `KLAS` segment and is recorded as a correction (ORG-27 style: who, when, why); the sequence number stays.

### Life of a number

- **REG-20** A number is `dicadangkan` (allocated, not yet signed), `ditetapkan` (signed, the signed file is stored), or `batal` (allocated but never signed, with a reason). A cancelled number stays in the register and is never reused, so every gap is explained.
- **REG-21** A set document is never edited. A typing error that does not change substance is corrected by an erratum letter of type `S` referring to the original number.
- **REG-22** A number reserved for more than 14 days without a signed file is listed as a warning to the register clerk and the issuer.
- **REG-23** Every allocation, cancellation, correction, and recording of a signed file is in the audit trail with its actor and capacity (ACC-21).

### Incoming documents and controlled documents

- **REG-30** Documents received from outside (Foundation decrees, ministry and accreditation decrees, partners' MoUs, incoming letters) keep their own numbers and are recorded with an agenda number `M-{TAHUN}-{URUT}`, used only inside the application (Q6).
- **REG-31** SOPs, forms, standards, guidelines, policies, manuals, and work instructions carry a fixed code `{JENIS}-{KLAS}-{NN}` and a revision `rev {RR}`. The code never changes; each revision is put into force by a numbered decree (Q6).

### Looking up and checking

- **REG-40** Any employee can find a number by its text, register, issuer, classification, date range, subject, or status, and see the document it belongs to.
- **REG-41** For each register the application reports gaps without a cancelled entry, duplicates, dates out of order outside inserted numbers, and codes outside the lists. In registers it manages these cannot arise; the report is for imported and recorded registers.

### Transition and import

- **REG-50** The numbers of 2024–2026 are imported as recorded history in their original text, which is never changed. Duplicates are imported as conflicts, each with its subject, so a reference to such a number can be told apart. Unreadable numbers are imported as unreadable with their cause, not guessed.
- **REG-51** Until this module is in production, the register is kept by hand in the repository's structure (`registri/nomor/<TAHUN>/<JENIS>-<PENERBIT>.json`, PENOMORAN-NASKAH §7), and the application imports it, so the hand-kept sequence continues without a gap or a duplicate (Q1).
- **REG-52** December 2026 decrees use the old format `NNN/SK-KET/STMIK-TZK/<Roman month>/2026`, numbered from a register of the old format filled from the archive (PENOMORAN-NASKAH §9.1). The application imports it like REG-50.

## Out of scope for this module

| Item | Where |
|---|---|
| Content of decrees, their decisions, amends/revokes relations, validity, signing through Tawqi | Decrees module (4) |
| Requests for numbers from SILINCAH, HRIS, and other applications | Integration phase (`docs/05-build-order.md`) |
| Evidence files and activities that carry a number | Activities and evidence module (5) |
| Drafting and rendering documents | The document repository until the Decrees module; afterwards Decrees |

## Questions for the product owner

| # | Question | Why it matters | Proposed answer |
|---|---|---|---|
| Q1 | Which register runs on 1 January 2027? This application has no production deployment planned before then, and the hand-kept register in the document repository (`registri/nomor/`, `format.json`, `naskah.py`) does not exist yet (repository TODO 10). | Without one of them, the first numbers of 2027 are written down after signing again, the practice the new rules end | Build the hand-kept register in the repository now (JSON files per register plus a small allocation script, before 1 Jan); this module imports it (REG-51) and takes over at the governance core release. The module is built in full meanwhile |
| Q2 | Who allocates numbers: one central clerk (secretariat), or a clerk in each issuer's office? | Decides the role and whether allocation is limited per issuer | One role, register clerk, granted per issuer code (e.g. Bagian SDM's clerk allocates only in `*-SDM`); the administrator of organization data may allocate in every register |
| Q3 | Does an allocation need the issuer's confirmation in the application, or is the clerk's allocation enough? | An approval step per number adds a wait to every letter | The clerk's allocation is enough; the expected signer is recorded (REG-04) and the signed file proves the signature. Decrees keep their own approval in the Decrees module |
| Q4 | Who manages `SK-KET` for the academic calendar, `ST`, and `S` for student letters: this application or SILINCAH? | Two managers on one register is how duplicate numbers come back | `SK-KET` here, with SILINCAH requesting the number through the API once it exists (until then the clerk allocates it here at SILINCAH's request); `ST` and student `S` to SILINCAH as registers it manages, recorded here (REG-05) |
| Q5 | For document types other than decrees (letters, circulars, minutes), is "amends/revokes" needed? | Decides whether the Register keeps document relations or only Decrees does | Only a free reference to another number (an erratum refers to its original); full amend/revoke relations belong to decrees in the Decrees module |
| Q6 | Are the incoming-document agenda (REG-30) and controlled document codes (REG-31) in this module, or later? | Both are numbering, but neither blocks 1 January | In this module, as two further sequences with the same mechanics; they are small once allocation exists |
