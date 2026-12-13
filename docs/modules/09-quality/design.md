# Module 9: Quality cycle — design

Status: **decided, 12 Dec 2026.** B1 (standards as a plan kind), B2 (Senat and Yayasan through the decree route), B5 (verification as a follow-up state), B6 (RTM inputs frozen) reviewed with the product owner and accepted. B3, B4, B7, B8 follow Module 8's precedents (A6 one-step approval, A3 searches in code, A7 rights, configured type codes).

Package `id.ac.tazkia.tatakelola.mutu`; migration `V2026.12.12.1__mutu.sql`.

## 1. Standards (QC-01 to QC-05, QC-60, QC-80)

**B1. The standards book is a plan of Module 8 with its own kind.** `rencana.jenis` gains `standar`; `jenis_pernyataan` gains `standar` (a standard, `A.6`) and `butir_standar` (a statement, `A.6.3`), the latter with a `induk_kode` naming its standard. Everything Module 8 does for plans then holds without new code: versions adopted as a whole (A1), stable codes, links upward with a contribution (`aturan_turunan` gains `butir_standar → misi | tujuan | sasaran`, at `lembaga` level), indicators cited through `indikator_rencana` (STR-20: one indicator record for a standard and an IKU), the findings of STR-13, the similarity check and suspected findings (A5), the adoption gate (STR-14), `arsip` versions for the book in force (QC-80), and the trace page. The alternative, separate standard tables, would duplicate all of it for the same shape of data.

Additions for standards only:

| Table / column | Purpose |
|---|---|
| `pernyataan.abcd` (jsonb: `audience`, `behavior`, `condition`, `degree`) | The ABCD parts where the source gives them (QC-01); optional |
| `pernyataan.kelompok` | For `standar`: `sn_dikti` or `melampaui` (QC-01) |
| `rujukan_standar (pernyataan_id, jenis, rujukan)` | Regulation or accreditation criterion a statement serves (`permen-39-2025:64`, `laminfokom:K1`) |
| `alasan_revisi (pernyataan_id, rujukan, catatan)` | What moved a changed statement in a draft version: `temuan:<id>`, `tindak_lanjut:<id>` (an RTM decision), `kegiatan:<id>` (a benchmarking), `pernyataan:<id>`, or a regulation (QC-60) |

New second-tier findings, added to `KueriStrategi.temuan` for `standar` versions: `butir_tanpa_indikator`, `standar_tanpa_butir_periksa` (in an audit year, QC-05), `indikator_tanpa_capaian_tahun`. They report and do not block adoption, as realization findings do (STR-14).

**B2. Senat and Yayasan before the Ketua's decree, through the existing decree route.** The decree that adopts a revision carries a change set (DEC-30), whose route (`rute_persetujuan`) for the item `tetapkan_revisi_dokumen` of the standards book is set with `pertimbangan` = the Senat's chair position: that step already requires the minutes as `rujukan` (ORG-25c). The Yayasan's approval is an external document recorded in the agenda (REG-30) or as an external decree (DEC-40), named on the draft version (`versi_rencana.persetujuan_yayasan`, a reference); the gate refuses a `standar` version without it. No new approval mechanism.

## 2. Audit (QC-20 to QC-31)

| Table | Columns |
|---|---|
| `audit_mutu` | `id`, `kode` (`AMI-2026`), `tahun_akademik`, `tujuan`, `tinjauan` (the period whose records the evidence searches read), `rencana_standar_id` (the standards book; a code is valid when any non-cancelled version holds it), `status` (`draf`, `diajukan`, `disetujui`), `catatan_kembali`, `disetujui_oleh`, `disetujui_pada`, `keputusan_tim_id` (the decree appointing the team, Module 4), `arsip` (QC-81) |
| `auditi` | `id`, `audit_id`, `unit_id`, `mulai`, `selesai`, `tempat`, `moda`, `kegiatan_id` (the AMI activity of Module 5, created at approval), `standar` (codes in scope), `laporan_final_pada` |
| `auditor_auditi` | `auditi_id`, `orang_id`, `peran` (`ketua`, `anggota`) |

**B3. One-step approval of the audit plan by the Ketua.** `penjaminan_mutu` submits; whoever exercises the Ketua position approves or returns with a note, as a unit's Renop (Module 8 A6). At approval the application checks QC-20 (a lead and at least one more auditor per auditee) and QC-21 (no auditor holds a position in, is a member of, or heads through the reporting line, the auditee on its dates) and refuses naming auditee and person; creates the AMI activity per auditee (type from configuration); and notifies the auditee's head, refusing dates fewer than 7 days ahead (QC-22).

