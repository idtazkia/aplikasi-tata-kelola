# Module 3: Register — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TR` (test, Register). The service tests are `SkenarioRegisterTest`, one test per scenario named after its ID; the pages are tested by `RegisterUiTest` for the scenarios a page adds something to: allocation with its preview, refusals in words, attaching a file, cancelling, searching as an employee, and recording a SILINCAH number.

## Starting point

Module 1's fabricated history (`src/test/resources/organisasi/sejarah-contoh.yaml`) and a sample of the code lists (`src/test/resources/register/register-contoh.yaml`) are imported. The sample holds the codes of PENOMORAN-NASKAH §3, issuers mapped to the history's positions (KET → Ketua, SEN → Ketua Senat, WK1, WK2, SI, TI, SDM, LPM, and the other heads), and the managers of design A1 (`MEMO` with SILINCAH, everything else here). Number format: `{URUT}/{JENIS}-{PENERBIT}/{KLAS}/STMIK-TZK/{TAHUN}`. The clock stands at 10 January 2027 09:00, Jakarta, unless a scenario moves it.

Persons used below, all invented:

| Person | Positions on the scenario dates |
|---|---|
| Rina Contoh | Ketua |
| Budi Contoh | Wakil Ketua I; Plh Ketua where a scenario records Rina's absence |
| Gita Contoh | Ketua Senat |
| Wati Contoh | Kepala Bagian SDM; administrator of organization data |
| Eko Contoh | Employee without a position |

## Codes and allocation

| ID | Scenario | Expected |
|---|---|---|
| TR-01 | Wati allocates an SK of the Ketua, classification AK, dated 10 Jan 2027, subject "Penetapan kurikulum Program Studi Sistem Informasi 2024" | `001/SK-KET/AK/STMIK-TZK/2027`, reserved; expected signer Rina Contoh as Ketua |
| TR-02 | Then an SK of the Ketua, classification KP, same day; then a letter of the head of SI, classification AK | `002/SK-KET/KP/STMIK-TZK/2027`; `001/S-SI/AK/STMIK-TZK/2027`: the classification does not select the register, the issuer does |
| TR-03 | Ten allocations in the Ketua's SK register at the same moment | Ten different consecutive numbers, none missing |
| TR-04 | An SK of the Ketua dated 9 Jan 2027 after TR-01; then one dated 11 Jan 2027 while the clock says 10 Jan | Refused: earlier than the latest number of the register; refused: a date in the future |
| TR-05 | An inserted number after `001/SK-KET`, dated 10 Jan 2027, reason "SK susulan, ditandatangani pada tanggal yang sama"; then one without a reason; then one dated 9 Jan, before `001` | `001A/SK-KET/…`; refused (reason required); refused (outside the dates of `001` and `002`) |
| TR-06 | An SK of Wakil Ketua I; a letter with classification `XX`; an SK with subtype "undangan" | Refused: SK may be issued by the Ketua and the Senate only; refused: unknown classification; refused: subtype only for letters |
| TR-07 | Rina is recorded absent 18–22 Jan 2027 with Budi as Plh Ketua; on 20 Jan an SK of the Ketua is allocated | Expected signer Budi Contoh as Plh. Ketua |
| TR-08 | A new position "Kepala Unit Uji" with issuer code UJI and no holder; a letter of UJI is allocated | Refused: nobody exercises that position on that date |
| TR-09 | An SK of the Senate, classification AK | `001/SK-SEN/AK/STMIK-TZK/2027`, expected signer Gita Contoh as Ketua Senat |

## Life of a number

| ID | Scenario | Expected |
|---|---|---|
| TR-10 | Wati attaches the signed PDF to `001/SK-KET`; then tries a text file on `002` | `001` is set (ditetapkan) with the file's name and time; the file read back is byte-identical; the text file is refused (not a PDF) |
| TR-11 | `002/SK-KET` is cancelled with reason "SK batal ditandatangani"; then without a reason; then `001` (already set) is cancelled; then a new SK of the Ketua | Cancelled and still listed; refused (reason required); refused (a set number cannot be cancelled); the new SK is `003`, not `002` |
| TR-12 | The classification of `002/SK-KET/KP` is corrected to TK with reason "Salah klasifikasi" | The number reads `002/SK-KET/TK/STMIK-TZK/2027`; sequence and date unchanged; the correction shows who, when, why, before and after. Changing its subject or date is refused by the database |
| TR-13 | On 25 Jan 2027 the reserved numbers are listed | Numbers reserved on 10 Jan without a file are listed as overdue (more than 14 days); numbers with a file are not |
| TR-14 | An erratum letter of the Ketua refers to `001/SK-KET` | The letter shows the number it corrects; `001/SK-KET` shows the erratum that refers to it |

