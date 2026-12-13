# Module 11: Integration — requirements

Status: **reviewed by the product owner, 12 Dec 2026** (`review.md`). The scope is the API this application offers to other applications (`docs/05-build-order.md`, "Integration phase"). Calling another application's API is built in the module that needs it.

## Sources

| Source | Used for |
|---|---|
| Register review R2, R5, R6; `docs/05-build-order.md` | Content in, numbered and signed document out, asynchronously; no bare numbers; one API structure for every consumer |
| Organization review R8 | Units and position holders offered to other applications |
| SILINCAH's document feature (its registry of document kinds and its document blocks, read 12 Dec 2026) | What the first consumer sends |
| The institution's numbering rules (`PENOMORAN-NASKAH.md`) | Types, issuers, classifications |
| Modules 5–10, `docs/api/` | The conventions the personal-token API already follows |

## What the first consumer issues

| Document | Number type | Signer | Shape |
|---|---|---|---|
| Statement of active enrolment; statement of student status | `S` | Head of academic administration | Statement: centred title, paragraphs, a table of particulars |
| Cover letter for an internship; for research | `S` | Vice chair for academic affairs | Letter: subject, addressee, paragraphs, table |
| Teaching assignment, one per lecturer per semester | `ST` | Vice chair for academic affairs | Statement with a bordered table and numbered points |
| Memo of the institution or of a study program | `MEMO` | Chosen per memo | Memo: to, from, number, date, subject |
| Decree on the academic calendar, one per semester | `SK` | Chair | Decree with an attachment |

Student letters are approved inside SILINCAH before they are sent; memos are announced there after they are signed.

## Actors

| Actor | Does |
|---|---|
| Consumer application (SILINCAH first; later HRIS, PMB, SPMI, the website) | Sends documents, reads their state, receives outcomes, reads units and holders |
| System administrator | Registers an application, issues and revokes its keys, sets what it may do |
| Administrator of organization data | Sees documents other applications sent, and the deliveries that failed |
| Signer | Signs in Tawqi, as for any other document |

## Glossary

| Term | Meaning |
|---|---|
| Application account | The identity of a consumer application; not a person, no browser sign-in |
| Requested document (`naskah`) | A document another application asked this one to issue |
| Sender's reference | The consumer's own identifier of the document, unique per application |
| Outcome | What ends a request: signed, rejected by the signer, withdrawn, or revoked later |
| Callback | The consumer's HTTPS address that receives outcomes |

## Requirements

### Applications and their access

- **INT-01** An application is registered with a code, a name, its responsible person, and a callback address. It authenticates with its own key, not a person's token.
- **INT-02** A key is shown once and stored as a hash, has an end date, and can be revoked. Two keys may be valid at once, so a key is replaced without an interruption.
- **INT-03** Each application holds an explicit list of permissions: for which type, issuer and classification it may send documents, and whether it may read organization data. Nothing is granted by registration alone.
- **INT-04** An application cannot open a page or use the personal-token endpoints, and a personal token cannot use the application endpoints.
- **INT-05** Everything an application does is in the audit trail under its own account, with the person it acted for when it states one (`diminta_oleh`, by email).

### One structure for all endpoints

- **INT-10** The personal-token API's conventions apply: `/api/v1`, bearer header, UUID identifiers, dates `YYYY-MM-DD`, no default for an absent field, errors as `{"aturan", "pesan"}` with the same status codes.
- **INT-11** Within `v1` fields and endpoints are only added. Removing or changing one needs `v2`, and both run until every registered application has moved.
- **INT-12** The endpoints are described by an OpenAPI document and an integration guide kept in this repository.
- **INT-13** Lists that can grow are read in pages by a cursor, with a limit the caller states.

### Issuing a document

- **INT-20** An application sends: its reference, the type, issuer, classification, subject, body as structured blocks, recipients of copies, attachments as blocks, who asked for it, and whether its subject is hidden from other employees (R4). It sends no letterhead, layout, number, date, signer name, or PDF: this application chooses the layout from the type (R7), makes the PDF, and sends that to Tawqi for signing.
- **INT-21** The request is checked whole and answered at once: accepted with this application's identifier, or refused with the rule. Refused are: an unknown code, an issuer not allowed for the type, a combination not permitted to the application, an unknown field or block. When nobody can sign for the position today, or Tawqi cannot be reached, the request is accepted and waits with the reason shown (R6).
- **INT-22** Sending the same reference again with the same content returns the first request. The same reference with different content is refused. A sender whose connection dropped can therefore repeat safely.
- **INT-23** An accepted document is rendered with the institution's letterhead, numbered, and submitted to Tawqi, by the path decrees already take: number, PDF and submission record in one transaction, sending after it.
- **INT-24** The acting rules of DEC-12 hold: a Plt signs every document, a Plh signs activity documents and not decrees.
- **INT-25** When the holder changes before signing, the document keeps its number and goes to the next holder, without the sender's help. While no next holder can sign, the sender and the administrator see the reason.
- **INT-26** A signer's rejection cancels the number with the signer's reason and ends the request. A corrected document is a new request, which may name the one it replaces.
- **INT-27** The sender can withdraw a document Tawqi has not received yet, with a reason; a number already given is cancelled. A document waiting in Tawqi ends by signature or rejection (R6).
- **INT-28** A signed document is withdrawn from use by revocation, with a reason; Tawqi's verification page then shows it as revoked. The number stays `ditetapkan`. A decree is revoked only by another decree (DEC-20).
- **INT-28a** A decree sent by an application arrives as a draft in Decrees. The administrator completes it (readers, relations) and submits it, or refuses the request with a reason (R1).
- **INT-29** Requested documents appear in the Register with the sending application, and the administrator can see one without opening the sender.

