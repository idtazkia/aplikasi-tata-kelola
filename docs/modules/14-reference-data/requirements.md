# Module 14: Reference data and interview material — requirements

Status: **reviewed by the product owner, 12 Dec 2026.** Based on decision D6 in [`docs/ux/05-role-screen-matrix.md`](../../ux/05-role-screen-matrix.md).

## Problem

During a field assessment the assessors interview staff, lecturers, and students separately. Staff of a supporting unit are asked for facts they do not know by heart: how many rooms, the capacity of each, what equipment the laboratory has, how many books. Auditors ask the same in an internal audit. The facts are spread over spreadsheets and memory, and two people may give two numbers.

This application does not become the inventory of rooms, assets, or books. Weeks before an audit, or months before an accreditation, the unit declares a small set of values as of a date, in a signed document. That document is the paper trail; the application shows the values.

## Actors

| Actor | Does |
|---|---|
| Quality assurance (LPM) | Asks units for their data, composes and publishes the interview material |
| Recorder of a supporting unit (general affairs, HR, IT, library, finance) | Fills in the unit's sheet |
| Head of that unit | Signs it |
| Staff member | Reads the material here |
| Lecturer, student | Reads the material in SILINCAH, with the SILINCAH account they already have |
| SILINCAH | Reads published material through the API |

## Glossary

| Term | Meaning |
|---|---|
| Sheet (*lembar data rujukan*) | Facts of one unit on one topic as of one date: lines of label, value, unit of measure, note |
| Occasion | The internal audit or accreditation round a sheet is prepared for |
| Source | The signed document that declares the values |
| Interview material (*bahan wawancara*) | What one group reads before one occasion |
| Group | Staff, lecturers, or students |

## Requirements

### Sheets

- **RUJ-01** A sheet has a topic, the unit responsible, the date its values hold for, and lines. A value is text or a number with its unit of measure, as declared; the application computes nothing from it.
- **RUJ-02** A sheet is published only with a source: a signed decree, a signed document of an activity (memo, report), or a controlled document in force. No source, no publication.
- **RUJ-03** The source can be produced from the sheet: a memo with the lines as its table, signed by the head of the unit in Tawqi. The values are then typed once, and the sheet is published when the memo is signed.
- **RUJ-04** A published sheet is not edited. A change is a new version with its own date and source; earlier versions stay readable with the occasion that used them.
- **RUJ-05** A new sheet may start from the labels of an earlier one. The earlier values are shown beside the empty fields and are not filled in, so that every value is entered for the new date.
- **RUJ-06** A sheet holds no personal data. HR declares numbers of people, not names.
- **RUJ-07** Published sheets are read by every employee all year (R2), and can be cited as evidence by an audit checklist item and an accreditation item (`lembar:<id>`).

### Asking for data

- **RUJ-10** Quality assurance asks units for sheets for an occasion, with a due date. The request stands in the to-do list of the unit's head and recorders until the sheet is published.
- **RUJ-11** The yearly request before the internal audit is an obligation (Module 7), so nobody has to remember it. For an accreditation it is made when the round is opened.
- **RUJ-12** Quality assurance sees, per occasion, which sheets are missing, in signature, or published.

### Interview material

- **RUJ-20** For an occasion and a group, quality assurance composes material from: published sheets; vision, mission, and goals in force; chosen indicators with target and result; survey results with the follow-up they led to; controlled documents; chosen findings of an earlier assessment with what was done; and short text of its own.
- **RUJ-21** Material for lecturers and students is for one study program; material for staff may be limited to units.
- **RUJ-22** Every fact shows its date and its source.
- **RUJ-23** The material states facts and where they come from. It contains no model answers.
- **RUJ-24** Material is published for a period and leaves view when the period ends. It stays with the occasion as a record.
- **RUJ-25** When something it cites changes, published material keeps what was published and quality assurance is told, so that nobody reads a different number in the middle of an assessment without a decision.
- **RUJ-26** Staff see the material on their home page while it is published, usable at a width of 360 pixels.
- **RUJ-27** A finding chosen for the material becomes readable by that group in the wording entered for the material, not in the text of the audit or assessment record (Module 13, UI-30).

### Reading through the API

- **RUJ-30** An application with the permission *bahan wawancara* reads the published material for lecturers and for students, per study program. Material for staff is not offered.
- **RUJ-31** The conventions of Module 11 apply (INT-10 to INT-13). The answer holds blocks of headings, text, and tables, each fact with its date and the number of its source, and the version and period of the material.
- **RUJ-32** Publication, replacement, and withdrawal are announced through the callback of Module 11.
- **RUJ-33** SILINCAH decides which lecturer or student sees which program's material. It sends no name or student number here.
- **RUJ-34** The answer holds no link that needs an account here. A document is linked only when it is in the public zone of the accreditation site (AKR-31).

### Contract of the endpoint

Draft, revised after a technical review from the SILINCAH side on 12 Dec 2026. Built here 13 Dec 2026; no client exists there yet.

```http
GET /api/v1/integrasi/bahan-wawancara?tanggal=2027-01-25
GET /api/v1/integrasi/bahan-wawancara/{id}
```

- **RUJ-40** The list holds everything published and not withdrawn whose last day is on or after `tanggal`, including material that starts later. Whatever a consumer holds that is not in the list is to be deleted there.
- **RUJ-41** Fields: `id`, `versi`, `status`, `kelompok` (`dosen`, `mahasiswa`), `prodiId`, `kodePddikti`, `judul`, `kegiatan`, `mulai`, `selesai`, `diterbitkanPada`, `bagian: [{judul, blok}]`. `mulai` and `selesai` are dates in Asia/Jakarta, both included.
- **RUJ-42** `kodePddikti` is always present. Material for lecturers or students of a program without a PDDikti code cannot be published.
- **RUJ-43** A replacement keeps its `id` and raises `versi`. A consumer ignores a lower version than its own, because callbacks can arrive out of order. At an equal version only a withdrawal changes anything: it carries the `versi` of the last publication, and `status: ditarik` always applies.
- **RUJ-44** Withdrawn material answers 200 with `status: ditarik` and no `bagian`, so that 404 means unknown only.
- **RUJ-45** One program and group may have several materials at the same time, one per occasion.
- **RUJ-46** Blocks: `paragraf`, `daftar`, and `tabel` as in the document API, and `fakta`: `label`, `nilai`, `satuan` (may be null), `perTanggal`, `sumber`. `nilai` is text in Indonesian notation, printed as it is. Text holds no markup.
- **RUJ-47** `sumber` is `{judul, nomor, tautan}`; `nomor` and `tautan` may be null, `tautan` only for a document in the public zone (RUJ-34). `tabel` in this endpoint carries `perTanggal` and `sumber` as well, null when it states no fact.
- **RUJ-48** A table in interview material has at most four columns, since it is read on a phone.
- **RUJ-49** Events `bahan-wawancara.terbit`, `.diganti`, `.ditarik` carry `id`, `versi`, `status`, `kodePddikti`, and `kelompok`. The consumer then reads the material by its `id`.

## Out of scope

| Item | Where |
|---|---|
| Inventory of assets, rooms, books; depreciation, borrowing | The applications that own them (finance, library, SILINCAH for classrooms) |
| The pages in SILINCAH | SILINCAH's repository |
| Accounts for students here | None; D6 |
| Recording what was asked in an interview | The assessment's berita acara (AKR-20) |

## Decided in review

| # | Subject | Decision |
|---|---|---|
| R1 | Signer of a sheet's memo | The head of the unit that owns the facts (RUJ-03) |
| R2 | Reading published sheets | Every employee, all year (RUJ-07) |
