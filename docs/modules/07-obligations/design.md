# Module 7: Obligations — design

Status: **decided, 11 Dec 2026.** A1 to A4 reviewed with the product owner, one by one, and accepted: four structured schedule kinds (A1); the academic calendar as the signed document of a yearly obligation of the function `kalender_akademik` (A2); occurrences stored and generated ahead (A3); their state computed from the fulfilling activity (A4).

## 1. Obligations (OBL-01 to OBL-04)

| Table | Columns |
|---|---|
| `kewajiban` | `id`, `kode`, `judul`, `sumber` (text reference to the document and clause, Module 5 A7, e.g. `dokumen:<id>` with the clause), `jenis_kegiatan` (Module 5 type that fulfils it), owner: `jabatan_id`, `fungsi`, or `kepala_unit` (exactly one, R3; `kepala_unit` = the head of the occurrence's unit on its date, ORG-07d, for an obligation applying to every unit of a type, such as RPS for every program), scope: `unit_id` (one unit) or `jenis_unit` (every unit of that type, OBL-02), `hari_sebelum` (lead time of the planned activity, required, R2), `hari_ingat` (lead time of the reminder, required), `tempat` and `moda` of the planned activity (required: Module 5 requires them and there is no default), the schedule (section 2), `dijadwalkan_sejak` (the first due date the daily job generates), `berlaku` (daterange: when the source requires it; archived occurrences need it in force), audit columns |

**History (OBL-03).** A change of terms closes the row on a date and opens a new one with the same `kode`, as Module 1's names do. Occurrences keep the row that created them.

## 2. Schedules (OBL-10 to OBL-12)

**A1. Four structured kinds, not a recurrence rule string.** `jadwal` is one of `kalender`, `akademik`, `interval`, `sesudah`, each with its own columns:

| Kind | Columns | Due date |
|---|---|---|
| `kalender` | `periode` (`tahun`, `semester`, `kuartal`, `bulan`), `hari_ke` (day of the period) | The day of each period |
| `akademik` | `acuan` (`mulai_semester`, `mulai_kuliah`, `uts`, `uas`, `akhir_semester`), `geser_hari` (signed) | The calendar date of each semester plus the shift |
| `interval` | `bulan_interval` | N months after the last fulfilment |
| `sesudah` | `kewajiban_sebelum`, `geser_hari`, `hari_kerja` (boolean) | N days, or working days, after the earlier obligation's occurrence is fulfilled |

An iCalendar RRULE would cover `kalender` and `interval` only; academic dates and steps after another duty are not recurrence rules. Four checked shapes keep each schedule readable and validated in the database.

**Working days (OBL-12).** `hari_libur (tanggal, keterangan)`, entered per year by the administrator from the national holiday decree and the campus's own, a whole year at once (`tahun_libur`, with its basis); weekends are not working days. A deadline in working days that crosses a year not entered is not computed; the administrators are told once (TK-16).

**Day of the period.** A calendar schedule names the month within the period (not for monthly) and the day. The day must exist in every period: up to the month's length for yearly schedules (February at most 28), up to 28 for the others. Nothing is moved to the end of a shorter month.

## 3. The academic calendar (OBL-11, R1)

**A2. The calendar is itself an obligation's fulfilment.** Preparing the academic calendar is an obligation owned by the function `kalender_akademik`, each year before the academic year starts. Its occurrence registers an activity (Module 5) whose internal document is the calendar: a new template `kalender_akademik` (Typst) whose fields are the dates of both semesters, drafted by whoever carries the function and signed in Tawqi through the pipeline of Modules 4 and 5. Once signed, its dates are copied into `kalender_akademik (tahun_akademik, semester, acuan, tanggal, naskah_id)`, the table schedules read. A revised calendar is a new document; its signature replaces the earlier dates from then on, and occurrences not yet due are recomputed.

The function `kalender_akademik` is added to Module 1's catalog by migration, as `penjaminan_mutu` was; who carries it is data.

**How Module 5 learns of the template (build).** Module 5 offers the interface `IsiNaskah` for a template another module owns: checks when the draft is written (here: the drafter carries `kalender_akademik` for the activity's unit; both semesters, dates in order), the fields as the template shows them, and what follows the signature, in the signing transaction (here: the dates are copied into `kalender_akademik` with `berlaku_sejak` the signing date). A calendar signed before the application is entered from the archive with the activity holding its scan.

**Missing calendar (TK-15).** When the last calendar's even semester ends within the longest lead time of the academic obligations, and the next year's calendar is not signed, the administrators and whoever carries `kalender_akademik` are told once; no occurrence is computed for a semester without dates.

## 4. Occurrences (OBL-20 to OBL-23)

**A3. Occurrences are stored, generated ahead.** `jatuh_tempo (id, kewajiban_id, unit_id, periode, tanggal, kegiatan_id, ditutup_pada, alasan_tutup)`, unique per obligation, unit, and period. A daily job creates the occurrences of every obligation whose next due date falls within the longest lead time ahead, resolves the owner on that date, and registers the planned activity `hari_sebelum` days before. An occurrence carries the reminders sent, the activity linked, and a closure with its reason; computing occurrences on the fly would leave nowhere to keep those.

**A4. The occurrence's state is computed from its activity, not stored**, as an activity's status is (Module 5 A1): `menunggu` (no activity), `berjalan`, `terpenuhi`, `terlambat`, `terlewat`, `ditutup`. The activity's completeness (ACT-30) decides fulfilment; the date it became complete decides on time or late.

**The date an activity became complete** (found at build time: Module 5 kept no such date, only the evidence's status and database timestamps in real time). Each evidence records `final_tanggal`, the date it turned final, written by the application from its clock; existing final evidence takes the date of its last write. An activity is complete on the latest, over its required artefacts, of the earliest final evidence still in force; a reference is final from the later of its attachment and its source's date (the number's date, the decree's enactment); an archived activity counts as complete on its end date; one with no required artefact, on its start (`tanggal_lengkap_kegiatan`).

**Recomputation.** When an obligation changes, or a new calendar is signed, occurrences not yet due and not yet linked to a started activity (one with any evidence or internal document) are recomputed by the daily job, which works out due dates 400 days ahead for this; the others keep their dates. The planned activity moves with its occurrence, unless that would put it before its registration.

**The planned activity (OBL-23).** Registered by the scheduler's system account (Module 5 `daftarkanSistem`), held by the occurrence's unit, `mulai` and `selesai` on the due date, the obligation's `tempat` and `moda`. The person in charge is an owner resolved that day, heads of units first, then by name; the other owners are participants. An occurrence whose due date has already passed when it is created gets no activity. Module 5 change: **the person in charge of an activity records it**, as a recorder of its unit does, because an owner may sit outside the holding unit (quality assurance in the LPM owns the institution's AMI).

**Which units, and when.** The units an obligation applies to are those existing on the due date. An occurrence after another obligation applies to the same unit as the earlier occurrence when both apply to the same unit type, otherwise to every unit of its own scope.

## 5. Reminders and escalation (OBL-30, OBL-31)

Problems the job cannot resolve (no owner, no unit head, no quality assurance carrier, no calendar, no holidays) are logged and told once each to whoever can repair them (`masalah_kewajiban`).

The daily job sends, once each and recorded per occurrence: the reminder `hari_ingat` days before to the owner; on the due date, again if not fulfilled; on the day after, the missed notice to the owner, the head of the unit (ORG-07d), and whoever carries quality assurance (ORG-09e). An owner or head that cannot be resolved is an error, logged and told to the administrator.

## 6. Reading and reports (OBL-40 to OBL-42)

`KueriKewajiban`: obligations on a date; the calendar of occurrences for a range, filtered by unit, owner, and state; a person's own; the report per period (fulfilled, late, missed, closed) per obligation and unit; `status("kewajiban:<id>")`.

## 7. Import and archive (OBL-50, OBL-51)

The starting list is a YAML file of the installation, imported once (as Module 5's type lists). Past cycles enter through the agent API: an occurrence for a past period, linked to the activity that fulfilled it.

## Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.kewajiban.jadwal-periksa` | Cron of the daily job; `-` off |

## Pages

| Path | Who | Does |
|---|---|---|
| `/kewajiban` | Employees | Obligations on a date with their source, owner, scope, schedule |
| `/kewajiban/kalender` | Employees | Occurrences in a range by unit, owner, state |
| `/kewajiban/saya` | Owners | Their own occurrences |
| `/kewajiban/baru`, `/kewajiban/{id}/ubah` | Administrator, quality assurance | Add, change from a date, close |
| `/kewajiban/laporan` | Employees | The report per period |
| `/kewajiban/libur` | Administrator | Holidays per year |