### Checklist and self-assessment

| Table | Columns |
|---|---|
| `butir_periksa` | `id`, `audit_id`, `kode`, `pernyataan_kode` (the standard statement), `pertanyaan`, `jenis_bukti` (`aplikasi`, `unggah`), for `aplikasi`: `pencari` and `parameter` (jsonb), for `unggah`: `uraian_bukti` |
| `jawaban_periksa` | `butir_id`, `auditi_id`, `terpenuhi` (boolean), `catatan`, `bukti` (text[] of references, `aplikasi` only), `berkas_sha256` (`unggah` only), `dijawab_oleh`, `dijawab_pada`, `diliput` (auditor marks for the visit), `hasil` (`melampaui`, `mencapai`, `belum_mencapai`, `menyimpang`), `dinilai_oleh` |

**B4. Evidence searches are code, parameters are data**, as Module 8's measures (A3). A `PencariBukti` bean (`cari(parameter, unit, periode)` → matching references) is named on the item. First searches: `kegiatan_lengkap` (activities of given types by the unit in the period, complete by ACT-30), `keputusan_berlaku` (decrees of a subject in force), `dokumen_revisi_terkini` (a controlled document's current revision), `capaian_indikator` (realization of an indicator for the unit and period), `tindak_lanjut_audit_lalu_selesai` (follow-ups of the previous audit of the unit closed). The auditee picks from what the search returns; a reference not returned is refused. An `aplikasi` item with no `bukti` is refused a file by a check constraint (QC-24).

### Findings and follow-ups

| Table | Columns |
|---|---|
| `temuan_audit` | `id`, `auditi_id`, `kode` (`2026-AMI-SI-01`, allocated per auditee), `pernyataan_kode`, `kategori` (`kts_mayor`, `kts_minor`, `observasi`, `praktik_baik`), `kondisi`, `akar_penyebab`, `akibat`, `rekomendasi`, `bukti` (text[]), `status_konfirmasi` (`diusulkan`, `diterima`, `disanggah`, `diputuskan`), `alasan_sanggah`, `putusan_sanggah`, `tindak_lanjut_id` |
| `kebijakan_temuan` | `kategori`, `batas_hari`, `berlaku` (daterange; ADR-0005); seeded mayor 30, minor 90, observasi 180 |
| `batas_temuan_standar` | `rencana_id`, `pernyataan_kode` (a standard or statement), `kategori`, `batas_hari`, `berlaku` (K3L D.9.5) |

A check constraint per category enforces QC-26's required fields.

**B5. The RTL creates the follow-up; verification is a state of the follow-up.** A finding is recorded without a follow-up. The auditee's RTL (action, due date) creates the `tindak_lanjut` of the AMI activity (ACT-42), owned by the auditee's head position, its due date refused beyond the category's maximum counted from `laporan_final_pada` (QC-28). Root cause stays on the finding. `tindak_lanjut.status` gains `menunggu_verifikasi`: closing a follow-up linked to a KTS finding moves it there; the verifier's accept makes it `selesai`, a return makes it `terbuka` again with the reason, both in `riwayat_tindak_lanjut` (aksi gains `ajukan_tutup`, `terima`, `kembalikan`). Every report of Modules 5, 8 and this one counts `menunggu_verifikasi` as open. Other follow-ups are unchanged (ACT-43).

The consolidated report (QC-30) is a query over `auditi`, `jawaban_periksa`, `temuan_audit`; nothing is stored.

## 3. Monitoring and surveys (QC-10, QC-11, QC-40 to QC-42)

| Table | Columns |
|---|---|
| `penilaian_monev` | `indikator_kode`, `unit_id`, `periode`, `menyimpang` (boolean, with `alasan`), `analisis`, `tindak_lanjut_id`, `kegiatan_id` (the monev activity) |
| `survei` | `kegiatan_id`, `kelompok` (`mahasiswa`, `dosen`, `tendik`, `alumni`, `pengguna`, `mitra`), `periode`, `populasi`, `responden` |
| `kebijakan_survei` | `kelompok`, `tingkat_minimum` (percent), `berlaku`; seeded from the satisfaction standard's minimums (60, 90, 90, 20, 30, 50) |

The outcome *melampaui / mencapai / belum mencapai* is computed from Module 8's target and realization; a monev activity cannot be final (its report evidence marked final) while a row of its period below target or judged *menyimpang* has no analysis and follow-up (QC-10). Survey indexes are realizations reported against indicators the LPM defines (`IND-KEPUASAN-MHS-SARPRAS`), with the survey activity as evidence (QC-41).

