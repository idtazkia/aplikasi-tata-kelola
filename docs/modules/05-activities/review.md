# Module 5: Activities and evidence — requirements review

Record of the product owner's review of the Activities and evidence requirements, in the form of the earlier modules' reviews: the challenge in the reviewer's words, the analyst's response, and what changed.

## R1. Internal documents in Tawqi; documents for the government signed by hand

Q1 proposed attaching every activity document as a file, with single-signer letters issued later through the integration phase's pipeline and multi-party documents signed on paper.

> The app and tawqi only process internal document, because tawqi is not govt-certified PSRE. So, documents which need to be accepted legally by govt will use wet signature, which will be scanned and uploaded to this app. Multi-signer any-order feature should already in tawqi.

**Response.** The dividing line is the document's audience, not its number of signers. Tawqi is not a certified electronic certificate provider (PSrE), so its signature is accepted inside the institution and not by the government. A document that must be legally accepted by the government (a report to the ministry, a statement letter for LAM, a berita acara signed with external assessors) is signed by hand, scanned, and attached. An internal document (undangan, surat tugas, notulen and berita acara of internal meetings) is issued here and signed in Tawqi, by one signer or by several in any order.

Tawqi's contract for several signers (asked of the Tawqi session on 11 Dec 2026; deployed at Tawqi `8b3372e`, `docs/developer-guide/README.md`):

- Workflow `ANY_ORDER` takes two or more signers, each named by position code with its own signature box, and asks all of them at once. `SINGLE` stays for one signer. Each signer is checked at submission (allowed for the document type, a holder in term with an activated certificate); one failure refuses the whole submission and names the signer.
- Webhooks are final only: `SIGNED` after the last signature, `REJECTED`, `REVOKED`. Progress per signer is read from `GET /documents/{id}` (status and time per signer).
- One rejection by any signer, including a holder leaving office (`HOLDER_ENDED`, `TERM_ENDED`), ends the whole document; signatures already applied do not keep it alive. Resubmission takes a new external reference.
- The QR code is drawn in the box of the first signature applied, so every box is sized to hold it.
- A document still waiting for signatures cannot be revoked by the application; only a signed one can.

So this module issues internal documents, which Module 4 already does for decrees with one signer; the pipeline gains several signers. What this changes for a document with several signers: a rejection by one official returns the document to draft for everyone with its number cancelled, as for a decree (DEC-14); a signer leaving office makes every signer sign again under the same number; and the page shows who has signed while it waits.

**Changed.** Q1 decided; ACT-70 to ACT-76 added; out-of-scope row on issuing removed.

## R2. A recorder role per unit

> Ok agreed.

**Changed.** Q2 decided: the holding unit's officials and the units above it, the administrator, and a recorder of activities granted per unit by the system administrator with a reason.

## R3. Evidence read by the unit, the administrator, and the participants

> Yes.

**Changed.** Q3 decided: every employee reads the activity record; evidence files are read by the holding unit's officials and recorders, the administrator, and the persons named as participants; assessors join in Module 10.

## R4. Follow-ups kept here and tracked to closure

> Yes, keep follow-ups here. Some items (e.g. AMI findings) need to be tracked to closure.

**Response.** Tracked to closure: a follow-up stays open and listed until it is closed with a reference to what carried it out (ACT-41).

**Changed.** Q4 decided; ACT-43 added. Q5 accepted as proposed.

## R5. No verification step for closing a follow-up

R4's first response read "tracked to closure" as closing only after someone other than the owner verified the evidence, for AMI findings and assessors' recommendations.

> No need for now. It's simple, let's use it for now and see how it goes.

**Changed.** ACT-43: the owner closes a follow-up citing what carried it out; no second person verifies. A follow-up closed in error is reopened with a reason. Modules 9 and 10 can add a verification step if practice shows the need.

## R6. No text reading in the application; an API for agents instead

The design draft checked uploaded files for template placeholders by matching the extracted text against configured patterns, with scanned PDFs exempt (A3).

> I'd say skip it altogether. We don't want to maintain regex pattern for randomly formatted documents. Rather than incorporating pdf text reading in the app, better add API endpoint that can be called by claude code or other AI agent. When we receive pdf, we hand it over to AI agent, let it read the doc, then submit the content and the original via API.

The reference is the product owner's vehicle maintenance application: an agent reads a receipt, resolves ids through lookups, shows its reading for confirmation, then posts the record and uploads the original photo through a token-protected API; it never touches the database, and the workflow is written in the repository for the agent to follow.

**Response.** Patterns catch only the markers someone listed, raise false alarms on ordinary dotted lines, and cannot read a scan; an agent reads a scan as well as a typed document and can say whether it is filled in. What the check was for is kept by another rule: evidence is marked final only with what the document says (date, number, signatories, summary), so someone has read it. This API serves a person's agent, acting as that person with a personal token; the API for other applications remains in the integration phase.

**Changed.** ACT-21 rewritten (no placeholder check); ACT-60 enters the archive through the API instead of a YAML import; ACT-80 to ACT-83 added; design A3 withdrawn.

## R7. Design choices: A1, A2, A6, A7 accepted; the head of a unit set explicitly

> A1: yes. A2: yes. A4: explain. A5: explain. A6: yes. A7: ok

A4 proposed deriving the head of a unit from reporting lines: the position of the unit that reports to no position of the same unit. Asked whether the head is needed only for the overdue notice: in this module, yes; the obligations, quality cycle, accreditation, and study program modules will need it too.

> Set explicitly. Derivation can result on different resolution in different time of query

**Response.** A derived head changes whenever a reporting line changes, and a query run before and after the change answers differently for the same date unless the history of every line is replayed. A recorded head is one dated fact, read the same way at any time. Since several modules need it, it belongs to Module 1.

**Changed.** Module 1 requirement ORG-07d added (a dated head position per unit, set by change set); design section 5 reads it; a unit without a head is an error reported to the administrator, not a notice redirected to someone else. The actor row that let the head close or reassign follow-ups is removed: ACT-41 gives that to the owner and the administrator.

## R8. One signing pipeline

A5 proposed moving Module 4's Tawqi submission, webhook, and polling into a package shared by decrees and activity documents, with signers in their own table; the alternative was a second copy for activities.

> A5 : shared pipeline

**Changed.** A5 accepted. The design is decided; next are the test scenarios.
