# Module 7: Obligations — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TK` (test, kewajiban). The service tests are `SkenarioKewajibanTest`, one test per scenario named after its ID; the API by `ApiKewajibanTest`; the pages by `KewajibanUiTest` for what a page adds: adding an obligation with its schedule, the calendar of occurrences, an owner's own page, and the report.

## Starting point

Module 1's fabricated history with its bodies and functions, Module 5's activity types, and Module 6's programs. Added for this module:

- by change set dated 1 Jan 2027: the function `kalender_akademik` assigned to the Kepala Bagian Administrasi Akademik (Lina Contoh), scope the institution; quality assurance stays with the LPM (Fajar Contoh);
- the Kepala Bagian AAK given the Tawqi code `kabag.aak`, and the head of TI recorded as the KPS TI (Dedi Contoh);
- in `src/test/resources/kewajiban/jenis-kegiatan-kewajiban.yaml`, activity types `penyusunan_kalender` (required artefact: the academic calendar, an internal document), `pengumpulan_rps`, `survei_kepuasan`, `laporan_survei`, `diseminasi_survei`, `rencana_tindak_lanjut`, `pemeliharaan_ac`;
- the holidays of 2027 at the head of the starting list (invented: Friday 29 Jan, Wednesday 17 Feb, Monday 22 Mar);
- the academic calendar 2026/2027 entered from the archive with its signed document: even semester starts 15 Feb 2027, lectures 1 Mar, mid-term 19 Apr, final exams 14 Jun, semester ends 30 Jun;
- the starting list in `src/test/resources/kewajiban/kewajiban-contoh.yaml`, all invented:

| Code | Obligation | Owner | Applies to | Schedule | Ahead (activity, reminder) |
|---|---|---|---|---|---|
| `ami` | Audit mutu internal | Function quality assurance | The institution | Every year, due 30 Jun | 30, 14 days |
| `rtm` | Rapat tinjauan manajemen | Position Ketua | The institution | 30 days after `ami` is fulfilled | 14, 7 |
| `kalender` | Penyusunan kalender akademik | Function `kalender_akademik` | The institution | Every year, due 31 Jul | 30, 14 |
| `rps` | Pengumpulan RPS dan kontrak kuliah | Head of the unit | Every program | 7 days before lectures start | 21, 7 |
| `survei` | Survei kepuasan | Function quality assurance | The institution | 14 days before the semester ends | 21, 7 |
| `laporan_survei` | Laporan survei | Function quality assurance | The institution | 30 days after `survei` | 14, 7 |
| `diseminasi` | Diseminasi hasil survei | Function quality assurance | The institution | 14 days after `laporan_survei` | 7, 3 |
| `rtl_survei` | Rencana tindak lanjut survei | Head of the unit | Every program | 14 working days after `diseminasi` | 7, 3 |
| `ac` | Pemeliharaan AC | Position Kepala Bagian AUK (Tono) | The institution | Every 3 months after the last fulfilment | 7, 3 |

The clock stands at 11 January 2027 09:00, Jakarta, and moves where a scenario says so; the daily job is run by hand at each date. Wati Contoh is the administrator of organization data.

## Obligations (OBL-01 to OBL-04; R3, R4)

| ID | Scenario | Expected |
|---|---|---|
| TK-01 | The starting list is imported | Nine obligations, each with its source, owner, scope, schedule, and both lead times |
| TK-02 | An obligation without a lead time for its activity; one with both a position and a function as owner; one whose activity type does not exist | Refused, each with its rule |
| TK-03 | Fajar (quality assurance) adds an obligation; Wati (administrator) adds one; Eko (neither) adds one | Saved; saved; refused |
| TK-04 | `survei` changes from 1 Mar 2027: due 21 days before the semester ends, with a new source version | Occurrences due before 1 Mar keep their terms; later ones not yet started move to the new date; the obligation shows both versions |
| TK-05 | `ac` is closed from 1 Aug 2027 because the facility standard dropped it | No occurrence after 1 Aug; the three earlier ones remain and are reported |
| TK-06 | `diseminasi` is set to run after `rtl_survei`, which runs after it (a loop) | Refused |

## Schedules (OBL-10 to OBL-12; A1)

| ID | Scenario | Expected |
|---|---|---|
| TK-10 | Due dates of `ami` for 2027 and 2028 | 30 Jun 2027, 30 Jun 2028 |
| TK-11 | Due dates of `rps` for the even semester 2026/2027, per program | TI and SI each 22 Feb 2027 (lectures 1 Mar minus 7 days); the proposed program KB none (not a unit on that date) |
| TK-12 | `laporan_survei`, before `survei` is fulfilled; then `survei` fulfilled on 20 Jun 2027 | No occurrence yet; then due 20 Jul 2027 |
| TK-13 | `rtl_survei` after `diseminasi` fulfilled on Thursday 18 Mar 2027 (an archived cycle) | Due 14 working days later, skipping weekends and the 22 Mar holiday: 8 Apr 2027 (7 Apr without the holiday) |
| TK-14 | `ac` fulfilled on 10 Jan 2027; then fulfilled late on 20 Apr for the April occurrence | Next due 10 Apr 2027; after the late fulfilment, the next is 20 Jul (from the last fulfilment); Tono in charge |
| TK-15 | From 9 Jun 2027 (the end of the even semester minus the longest lead time, 21 days) the calendar 2027/2028 is not signed | No occurrence for its semesters; the administrator and whoever carries `kalender_akademik` (Lina) are told once |
| TK-16 | Holidays of 2028 not yet entered when a working-day deadline falls in 2028 (`diseminasi` fulfilled 20 Dec 2027) | No due date computed; the administrator is told the holidays of 2028 are missing |

