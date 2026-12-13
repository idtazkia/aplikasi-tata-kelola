# Module 11: Integration — requirements review

Review of the draft of 12 Dec 2026.

> 1. Yes. 2. Yes. 3. HTTPS. 4. Yes. 5. Yes. Keep forever for now. We can introduce purging/archiving later when the need arise

## R1. Decrees arrive as drafts; everything else goes to the signer (Q1, Q2)

**Changed.** INT-28a added. A decree needs readers and may amend another, which the sender does not know; a letter, assignment or memo was already approved in the sending application.

## R2. The sender writes the text (Q3)

**Changed.** INT-20, INT-03. The sender sends blocks; this application owns the letterhead, the layout of each shape, the number, the date and the signature. The draft's list of document kinds is dropped: a permission names a type, an issuer and a classification, so a new kind of letter needs no change here.

## R3. Callbacks over HTTPS (Q4)

**Changed.** None; INT-30 to INT-34 stand. Outcomes are written to a table in the transaction that causes them and sent from there, so a Kafka sender can be added beside the HTTPS one.

## R4. Student letters are closed (Q5)

**Changed.** INT-20: the sender states whether the document is closed (`tertutup`). Of a closed document other employees see the number, type and date in the Register; the subject and the file are for the administrator of organization data and the signer. It is stated per document, not per type, because `S` covers both a student's letter and an invitation.

## R5. Files stay on the application's own storage, without a retention limit (Q6)

Originals are stored by this application (`PenyimpananBerkas`); Google Drive receives an encrypted copy as backup, set up in the installation repository. Nothing is purged. Purging or archiving is a later requirement.

**Consequence.** Signed letters hold personal data of people who leave. The personal data law asks that data be deleted when it is no longer needed, so the missing limit is a decision to revisit, not a final answer.

## R6. Two corrections by the analyst while designing

1. INT-21 refused a request whose issuing position nobody can sign for. The sender cannot repair that, and the student asking for a letter would be told to try again later by hand. The request is accepted and waits, with the reason shown to the sender and to the administrator.
2. INT-27 let the sender withdraw any unsigned document. Tawqi revokes signed documents only and has no way to withdraw one that is waiting. Withdrawal therefore ends when Tawqi has received the document, the same rule as for activity documents (ACT-75).

**Lesson.** A requirement that depends on another system's behaviour is checked against that system's contract before it is agreed, not after.

## R7. This application chooses the layout (13 Dec 2026)

> Silincah does not manage templates anymore. It just send letter content here, and then this app will select and apply the suitable template and layout. The final format will then be sent to tawqi for signing

**Changed.** The field `bentuk` is removed from the request and refused when sent. It let the sender choose the layout, and it could contradict the type. INT-11 allows no removal within `v1` once an application uses it; none is registered yet, so the field leaves `v1` instead of starting a `v2`.

## R8. Name and NIP are part of the signature (Q8)

> NIP and Name of signer will be printed as part of the signature. Check silincah's existing implementation for signing to tawqi. The mechanism will be the same. Once this app can sign to tawqi, that implementation in silincah will not be used anymore

**Compared.** Both applications do the same: read the holder from `GET /positions/{code}` for each document, print the block around an empty box, submit the PDF with the box's place, act on the webhook, fetch the signed file. SILINCAH printed name and NIP from that answer. This application printed its own copy of the name and no NIP.

**Changed.** INT-56 and INT-57 added. Every template uses one signature block, `naskah/tanda.typ`, with the name and NIP Tawqi gives. Where Tawqi gives no NIP the document is not submitted, and the reason is shown.

**Lesson.** The proposal to leave the NIP out was wrong on this repository's own record: Module 1 stores the NIP for the signature block (its review, R15). Search the earlier reviews before proposing an answer.

## R9. INT-50 to INT-55 checked with both sides (13 Dec 2026)

The proposed fields were sent to the maintainers of SILINCAH and Tawqi before they were built.

**Changed.**

- INT-50: the preview must not depend on a position holder or on Tawqi.
- INT-52: "the day it is signed" was wrong. A decree takes effect on the date it is set, which is printed when the document is sent for signature. The signature may follow days later.
- INT-53: Tawqi's verification page does not exist for a document that is still waiting. The address is given from the signature on.
- INT-54 was already built. It had been listed from reading the attachment template alone, without the step that joins attachments.
- INT-58 is new. Tawqi accepts a title of 500 characters and a subject name of 255. The title was sent as both, so a decree with a long title would have been refused after its number was given.

**Lesson.** Ask the other side for the limits and states of each field, not only for its name.