## Managers

| ID | Scenario | Expected |
|---|---|---|
| TR-20 | A memo of the head of SI is allocated; then Wati records `001/MEMO-SI/AK/STMIK-TZK/2027` issued by SILINCAH; then records it again | Refused: the memo register is managed by SILINCAH; recorded; refused (the number exists) |
| TR-21 | The manager rows are removed for type `ND`; an ND is allocated | Refused: no manager is set for the register |
| TR-22 | SILINCAH's memo row is closed on 1 Feb 2027 and the application's row opened; on 1 Feb a memo of the head of SI is allocated | `002/MEMO-SI/AK/STMIK-TZK/2027`, continuing after the recorded number |

## Looking up

| ID | Scenario | Expected |
|---|---|---|
| TR-30 | Eko searches "kurikulum"; then opens the allocation page | Finds `001/SK-KET/AK/STMIK-TZK/2027` with its subject, date, status, and expected signer; refused on the allocation page (not an administrator) |
| TR-31 | Wati records `003/MEMO-SI` after `001` and opens the report | The memo register shows the gap at `002`; the Ketua's SK register shows no anomaly |

## Old numbers

| ID | Scenario | Expected |
|---|---|---|
| TR-40 | The archive sample is imported: two entries share `003/SK-KET/STMIK-TZK/II/2024`, one entry is unreadable | Both entries kept, marked as one conflict with their subjects; the unreadable entry has no number and states why; a search for `003/SK-KET` finds both |
| TR-41 | The old-format register of December 2026 is imported with numbers up to `041`; on 15 Dec 2026 an SK of the Ketua is allocated | `042/SK-KET/STMIK-TZK/XII/2026` |
| TR-42 | A hand-kept list of January 2027 is imported: `001` to `003` of the Ketua's SKs; then an SK of the Ketua is allocated; then a list with `001` and `003` only | `004/SK-KET/…`; the second list is refused (gap at `002`) |

## Incoming and controlled documents

| ID | Scenario | Expected |
|---|---|---|
| TR-50 | A decree of the Foundation numbered `012/SK-YTC/I/2027` is recorded as incoming; then a partner's letter | Agenda numbers `M-2027-001` and `M-2027-002`; the original numbers are kept as received |
| TR-51 | A new SOP with classification PM, put into force by `001/SK-KET`; its revision, put into force by `003/SK-KET`; a second SOP in PM | `SOP-PM-01 rev 00`, then `SOP-PM-01 rev 01`, each showing the decree that put it in force; `SOP-PM-02 rev 00` |

## Audit

| ID | Scenario | Expected |
|---|---|---|
| TR-60 | After TR-01, TR-10, TR-11, TR-12 | The audit trail lists the allocation, the file, the cancellation, and the correction, each with Wati Contoh as administrator of organization data |

## Coverage

| Requirement | Scenarios |
|---|---|
| REG-01, REG-02 | TR-01, TR-02, TR-41 |
| REG-03 | TR-06 |
| REG-04 | TR-01, TR-07, TR-08, TR-09 |
| REG-05 | TR-20 to TR-22 |
| REG-10, REG-11 | TR-01 to TR-03, TR-11 |
| REG-12 | TR-01, TR-30 |
| REG-13 | TR-04 |
| REG-14 | TR-05 |
| REG-15, REG-21 | TR-14 |
| REG-16 | TR-12 |
| REG-20 | TR-10, TR-11 |
| REG-22 | TR-13 |
| REG-23 | TR-60 |
| REG-30, REG-31 | TR-50, TR-51 |
| REG-40 | TR-30, TR-40 |
| REG-41 | TR-31 |
| REG-50 to REG-52 | TR-40 to TR-42 |
