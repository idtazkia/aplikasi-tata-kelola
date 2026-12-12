# Module 11: Integration — requirements

Status: **draft, 12 Dec 2026, waiting for the product owner's review.** The scope is the API this application offers to other applications (`docs/05-build-order.md`, "Integration phase"). Calling another application's API is built in the module that needs it.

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
- **INT-03** Each application holds an explicit list of permissions: which document kinds it may send, with which type, issuer and classification, and which data it may read. Nothing is granted by registration alone.
- **INT-04** An application cannot open a page or use the personal-token endpoints, and a personal token cannot use the application endpoints.
- **INT-05** Everything an application does is in the audit trail under its own account, with the person it acted for when it states one (`diminta_oleh`, by email).

### One structure for all endpoints

- **INT-10** The personal-token API's conventions apply: `/api/v1`, bearer header, UUID identifiers, dates `YYYY-MM-DD`, no default for an absent field, errors as `{"aturan", "pesan"}` with the same status codes.
- **INT-11** Within `v1` fields and endpoints are only added. Removing or changing one needs `v2`, and both run until every registered application has moved.
- **INT-12** The endpoints are described by an OpenAPI document and an integration guide kept in this repository.
- **INT-13** Lists that can grow are read in pages by a cursor, with a limit the caller states.

### Issuing a document

- **INT-20** An application sends: its reference, the document kind, issuer, classification, subject, body as structured blocks, recipients of copies, attachments, the person or body the document concerns, and who asked for it. It sends no letterhead, number, date, signer name, or PDF.
- **INT-21** The request is checked whole and answered at once: accepted with this application's identifier, or refused with the rule. Refused are: an unknown code, an issuer not allowed for the type, a kind not permitted to the application, an issuing position nobody can sign for, an unknown block.
- **INT-22** Sending the same reference again with the same content returns the first request. The same reference with different content is refused. A sender whose connection dropped can therefore repeat safely.
- **INT-23** An accepted document is rendered with the institution's letterhead, numbered, and submitted to Tawqi, by the path decrees already take: number, PDF and submission record in one transaction, sending after it.
- **INT-24** The acting rules of DEC-12 hold: a Plt signs every document, a Plh signs activity documents and not decrees.
- **INT-25** When the holder changes before signing, the document keeps its number and goes to the next holder, without the sender's help.
- **INT-26** A signer's rejection cancels the number with the signer's reason and ends the request. A corrected document is a new request, which may name the one it replaces.
- **INT-27** The sender can withdraw a document not yet signed, with a reason; its number is cancelled.
- **INT-28** A signed document is withdrawn from use by revocation, with a reason; Tawqi's verification page then shows it as revoked. The number stays `ditetapkan`.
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

## Out of scope

| Item | Where |
|---|---|
| Public data for the website and the accreditation site | After the first consumer works; it needs no login and has its own disclosure rules |
| Feeds from PDDikti, SISTER, SILINCAH and HRIS into Modules 8–10 | Each a client of another system's API; planned once that system's contract is known |
| Changes inside SILINCAH | SILINCAH's own repository |

## Questions for the product owner

| # | Question | Why it matters | Proposed answer |
|---|---|---|---|
| Q1 | Does a decree (the academic calendar) sent by an application go straight to the signer? | A decree needs readers (DEC-50), and may amend or revoke another | No: it arrives as a draft in Decrees, where the administrator checks it and submits it. All other types go straight to the signer |
| Q2 | Is anyone in this application asked to check a letter, assignment or memo before the signer sees it? | A check adds a queue someone must watch; without it, a wrong letter is stopped only by the signer | No: approval belongs to the sending application, and the signer reads the document in Tawqi before signing |
| Q3 | Does the sender write the text, or choose a template kept here? | With templates here, each new kind of letter needs a change here; with text from the sender, the same kind can read differently in two applications | The sender sends the text as blocks. This application owns the letterhead, the layout of each shape, number, date and signature |
| Q4 | Callbacks over HTTPS, or Kafka as with AR? | You prefer Kafka for messaging. It needs a broker both applications reach, and SILINCAH has no Kafka client; HTTPS needs nothing new | HTTPS callbacks now. Outcomes are first written to a table and sent from there, so a Kafka sender can be added beside it later |
| Q5 | Who may read a student's letter here? | It names a student and a purpose, sometimes a personal one | The administrator of organization data and the signer. Other employees see the number, type and date in the Register, with the subject hidden |
| Q6 | How long are signed PDFs of student letters kept here? | They hold personal data of people who leave; the storage choice depends on it too | Decide together with file storage |
