# Module 15: Letters and memos — test scenarios

IDs are prefixed `TS`. Service tests are `SkenarioSuratTest`; the pages `SuratUiTest`.

## Starting point

Module 1's fabricated history and the invented register codes, with the clock at 11 January 2027 09:00. Wati Contoh heads HR and administers organization data; Eko Contoh is an employee without a position or a role. Tono Contoh records for the study program TI. Tawqi is the stand-in, with the Ketua, the vice chair and the coordinator of TI active.

## Writing

| ID | Scenario | Expected |
|---|---|---|
| TS-01 | The recorder drafts a letter for their unit with a paragraph, a list, particulars and a table, and previews it | The PDF is marked as a draft, has the text of every block, and no number; the register is unchanged |
| TS-02 | The recorder chooses the Ketua as issuer; the issuer of a sibling unit; a unit they do not record for | Accepted; refused; refused |
| TS-03 | A circular by an issuer that may not issue one; a memo with an external address; a letter without a subtype; without an addressee | Refused each |
| TS-04 | A particulars line without a colon; a table row with a cell missing; an empty block | Refused, naming the block and the line |
| TS-05 | A draft is copied, changed, deleted | The copy has the content and no number; the original is unchanged; the deleted one is gone |
| TS-06 | An attachment that is not a PDF; two PDF attachments | Refused; the rendered file has their pages after the letter, and the letter says two |
| TS-07 | Eko opens the form and a draft | Refused; not found |

## Signing

| ID | Scenario | Expected |
|---|---|---|
| TS-10 | A memo is submitted and signed | Numbered in the issuer's register, sent as the memo type; then signed, the register has the file |
| TS-11 | The signer rejects | Number cancelled with the reason; the draft is back with it, and on the home page of whoever submitted it; a second submission gets the next number |
| TS-12 | The signer is not active in Tawqi; later is | `diajukan` with the reason and no number; numbered by the scheduled check |
| TS-13 | A letter that waits for a signer is withdrawn; one Tawqi already has | Draft again; refused |
| TS-14 | Tawqi is unreachable at the send | The number stays, the reason is shown, the scheduled check sends it; withdrawing it instead cancels the number |
| TS-15 | The signer's term ends while it waits | Sent to the new holder with the same number |
| TS-16 | The classification ended after the draft was saved | Refused at submission; still a draft |
| TS-17 | A note and a circular are submitted | Headings *NOTA DINAS* and *SURAT EDARAN*, each with its Tawqi document type |

## Reading

| ID | Scenario | Expected |
|---|---|---|
| TS-20 | A memo to a unit and a position, with a copy to a person, is signed | Everyone resolved that day is notified once and reads it; Eko gets 404 on the page, its file, and the register's file, and sees number and subject in the register |
| TS-21 | The holder of the addressed position changes after the signature | The earlier holder still reads it; the new one does not |
| TS-22 | A circular to all employees is signed; an employee joins afterwards | Notified: the employees of the day; the new one reads it |
| TS-23 | A position nobody exercises is addressed | Refused at submission, naming the position |
| TS-24 | A closed memo | The register shows *Tertutup*; the notification has no subject; addressees read it |
| TS-25 | A signed memo is revoked, without a reason and with one | Refused; revoked in Tawqi, recipients notified, the page and the register's number say so, and evidence that names the number no longer counts |
| TS-26 | A requested document and an activity document are revoked | Their numbers are marked as revoked as well |
| TS-27 | The search by subject, as an addressee and as Eko | Found with a link to the letter; only the register's entry |

## Pages

| ID | Scenario | Expected |
|---|---|---|
| TS-30 | A recorder writes a memo in the browser: adds, moves and removes blocks, chooses addressees, previews, submits | The order is kept, also after a refusal; the page shows the number and *Menunggu tanda tangan* |
| TS-31 | An addressee opens *Surat untuk saya* from the notification, on a phone | The memo and its file; nothing beside the screen |
