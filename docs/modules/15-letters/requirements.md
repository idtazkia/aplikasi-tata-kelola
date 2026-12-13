# Module 15: Letters and memos — requirements

Status: **reviewed 13 Dec 2026.** The product owner accepted every proposal (Q1 to Q4, at the end).

## Problem

A person can write three kinds of document in this application: a decree, a document of a recorded activity (undangan, surat tugas, berita acara, notulen), and the memo of a data sheet. An ordinary letter or memo has no page. The layouts, numbering and signing exist, since another application can send one (Module 11), but a person cannot.

The letters and memos of SILINCAH, a trial with no real document issued, are being removed (decided by the product owner, 13 Dec 2026). Memos then have no place to be written at all until this module is built.

## Actors

| Actor | Does |
|---|---|
| Recorder of a unit, its head | Drafts for the unit's issuer, submits for signing, follows it up |
| Administrator of organization data | The same for any issuer |
| Signer | Signs or rejects in Tawqi |
| Addressee (employee) | Reads the signed letter or memo here |

## Requirements

### Writing

- **SUR-01** A letter (`S`, with a subtype), a memo (`MEMO`), a note between units (`ND`), or a circular (`SE`) is drafted from a form: issuer, classification, subject, addressees, body, attachments. Letterhead, layout, date, number, and the signer's name and title are never typed.
- **SUR-02** The writer chooses among the issuers of their own unit and of the units above it in the structure (Q1). A letter drafted by a unit but signed by the Ketua is numbered under the Ketua.
- **SUR-03** The body has paragraphs, numbered lists, tables, and particulars (label and value): the blocks of Module 11, so that a document looks the same whoever sent it.
- **SUR-04** Addressees of a memo, a note or a circular are employees, chosen as units, positions, persons, or all employees. Addressees of a letter are such a choice or a typed external name and address.
- **SUR-05** A draft is previewed as the PDF marked as a draft, at any time, without a number.
- **SUR-06** A new draft can start from an earlier document of the same issuer. The number, date and signature are not copied.
- **SUR-07** A draft is changed or deleted freely. It holds no number (REG-10).

### Signing

- **SUR-10** Submission allocates the number, renders the PDF and sends it to the signer in Tawqi, by the path of Module 11. Nobody else approves it here first, as decided for requested documents (Module 11, R1).
- **SUR-11** The rules on acting officials, a change of holder, rejection, withdrawal and revocation are those of INT-24 to INT-28. After a rejection the content is kept as a draft, with the signer's reason.
- **SUR-12** When nobody can sign for the issuer today, submission waits and shows the reason, as for requested documents.

### Reaching the addressees

- **SUR-20** Once signed, the document is readable by its addressees who are employees, and each gets a notification. Addressees chosen as a unit or a position are resolved to people on the day of the signature.
- **SUR-21** A signed document for an external party is downloaded by the writer and sent outside this application.
- **SUR-21a** An employee who is not an addressee does not read the document: only the addressees, the writer's unit, the signer, and the administrator do (Q4). Its number, type and subject are visible in the register.
- **SUR-22** A revoked document tells its addressees so, and stays readable, marked as revoked.
- **SUR-23** A document can be closed: its number and type stay visible in the register, its subject and file only to the writer's unit, the signer, the addressees and the administrator.

### Finding

- **SUR-30** One page lists the unit's letters and memos by state, and another what was addressed to me. Both are found by the search (Module 13) within the reader's rights.
- **SUR-31** A signed letter or memo can be attached to an activity as evidence by reference (ACT-22).

## Out of scope

| Item | Where |
|---|---|
| Letters of students and teaching assignments | They are made from SILINCAH's data and arrive through Module 11, if SILINCAH sends them |
| Announcing a memo to students | SILINCAH's announcements |
| Incoming letters | The agenda of Module 3 (REG-30) |
| Sending by email | Later, if asked for |
| `PER` | A regulation, not correspondence (Q3) |

## Questions, answered 13 Dec 2026: all as proposed

| # | Question | Accepted |
|---|---|---|
| Q1 | May a unit draft a letter that an official above it signs, for example HR for the Ketua? | Yes, for officials above the unit in the structure. The numbering rules already describe it. The signer still sees and can reject every one |
| Q2 | Which officials sign digitally? Only seven positions exist in Tawqi: Ketua, Ketua Senat, both vice chairs, both program heads, the head of academic administration. The heads of finance, HR, quality assurance, research, library, laboratory and admissions cannot sign anything here | Add those who sign letters or memos, at least finance, HR and quality assurance. It is configuration on both sides |
| Q3 | Are `ND` (nota dinas, between units) and `SE` (surat edaran) written here as well? | Yes: both use the memo's layout and the same form. They need one document type each in Tawqi. `PER` is a regulation and stays out |
| Q4 | May an employee who is not an addressee read a signed memo? | No: addressees, the writer's unit, the signer, and the administrator. Its number and subject are visible in the register unless it is closed |
