# Module 14: Reference data and interview material — test scenarios

IDs are prefixed `TB`. Service tests are `SkenarioDataRujukanTest` (TB-01 to TB-25) and `SkenarioBahanTest`; the agent API is `ApiDataRujukanTest` and `ApiBahanTest`; the endpoint `SkenarioBahanAplikasiTest`; the pages `DataRujukanUiTest`.

## Starting point

Module 1's fabricated history with the clock at 10 January 2027 09:00, Module 10's invented instrument with a round of TI, and an approved audit plan. Fajar Contoh carries `penjaminan_mutu`. The laboratory (LAB) has a head who is active in Tawqi and a recorder; Dedi Contoh heads TI; Eko Contoh is an employee with no role here. Topic *Laboratorium komputer* of LAB with the lines *Jumlah komputer* 40 unit and *Kapasitas ruang* 30 kursi.

## Sheets

| ID | Scenario | Expected |
|---|---|---|
| TB-01 | The recorder drafts the sheet and makes the memo; the head signs | Published as version 1 at the signature, source the memo's number; the memo holds the same lines; the activity has its evidence |
| TB-02 | Eko, and the recorder of another unit, draft a sheet for LAB | Refused |
| TB-03 | A line changes while the memo waits | Refused |
| TB-04 | The head rejects the memo; a line is corrected and the memo sent again | Back to draft with the reason; published after the second signature |
| TB-05 | A published sheet is edited | Refused; a new version can be started, and only one at a time |
| TB-06 | Version 2 is started from version 1 | Labels and units copied, values empty, earlier values shown with their date; making the memo is refused naming the empty lines |
| TB-07 | Version 2 is published | Version 1 stays readable with its values and source |
| TB-08 | A sheet is published on an existing decree: by the recorder; by the head; on a decree no longer in force | Refused; published; refused |
| TB-09 | The memo is revoked after publication | State *sumber gugur*; an accreditation item that cites the sheet is *not final* |
| TB-10 | A line holds a 16-digit number; an email address | Refused, naming the line |
| TB-11 | LAB has no head on the day | The memo is refused with that reason; the draft stays |
| TB-12 | Eko reads the published sheet, then a draft | Shown; not found |

## Requests

| ID | Scenario | Expected |
|---|---|---|
| TB-20 | Fajar asks LAB for the topic for the audit, due 20 January | In the to-do list of the head and the recorder; both notified once; the occasion shows *missing* |
| TB-21 | The recorder drafts from the request, the head signs | *Draft*, *waiting*, *published*; gone from the to-do list |
| TB-22 | Fajar answers a request for the accreditation round with the published version | Nothing in the unit's to-do list |
| TB-23 | A later version is published | Both occasions still show the version they used |
| TB-24 | The same topic is asked twice for one occasion; a request is cancelled without a reason; Eko asks | Refused each |
| TB-25 | The yearly obligation is started and its memo signed | The obligation is met |

## Material

| ID | Scenario | Expected |
|---|---|---|
| TB-30 | Fajar composes for students of TI: a sheet, the vision and mission, an indicator, a document, own text; publishes 25 January to 5 February | Every fact with date and source; text as it was at publication |
| TB-31 | Publication with a draft sheet, an indicator without a value, a survey under its minimum, a finding without wording, and a decree for named readers | Refused in one answer naming all five; nothing published |
| TB-32 | Material for students of a program without a PDDikti code; for lecturers without a program; for staff with a program | Refused each |
| TB-33 | The indicator's value is corrected after publication | Material unchanged; the daily job notifies Fajar once, also when it runs twice; the page shows both values |
| TB-34 | A cited sheet gets a new version; the replacement is published | The page shows the new values beside the published ones; same `id`, version 2 with the new values; version 1 kept; no further notice |
| TB-35 | The day after the period | Not on the home page, not in the list; still with the occasion |
| TB-36 | Withdrawal without a reason; with one; publishing again | Refused; withdrawn; refused |
| TB-37 | Eko opens staff material, then that of TI's students; Dedi opens the latter | Shown; not found; shown |
| TB-38 | A finding is in the material | Only the wording entered for it appears, nowhere the text of the audit |
| TB-39 | Staff material limited to LAB | On the home page of LAB's recorder, not of Eko; Eko finds it in the list |

## Endpoint and events

| ID | Scenario | Expected |
|---|---|---|
| TB-50 | An application without the permission reads the list | 422 `izin_aplikasi_kurang`; it receives no event |
| TB-51 | The list on 24 January, on 5 February, on 6 February | Material starting later is included; included; not included |
| TB-52 | One material is read | Fields of design section 5, matching the OpenAPI description |
| TB-53 | Withdrawn material; staff material; an unknown id | 200 `ditarik` without `bagian`; 404; 404 |
| TB-54 | Publication, replacement, withdrawal | Three events in order with `versi` 1, 2, 2 |
| TB-55 | A source in the public zone, before and after it is in a package | `tautan` null; the address on the site |
| TB-56 | An event of a request and one of organization data | Unchanged |

## Pages

| ID | Scenario | Expected |
|---|---|---|
| TB-70 | Request to published sheet through the pages, as Fajar, the recorder, and the head | As TB-20 and TB-21 |
| TB-71 | Compose, preview, publish, then read as staff at 360 pixels | No horizontal scrolling; date and source beside each fact |
| TB-72 | The accessibility check on every page of the module | No violation |