## 4. RTM (QC-50 to QC-52)

**B6. RTM inputs are frozen as a stored snapshot when the meeting is held.** `masukan_rtm (kegiatan_id, bagian, isi jsonb, dibekukan_pada)`: one row per input of QC-50, written when the RTM's start date is reached or by the LPM's "freeze" action, whichever first; the page shows live values before, the snapshot after. Freezing also closes the review period's computed indicators (Module 8 A4), so the attainment the RTM read stays as read. A live view only would let a later correction change what the minutes discussed.

Decisions are follow-ups of the RTM activity (ACT-40) with `tindak_lanjut.menjawab` (a reference: `temuan:<id>`, `indikator:<kode>`, `tindak_lanjut:<id>`). `putusan_rtm_temuan (kegiatan_id, temuan_id, putusan: terima_rtl | perpanjang | eskalasi, tenggat_baru, catatan)`; an extension beyond the category's maximum is allowed only here, with the RTM as its basis.

## 5. Cycle report and API (QC-70 to QC-72)

`/mutu/siklus?tahun=` assembles per PPEPP stage the records of QC-70; a stage without a record is listed as missing. Agent API under `/api/v1/mutu`, guide `docs/api/mutu.md`: `GET` standards (through `/api/v1/strategi`), audits, checklists, answers, findings, RTM inputs and decisions, cycle report; `POST` for recording past cycles (QC-81): audits, auditees, findings, RTLs, RTMs, surveys, each with `arsip` so the 7-day notice and the 14-day RTL rule are not applied to history.

## 6. Rights

**B7. Rights.**

| Who | May |
|---|---|
| `penjaminan_mutu` (ORG-09d), administrator | Maintain the standards book drafts, checklists, audit plans, surveys, monev judgments, RTM inputs; verify a closure when the lead auditor has left; decide a disputed finding |
| The Ketua (whoever exercises the position) | Approve the audit plan |
| Auditors of an auditee | Read its answers before the report; mark items; record outcomes and findings; verify closures (lead) |
| Head of an auditee | Answer the checklist; accept or dispute findings; enter RTLs; close follow-ups |
| Employees | Read standards, audit plans, counts, the cycle report (QC-71); who reads the rest is in Module 13, design section 8 |

## 7. Configuration

**B8. Activity types are named in configuration, with no default.**

| Setting | Meaning |
|---|---|
| `tatakelola.mutu.jenis-kegiatan.ami` | Activity type of an auditee's audit |
| `tatakelola.mutu.jenis-kegiatan.rtm` | Activity type of an RTM |
| `tatakelola.mutu.jenis-kegiatan.monev` | Activity type of a monitoring report |
| `tatakelola.mutu.jenis-kegiatan.survei` | Activity type of a satisfaction survey |
| `tatakelola.mutu.jenis-kegiatan.benchmarking` | Activity type of a benchmarking (QC-61) |
| `tatakelola.mutu.hari-rtl` | Working days for the RTL after the report (14, SOP/TAZ/009) |
| `tatakelola.mutu.hari-pemberitahuan` | Days of notice before a visit (7) |

A missing setting stops the application at start, naming it. Activity types are data entered after start (Module 5), so a type code not in `jenis_kegiatan` is refused when an activity of it is registered (rule `jenis_kegiatan_mutu_tidak_ada`, naming the setting), not at start. `tatakelola.mutu.jadwal-periksa` sets the daily check: a finding with no RTL after `hari-rtl` working days is notified once to the auditee's head and quality assurance, and an RTM whose start date is reached has its inputs frozen.

## Pages

| Path | Who | Does |
|---|---|---|
| `/strategi/...` with `jenis = standar` | As Module 8 | Standards book versions, statements, links, indicators, findings, trace |
| `/mutu/audit`, `/mutu/audit/{id}` | Employees; LPM edits | Audit plans, team, auditees; submit; approve (Ketua) |
| `/mutu/auditi/{id}` | Auditee, auditors, LPM; employees after final | Checklist answers, outcomes, findings, report |
| `/mutu/temuan` | Employees | Findings by audit, unit, category, status; RTL and verification |
| `/mutu/monev` | Employees; LPM judges | Outcomes per indicator, unit, period; analysis and follow-ups |
| `/mutu/rtm/{kegiatan}` | Employees; LPM freezes | Inputs (live or frozen), decisions, decisions on findings |
| `/mutu/siklus` | Employees | Cycle report per academic year |