## The academic calendar (OBL-11; R1, A2)

| ID | Scenario | Expected |
|---|---|---|
| TK-20 | The daily job on 1 Jul 2027 | Occurrence of `kalender` for 2027/2028 due 31 Jul; a planned activity `penyusunan_kalender` held by the institution with Lina in charge, registered 30 days before (on the run that first finds it inside the lead time) |
| TK-21 | Lina drafts the calendar 2027/2028 in the activity: odd semester starts 1 Sep 2027, lectures 13 Sep, mid-term 1 Nov, final 3 Jan 2028, end 31 Jan; even semester likewise | A draft internal document with those dates; not yet used by schedules |
| TK-22 | Wati (the administrator, who does not carry the function) drafts a calendar | Refused |
| TK-23 | The calendar is signed by the Kepala Bagian AAK in Tawqi on 20 Jul 2027 | Its dates are the calendar of 2027/2028; `rps` for the odd semester is due 6 Sep 2027 per program; the `kalender` occurrence is fulfilled on time |
| TK-24 | A calendar with lectures starting before the semester starts; one with mid-term after final exams | Refused at drafting, each with its rule |
| TK-25 | TI's activity gets its evidence on 16 Aug; a revised calendar moves lectures of the odd semester to 20 Sep, signed 17 Aug 2027 | SI's `rps` moves to 13 Sep; TI's, already started, stays on 6 Sep; the earlier calendar remains readable with its document |

## Occurrences and fulfilment (OBL-20 to OBL-23; A3, A4)

| ID | Scenario | Expected |
|---|---|---|
| TK-30 | The daily job on 1 Feb 2027 | `rps` occurrences of TI and SI due 22 Feb, each with a planned `pengumpulan_rps` activity held by the program, the program's head in charge (Dedi for TI, Sari as Plt for SI) |
| TK-31 | The job runs again the same day | Nothing created twice |
| TK-32 | SI's activity gets its required evidence final on 20 Feb; TI's on 25 Feb | SI `terpenuhi`; TI `terlambat` |
| TK-33 | No evidence for `ami` by 1 Jul 2027 | `terlewat` |
| TK-34 | Evidence of SI's activity is superseded on 21 Feb by a draft | SI back to `berjalan`; on 23 Feb, `terlewat` |
| TK-35 | Unit KB founded on 1 Mar 2027; the calendar 2027/2028 entered from the archive; once KB has a head (Nina, 18 Aug) | KB gets its own `rps` occurrence due 6 Sep 2027, Nina in charge |
| TK-36 | KB's occurrence while the program has no head (16 and 17 Aug) | Not created: an error logged, the administrator told once; created once a head is recorded (TK-35) |
| TK-37 | An occurrence of TI closed by Wati with reason "semester dibatalkan"; closing without a reason | `ditutup` with the reason, kept in reports; refused |
| TK-38 | A recorder links an existing activity of another type, or of another unit, to an occurrence | Refused: type and unit must match |

## Reminders and escalation (OBL-30 to OBL-32; R5)

| ID | Scenario | Expected |
|---|---|---|
| TK-40 | The job on 15 Feb 2027 (7 days before `rps`) | Dedi and Sari reminded once; a second run that day sends nothing |
| TK-41 | The job on 22 Feb with SI fulfilled and TI not | Only Dedi reminded again |
| TK-42 | The job on 23 and 24 Feb, TI still unfulfilled | Missed notice to Dedi once, though he is both owner and head of TI, and to the quality assurance carriers (Fajar, Dewi) |
| TK-43 | `ami` missed on 1 Jul 2027 | Notice once each to the owners, who also carry quality assurance (Fajar, Dewi), and to the institution's head (Rina); again on 2 Jul, nothing |
| TK-44 | An activity of an occurrence passes its own completion deadline (Module 5) | Only Module 5's overdue notice; this module adds none for the activity itself. No test here: the daily job reads occurrences only, and Module 5's tests cover its notice |

## Reading and reports (OBL-40 to OBL-42)

| ID | Scenario | Expected |
|---|---|---|
| TK-50 | Eko (any employee) opens the calendar for Feb–Jul 2027, filtered by unit SI | SI's occurrences with due dates, owners, and states |
| TK-51 | Sari opens her own occurrences | SI's `rps` (as Plt head) and nothing of the institution's |
| TK-52 | The report for the even semester 2026/2027 | Per obligation and unit: on time, late, missed, closed; matches TK-32 to TK-37 |
| TK-53 | `kewajiban:<id>` of an occurrence cited from another record | Resolves to the occurrence with its state; an unknown id is "not found" |

## Archive (OBL-51)

| ID | Scenario | Expected |
|---|---|---|
| TK-60 | Through the API with Wati's token: the AMI of 2025 and the RTM of 2025, each linked to its archived activity | Two occurrences for 2025, fulfilled; the report for 2025 shows the cycle |
| TK-61 | An archived occurrence for a period with no obligation in force | Refused |
| TK-62 | The API without a token; with Eko's token | Refused; refused for writing, allowed for reading |
