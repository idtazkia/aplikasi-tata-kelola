# Module 11: Integration — test scenarios

Written after the design and before the code. IDs are prefixed `TI`. The starting point is the fabricated history and the sample code lists, clock at 11 January 2027 09:00 Jakarta, stand-in Tawqi, and an application `siakad` with one key, a callback received by the test, and permission for `S-WK1/AK`, `S-SI/AK`, `ST-WK1/AK`, `MEMO-SI/AK` and `SK-KET/AK`.

## Applications and keys

| ID | Scenario | Expected |
|---|---|---|
| TI-01 | The system administrator registers an application with a callback that is not HTTPS on an HTTPS installation | Refused |
| TI-02 | A key is made, used, and a second one made beside it; the first is revoked | Both work until the first is revoked; then it answers 401 and the second still works |
| TI-03 | A key past its end date; a key of a deactivated application | 401 |
| TI-04 | An application key on a personal endpoint; a personal token on an application endpoint | 401 for both |
| TI-05 | The audit trail after a request | Names the application and who asked for it |

## Requesting a document

| ID | Scenario | Expected |
|---|---|---|
| TI-10 | A student's letter is sent | 201 with an id and status `diterima`; no number, nothing sent to Tawqi |
| TI-11 | The same request is sent again, its fields in another order | 200 with the same id; one request stored |
| TI-12 | The same reference with another subject | Refused `referensi_isi_beda` |
| TI-13 | An unknown field; an unknown block; a missing subject; a title on a letter | 400 for the first two; refused for the others, naming the field |
| TI-14 | A type, issuer or classification the application has no permission for | Refused `izin_aplikasi_kurang` |
| TI-15 | An issuer not allowed for the type | Refused as on the pages |
| TI-16 | A statement, a letter, an assignment, a memo and a decree are sent without naming a layout; one names `bentuk` | Each gets the layout of its type; the last is refused as an unknown field |

## Issuing

| ID | Scenario | Expected |
|---|---|---|
| TI-20 | The waiting letter is processed | Number `001/S-WK1/…`, status `menunggu_tanda_tangan`, one document in Tawqi for `wk1` with the Tawqi type of letters |
| TI-21 | The official signs | Status `ditandatangani`, number `ditetapkan`, the signed PDF served to the application |
| TI-22 | The official rejects | Number cancelled with the reason, status `ditolak` |
| TI-23 | Tawqi is down when the letter is processed | Stays `diterima` with the reason; issued at the next attempt, not before the interval |
| TI-24 | The send to Tawqi fails after the number was given | Sent again by the next run with the same number |
| TI-25 | The holder leaves while it waits | Same number, next holder |
| TI-25a | The holder leaves and nobody is appointed yet; checked twice; then a successor is appointed and active | The reason in `tertundaKarena` and on the administrator's list; `berubahPada` moves once for the same reason; then sent to the successor with the same number and no reason |
| TI-26 | Withdrawn before processing; withdrawn after a failed send; withdrawn while waiting in Tawqi | Accepted; accepted and the number cancelled; refused |
| TI-27 | A signed letter is revoked with a reason | Status `dicabut`, Tawqi's document revoked, the number stays `ditetapkan` |
| TI-28 | Text with Typst markup in a paragraph | Printed as written |
| TI-29 | Each shape and each block, with an attachment | The PDF holds every text; the signature box is inside a page |
| TI-29a | A letter with an attachment and one without; Tawqi holds the signer's name with a title | Name and NIP printed as in Tawqi; "Lampiran: 1 berkas" on the first letter only |
| TI-29b | Tawqi gives no NIP for the signer | The request waits with the reason; no number, nothing submitted |

## Decrees

| ID | Scenario | Expected |
|---|---|---|
| TI-30 | The academic calendar is sent as a decree with an attachment | A draft in Decrees with its parts and the attachment's PDF; the request is `diperiksa`; administrators are told |
| TI-31 | The administrator sets readers and submits; the Ketua signs | The request is `ditandatangani` with the decree's number and file |
| TI-32 | The administrator refuses the request | `ditolak` with the reason; the draft can no longer be submitted |
| TI-33 | A later decree revokes it | The request becomes `dicabut` |

## Outcomes

| ID | Scenario | Expected |
|---|---|---|
| TI-40 | The receiver answers 200 | One delivery, its signature valid, the body naming number and status |
| TI-41 | The receiver answers 500, then 200 | Sent again after the interval, same delivery id and body |
| TI-42 | The receiver fails at every attempt | `gagal`, administrators notified; sent again from the page |
| TI-43 | Changes since a moment, read two at a time | Every request once, in order |
| TI-44 | A change set is enacted | `organisasi.berubah` for the application that may read organization data, nothing for the other |

## Reading

| ID | Scenario | Expected |
|---|---|---|
| TI-50 | Units, positions and programs on a date | As recorded on that date; no identity number or phone number in any answer |
| TI-51 | The same without the permission; without a date | Refused; 400 |
| TI-52 | Another application's request | 404 |

## Closed documents

| ID | Scenario | Expected |
|---|---|---|
| TI-60 | An employee looks up the number of a closed letter, and searches for the student's name | Number, type and date with the subject hidden; the search finds nothing; the file is refused |
| TI-61 | The administrator and the signer do the same | Subject and file shown |

## Found by the first consumer

| ID | Scenario | Expected |
|---|---|---|
| TI-80 | A statement, a letter, a memo and a decree with an attachment are previewed; nobody holds the position; Tawqi is down | A PDF marked as a draft with the content; no request, number, decree, file or trail entry |
| TI-81 | A preview with an unknown field, without permission, with an end before the effective date | Refused with the rules a request gets |
| TI-82 | The body of a preview is then sent as a request | 201; the preview did not use up the reference |
| TI-83 | A closed statement with `subjek`; one with `pengenal` and no label; a letter without `subjek`; a decree with `subjek` | Name and NIM at Tawqi, the title only the number; refused; the number as subject; refused |
| TI-84 | A subject line of 401 characters in a request and in a decree's draft | Refused `perihal_terlalu_panjang`; nothing stored |
| TI-85 | A decree with `berlakuSejakDitetapkan`, submitted two days later, rejected, and submitted again the day after | Takes effect on the printed date each time; without a date in between |
| TI-86 | A decree with both a date and `berlakuSejakDitetapkan`; with neither | Refused |
| TI-87 | The status of a letter and of a decree while waiting, signed, and revoked | `verifikasi` null, then code and address, which stay after revocation; the event holds them too |
| TI-88 | A table with an empty cell; with a null cell | Printed; refused |

## Pages

| ID | Scenario | Expected |
|---|---|---|
| TI-70 | The system administrator registers an application, adds a permission and a key | The key and the secret are shown once |
| TI-71 | The administrator of organization data opens the requests and one request | Content, state and events shown |
| TI-72 | The administrator drafts a decree that takes effect when it is set | The page says so until the decree has a date |
