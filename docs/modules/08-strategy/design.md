# Module 8: Strategy and indicators — design

Status: **decided, 11 Dec 2026.** A1 to A7 reviewed with the product owner, one by one, and accepted: plans versioned as a whole (A1); targets in plan versions, realization apart (A2); computed measures in code (A3); computed values live until the period is closed (A4); similarity run when a draft is checked (A5); one-step approval of a unit's Renop (A6); rights as drafted (A7).

Package `id.ac.tazkia.tatakelola.strategi`; migration `V2026.12.11.12__strategi.sql`.

## 1. Plans and their versions (STR-01 to STR-05, STR-14)

**A1. A plan is versioned as a whole; a statement belongs to one version.** A revision copies the plan's statements, links, and targets into a new draft version, which is edited freely until adopted. The alternative, a period per statement row (as Module 1's names), fits single changes but not R1: a whole new set is drafted, checked, and adopted at once, and a draft must sit beside the version in force without touching it. Codes stay the same across versions, so `(rencana, kode)` names a statement over its history.

| Table | Columns |
|---|---|
| `rencana` | `id`, `jenis` (`vmts`, `rip`, `renstra`, `renop`), `unit_id` (the institution, or one unit: a program's VMTS, a unit's Renop), `kode` (`RENSTRA-2024`, `RENOP-SI-2027`), `judul`, `periode` (daterange; empty for `vmts`), `dokumen_terkendali_id` (Module 3; required for a plan adopted by decree), audit columns |
| `versi_rencana` | `id`, `rencana_id`, `nomor` (1, 2, …), `status` (`draf`, `diajukan`, `berlaku`, `digantikan`, `batal`), `berlaku` (daterange, set on adoption), adoption: `keputusan_id` (decree) or `disetujui_oleh` and `disetujui_pada` (unit Renop, A6), `arsip` (boolean: recorded as it was, STR-60), audit columns |
| `pernyataan` | `id`, `versi_rencana_id`, `jenis`, `kode`, `teks`, `urutan`, and for a Renop plan line: `jabatan_id` (person in charge), `jadwal` (quarter or dates in the plan's year); unique `(versi_rencana_id, kode)` |

Statement kinds per plan kind: `vmts`: `visi`, `misi`, `tujuan`, `nilai`; `rip`: `fokus`, `fase` (with its own period); `renstra`: `sasaran`, `program`; `renop`: `butir` (plan line). Checked by a table `jenis_pernyataan (jenis, jenis_rencana)`.

One version in force per plan on a date (exclusion constraint on `berlaku`). Adopting a version closes the one before it on the day before. Nothing is deleted: a draft never adopted is `batal`.

## 2. Links (STR-10 to STR-12)

| Table | Columns |
|---|---|
| `aturan_turunan` | `jenis_bawah`, `jenis_atas`, `tingkat` (`sama`: same unit; `induk`: the unit's parent on the plan's date; `lembaga`: the institution's plan). Seeded by the migration from STR-10 |
| `turunan` | `id`, `pernyataan_id` (lower), the higher statement by `atas_rencana_id` and `atas_kode`, `versi_dikonfirmasi_id` (the version of the higher plan the link was made or re-confirmed against), `kontribusi` (text, required), `dikonfirmasi_oleh`, `dikonfirmasi_pada` (set on re-confirmation), `menggantikan_id` (the link it re-confirms) |

`LayananStrategi` refuses a link whose kinds and units do not match a rule (first tier of STR-13); links point only to a higher kind, so no cycle can be stored.

**Stale links (STR-12).** A link names the higher statement by plan and code, not by row, so a new version of the higher plan does not touch links to statements it left unchanged. A link is stale when, in the higher plan's version in force, the code is gone or its text differs from the version the link was confirmed against. Links inside one plan are copied with the plan's draft and edited there.

**Re-confirmation.** Whoever maintains the lower plan either re-confirms it, which adds a link confirmed against the new version with `menggantikan_id` and keeps the old row, or drafts a new version of the lower plan. Re-confirmation is the one change to a version in force; it changes no text, only the version pointed to, and is recorded with who and when.

## 3. Indicators, targets, realization (STR-20 to STR-25, STR-46)

| Table | Columns |
|---|---|
| `indikator` | `id`, `kode` (`IND-LULUSAN-IPK`), `nama`, `definisi`, `satuan` (`persen`, `jumlah`, `skor`, `peringkat`), `skala_id` (for `peringkat`), `arah` (`naik`, `turun`), `metode` (`hitung`, `lapor`, `aplikasi_lain`), `pengukur` (for `hitung`, A3), `parameter` (jsonb, for `hitung`), `sumber_luar` (for `aplikasi_lain`: `pddikti`, `sister`, `silincah`, `hris`) and `rujukan_luar` (`SI K2024 CPL-11`), `jenis_periode` (`tahun`, `tahun_akademik`, `semester`), `jabatan_id` or `fungsi` (person in charge), `agregasi` (`jumlah`, `rata_tertimbang`, `minimum`, `tidak_ada`), `bobot_indikator` (for `rata_tertimbang`: the indicator giving each unit's weight, such as the number of lecturers), `berlaku` (daterange; a changed definition is a new row with the same `kode`, ADR-0005), audit columns |
| `skala` and `nilai_skala` | An ordered scale (`Baik` < `Baik Sekali` < `Unggul`), compared by rank |
| `indikator_rencana` | `versi_rencana_id`, `pernyataan_id` (the objective, program, or plan line it measures), `indikator_kode`, `klasifikasi` (`iku`, `ikt`) |
| `target_indikator` | `versi_rencana_id`, `indikator_kode`, `unit_id`, `periode` (text in the indicator's period kind: `2027`, `2027/2028`, `20271`), `nilai` (numeric) or `nilai_skala_id`; unique per version, indicator, unit, period |
| `capaian_indikator` | `id`, `indikator_kode`, `unit_id`, `periode`, `nilai` or `nilai_skala_id`, `asal` (`lapor`, `hitung_beku`, `baseline`), `bukti` (text references, Module 5 A7, at least one for `lapor`), `berkas_id` (a file held outside), `menggantikan_id` and `alasan` (correction, STR-24), audit columns |

**A2. Targets belong to plan versions; realization does not.** A target is what a plan says; a realization is what happened, whatever plan is in force. Two plan versions in force that set different values for one indicator, unit, and period are a conflict (STR-13); the same value set twice is not.

**A3. Computed indicators use measures written in code, not queries stored as data.** A measure is a Spring bean implementing `Pengukur` (`hitung(parameter, unit, periode)` → value and the references it counted), named in `indikator.pengukur`. A query stored as text would run arbitrary SQL written through a page. The first measures: `kegiatan_lengkap` (count of activities of given types held by the unit and its descendants in the period, complete by ACT-30), `kewajiban_tepat_waktu` (share of the occurrences of given obligations fulfilled on time, Module 7), `akreditasi_prodi` (a program's accreditation rank on the period's end, Module 6), `keputusan_berlaku` (count of decrees of a subject in force). New measures are a release; parameters are data.

**Aggregation (STR-23).** A unit's realization with rule `tidak_ada` is reported or computed for the unit itself. Otherwise it is computed from its child units on the period's end: sum; average weighted by `bobot_indikator`'s realization of each child; minimum. A child without realization makes the parent's value missing, and the missing child is listed; no partial aggregate is shown.

**A4. Computed values are live until a period is closed.** While a period is open, the value is computed on reading and opens to the rows counted. Closing a period of an indicator (by its maintainer now, by the RTM in Module 9) stores each unit's value as `capaian_indikator` with `asal = hitung_beku` and the references counted, so later corrections in other modules do not move a reported attainment.

## 4. Findings (STR-13, STR-15)

**Second tier: queries.** A set-returning function `temuan_rantai(versi_rencana_id)` and `temuan_unit(unit_id, tanggal)` return rows `(jenis, subjek, rujukan, pesan)`, one per finding of STR-13: `tanpa_induk`, `tanpa_turunan`, `turunan_basi`, `di_luar_periode`, `target_bentrok`, `target_tak_tercapai_agregasi`, `target_berlawanan_arah`, `indikator_tanpa_metode`, `capaian_kosong`, `capaian_di_bawah_target`, `butir_tanpa_kegiatan`, plus Module 5's `kegiatan_tanpa_dasar`. Never stored.

**Third tier: suspected findings, stored.** `dugaan_rantai`: `id`, `jenis` (`duplikat`, `kontradiksi`, `tidak_sesuai`, `kontribusi_kosong`, `teks_berbeda`), `subjek` (text references, two for a duplicate), `alasan`, `sumber` (`kemiripan`, `agen`, `orang`), `jejak_teks` (a hash of the subjects' texts when filed), `status` (`terbuka`, `diterima`, `ditolak`), `diputuskan_oleh`, `diputuskan_pada`, `catatan_putusan`, audit columns. A finding whose subjects' texts changed since it was judged (`jejak_teks` differs) is open again.

**A5. Similarity runs when a draft is checked, not continuously.** "Check this version" compares the draft's statements, contributions, and the indicators it cites with each other and with the statements of the level above, using `pg_trgm` similarity, and files `dugaan_rantai` rows with `sumber = kemiripan` for pairs above `tatakelola.strategi.ambang-kemiripan` (required, no default). The same check runs before a version is submitted for adoption.

**Adoption gate (STR-14).** A version with any second-tier finding or an open third-tier one is refused at submission: to the decree (when the decree carrying it goes to Tawqi) or to the parent head (A6). `arsip` versions skip the gate.

## 5. Adoption (STR-03, STR-05, R5)

**By decree.** The draft names its decree: `versi_rencana.keputusan_id`, set while the decree is a draft. Module 4 calls an `AkibatKeputusan` hook implemented here, so it does not depend on this module: before the decree is sent to Tawqi the adoption gate runs (section 4) and refuses the submission; on `SIGNED`, in the same transaction as the decree's enactment, the version becomes `berlaku` from the decree's effective date and the version it replaces becomes `digantikan` the day before. A draft whose decree is out for signature is not edited. A decree that also carries the plan's controlled-document revision records it through Module 4 as before. An archive or external decree with status `dicatat` adopts an `arsip` version when the current documents are recorded (STR-60), from its effective date and without the gate.

**A6. A unit's Renop is approved in one step, not through Module 1's change-set route.** The head of the unit submits; the head of the parent unit on that day (ORG-07d) approves or returns it with a note, recorded on `versi_rencana` and in the audit trail. The change-set route serves structural changes with several positions; a Renop has one approver fixed by R5. A unit without a head on the parent side is an error told to the administrator.

## 6. Plan lines and activities (STR-40 to STR-43)

`dasar_kegiatan.jenis` gains `renop`, with `pernyataan_id` (a plan line of a version in force on the activity's start). The plan line's page lists its activities and their completeness; `butir_tanpa_kegiatan` counts activities by start date within the plan's year.

## 7. Canonical text and documents that quote it (STR-30)

`/strategi/vmts` shows the VMTS in force on a date, printable through the print style sheet. `kutipan_pernyataan (rencana_id, kode, dokumen)`: a document that quotes a statement, by reference (`dokumen:<id>`, Module 3) or as text for documents held outside (a curriculum file, the website); a new version of the statement lists them for re-issue.

## 8. Agent API (STR-15, STR-16, STR-60)

Under `/api/v1/strategi`, with a person's token, guide `docs/api/strategi.md`:

| Endpoint | Who | Does |
|---|---|---|
| `GET /rencana`, `GET /versi/{id}` | Employees | Plans; one version with its statements, links, indicators, targets |
| `GET /indikator`, `GET /capaian` | Employees | Indicators on a date; realization by indicator, unit, period |
| `GET /temuan?versi=` | Employees | Second-tier findings and open third-tier ones |
| `POST /dugaan` | Maintainers of the plan, quality assurance | File a suspected finding (`sumber = agen`) |
| `POST /rencana`, `POST /versi/{id}/...` | Maintainers | Enter plans, statements, links, indicators, targets; with `arsip` for the current documents |
| `POST /capaian` | The indicator's person in charge | Report a realization with its evidence |

**A7. Who maintains what.** Institution plans and the institution's VMTS: the administrator of organization data and whoever carries `perencanaan` (R4). A program's VMTS and a unit's Renop: the head of the unit on that day. Indicators: the institution's maintainers. Re-confirming a link: the maintainers of the lower plan. Judging a suspected finding: the maintainers of the plan it concerns, and whoever carries quality assurance. The function `perencanaan` is added to Module 1's catalog by migration.

## Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.strategi.ambang-kemiripan` | Trigram similarity at or above which a pair is filed as a suspected duplicate (A5); required |

## Pages

| Path | Who | Does |
|---|---|---|
| `/strategi` | Employees | Plans by kind and unit, the version in force on a date, drafts |
| `/strategi/vmts` | Employees | Canonical VMTS on a date (STR-30) |
| `/strategi/versi/{id}` | Employees; maintainers edit drafts | Statements, links, indicators, targets; findings; check; submit |
| `/strategi/pernyataan/{id}` | Employees | Trace up and down (STR-51) |
| `/strategi/indikator`, `/strategi/indikator/{kode}` | Employees; maintainers edit | Definitions; targets and realization per unit and period |
| `/strategi/capaian` | Employees | Attainment report per period (STR-52) |
| `/strategi/temuan` | Employees; judges | Findings per plan and unit; confirm or dismiss suspected ones |

## Build notes

- Second-tier findings are Java queries in `KueriStrategi.temuan`, computed on reading per version; none is stored, and there is no SQL function. `target_tak_tercapai_agregasi` is named `target_agregasi`. The findings page lists them per version in force or in draft.
- `rencana` has no `dokumen_terkendali_id`: the controlled document is attached to the adopting decree (Module 4 `keputusan_dokumen`).
- A weighted average is rounded half up to one decimal.
- The similarity check files: indicators cited by the version whose names resemble another indicator's; statements of one kind in the version that resemble each other; a statement that resembles the higher statement it derives from; contributions of different statements that resemble each other (`kontribusi_kosong`). Each at or above the configured threshold.
- The gate (STR-14) is blocked by `tanpa_induk`, `turunan_basi`, `di_luar_periode`, `target_bentrok`, `target_agregasi`, `target_berlawanan_arah`, `indikator_tidak_ada`, `indikator_tanpa_metode`, an open suspected finding on the version, and a suspected finding the similarity check would file but nobody has run it for. Downward gaps (`tanpa_turunan`, `program_tanpa_butir`) and realization findings (`capaian_kosong`, `capaian_di_bawah_target`, `butir_tanpa_kegiatan`) are reported but do not block: lower plans are adopted after the higher ones, and realization comes after adoption.
- Exempt from `tanpa_induk`: the institution's vision, `nilai`, and `fase`.
- `target_bentrok` is reported on the lower plan only, against plans of a higher kind (RIP, then Renstra, then Renop) in force or in draft; `target_agregasi` is reported on the version that sets the parent's target, against the children's targets in force or in draft.
- `program_tanpa_butir` is checked for each year of the Renstra up to the current one, counting Renops in force or in draft.
- An aggregate takes part from child units with a target, a stored value, or a measure that applies; one missing child leaves the parent without a value and lists the child.
- A judged suspected finding stores an md5 of its subjects' texts. A dismissed one reads `terbuka` again when the hash on reading differs (TS-33); an accepted one stays accepted and is marked as changed (TS-35). An indicator subject resolves by its code to the version in force.
- A Renop approved by the parent's head is in force from the approval date, open-ended. A parent with no head on the day refuses the submission and tells the administrators once per unit and day (`masalah_strategi`).
- A realization is reported by the indicator's person in charge, the head of the unit reported, or the administrator. Evidence references are checked with Module 5's reference resolver; `versi` and `pernyataan` are added to its kinds.
- Activities cite a plan line through `dasar_kegiatan` (`jenis = renop`); the activity form lists the plan lines of Renops in force.