### Outcomes

- **INT-30** Each outcome is delivered to the application's callback: event, identifiers, the sender's reference, number, date, signer, and the reason when there is one. The signed PDF is fetched from an endpoint and not embedded.
- **INT-31** A callback is signed (HMAC-SHA256 over the raw body and its time) and carries a delivery identifier, so the receiver can reject forgeries and repeats.
- **INT-32** A delivery is retried with growing intervals until the receiver answers 2xx. After the last attempt it is listed as failed to the administrator, who can send it again.
- **INT-33** A status endpoint answers for one document, and a list endpoint for everything changed since a given moment, so an application that missed callbacks can catch up by itself.
- **INT-34** Callback addresses are HTTPS and are set by the administrator, never by a request.

### Reading master data

- **INT-40** Units with their codes, kinds, parents and periods, as of a date.
- **INT-41** Positions and who exercises them as of a date, with the capacity (definitive, Plt, Plh). Given are name, title and institutional email; no identity number, address or phone.
- **INT-42** Study programs with their national code, status and accreditation in force.
- **INT-43** Code lists used in requests: types, issuers, classifications, and which issuer may use which type.
- **INT-44** Changes to units, positions and holders are announced through the same callbacks, so a consumer does not have to poll. The event names what changed; the consumer reads the new state.

### Found by the first consumer

The API was compared with SILINCAH's document feature from the SILINCAH side on 12 Dec 2026, by reading, without a test call. Every kind of document and every block can be expressed. What was missing around them was agreed with the SILINCAH and Tawqi sides on 13 Dec 2026 (review R9):

- **INT-50** A preview: the same body as a request returns the PDF marked as a draft. Nothing is stored and no number is given. Without it the approvers in SILINCAH cannot see what they approve, and its own templates cannot be retired. It works when nobody holds the issuing position and when Tawqi cannot be reached, since it prints no signer.
- **INT-51** An optional `subjek` (`nama`, `pengenal`, `labelPengenal`) names whom the document is about. Tawqi's verification page shows it to anyone who scans the code. It is shown for a closed letter (`tertutup`) as well (Q7). A document about no person gives its number there.
- **INT-52** A decree may take effect on the date printed on it as the date it was set. The sender then says so instead of giving a date, since it cannot know the day.
- **INT-53** The status of a signed document gives Tawqi's document code and verification address. Before the signature the address answers 404, so it is not given.
- **INT-54** An attachment of a decree carries the decree's number and date. Already so since Module 4 (DEC-18): a strip above every attachment page.
- **INT-55** The guide states that an empty table cell is allowed.

- **INT-56** The signer's name and NIP are printed under the signature, as Tawqi holds them on that day. This holds for every document signed in Tawqi, not only requested ones (R8). Built.
- **INT-57** A letter with attachments states their number in a "Lampiran" line; a letter without has no such line. Built.
- **INT-58** A subject line too long for Tawqi is refused when it is sent, before a number is given.

## Out of scope

| Item | Where |
|---|---|
| Public data for the website and the accreditation site | After the first consumer works; it needs no login and has its own disclosure rules |
| Feeds from PDDikti, SISTER, SILINCAH and HRIS into Modules 8–10 | Each a client of another system's API; planned once that system's contract is known |
| Changes inside SILINCAH | SILINCAH's own repository |

## Questions for the product owner

Q1 to Q6 answered on 12 Dec 2026; see `review.md`. Q7 and Q8 were answered on 13 Dec 2026.

| # | Question | Answer |
|---|---|---|
| Q1 | Does a decree sent by an application go straight to the signer? | No, it arrives as a draft (R1) |
| Q2 | Does anyone here check a letter, assignment or memo first? | No, straight to the signer (R1) |
| Q3 | Does the sender write the text, or choose a template here? | The sender writes the text as blocks (R2) |
| Q4 | Callbacks over HTTPS, or Kafka? | HTTPS (R3) |
| Q5 | Who may read a student's letter here? | The administrator and the signer (R4) |
| Q6 | How long are signed files kept? | Without limit for now (R5) |
| Q7 | May the verification page show the student's name and NIM for a closed letter? | Yes (13 Dec 2026). Verification compares the holder's copy with the issued original, so it has to show whom the original is about |
| Q8 | Should the signer's NIP and a "Lampiran" line be printed? | Both (R8); the line only when there are attachments |
