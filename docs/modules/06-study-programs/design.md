# Module 6: Study programs — design

Status: **draft, 11 Dec 2026**, for review. Decisions marked A*n* are open to the reviewer; the rest follows from the reviewed requirements and from Modules 1 to 5.

## 1. The program (PRG-01 to PRG-04)

| Table | Columns |
|---|---|
| `program_studi` | `id`, `jenjang` (`D3`, `S1`, `S2`, `S3`, `profesi`), `asal` (`usulan`, `terpasang`, `pindahan`), `unit_id` (null until the permit takes effect; unique), `rencana_induk` (planned parent by name, until it exists), `kegiatan_usulan_id` (the dossier activity, Module 5; null for `terpasang`), `diputuskan` and `dasar_keputusan` (the decision to submit: date, and a text reference to its decree or minutes), `kode_pddikti` (unique, null until assigned), audit columns |
| `nama_program` | `program_id`, `nama`, `gelar` (degree title as abbreviated, e.g. *S.Kom.*), `rumpun` (scientific cluster), `berlaku` (daterange), `keputusan_id` (the decree that set it; null for the name as proposed), audit columns; no overlap per program |

**A1. The stage is computed, not stored**, as an activity's status is (Module 5, A1). `tahap_prodi(program, tanggal)` gives:

| Stage | When |
|---|---|
| `usulan` | No submission yet |
| `diajukan` | A submission without outcome |
| `ditolak` | The latest submission refused, no later one |
| `beroperasi` | `unit_id` set and the unit exists on that date; no closure in effect |
| `penutupan` | A closure decree in effect, the unit still exists |
| `ditutup` | The unit dissolved |

A stored stage would need every writer to keep it in step with submissions, permit, unit, and closure; the function reads them.

**A2. A program becomes a unit through Module 1, not here.** When the permit takes effect, the administrator enacts a change set that founds a unit of type `prodi` under its parent, with the permit decree as basis (Module 1, ORG-21; a decree recorded in Module 4). This module then links the program to that unit. A deferred check refuses a link to a unit that is not of type `prodi`, or whose founding date differs from the permit's effective date. The program keeps its own record before and after the unit: the proposal exists before any unit, and the record outlives the unit's dissolution.

Names before the permit live in `nama_program`. From the permit on, the unit's name (Module 1, `unit_nama`) is the program's name. A rename is a Module 1 change set with its decree, and `nama_program` gains a row for the degree title and cluster, which Module 1 does not hold.

## 2. Proposal and dossier (PRG-10 to PRG-13; R2, R4)

The dossier is a Module 5 activity of type `usulan_prodi`, created with the program record:

- **Holding unit:** the planned parent unit, or the institution unit when the parent does not exist yet (a faculty of the future university). The planned parent, by name, is kept in `program_studi.rencana_induk` until it exists.
- **Participants:** the proposal team.
- **Artefact list:** the portal form's required documents, as artefact kinds maintained in Module 5 (ACT-10), for example `siaga_studi_kelayakan`, `siaga_kurikulum_1_1` to `siaga_kurikulum_1_5`, `siaga_pernyataan_dosen`. The starting list is installation data (Module 5, ACT-12), not a migration.
- **Evidence:** documents attached as evidence, with state, hash, and supersession (ACT-20 to ACT-23); revision answers attach to the same activity.

**A3. Readers of the dossier: an extra reader unit on the activity.** R4 adds LPM to the readers of a dossier. The holding unit's officials and the participants already read evidence (Module 5, `boleh_baca_bukti`), and so does the administrator. Module 5 gains `pembaca_kegiatan (kegiatan_id, unit_id)`: the officials of each listed unit, and of the units below it, read the activity's evidence. This module sets LPM's unit there for every dossier. The alternative is a rule on the activity type in `boleh_baca_bukti` naming LPM, which would make Module 5 depend on this module's meaning of LPM.

The decision to submit is `program_studi.diputuskan` with `dasar_keputusan` (a text reference, Module 5 A7).

**Curriculum (PRG-12).** `kurikulum_rujukan (program_id, jalur, tag, dicatat_pada)`: the path of the spec in the document repository and the tag or commit the submitted PDFs were built from. One row per submission or revision; nothing is copied.

**Proposed lecturers (PRG-13).** `dosen_usulan (program_id, orang_id, peran, keterangan)`, persons of Module 1. Their personal documents are not uploaded (R4); `keterangan` records what was submitted for them.

## 3. Submission and revisions (PRG-20 to PRG-22)

| Table | Columns |
|---|---|
| `pengajuan_prodi` | `id`, `program_id`, `portal` (`siaga`), `id_portal` (the `bp` id), `diajukan` (date), `hasil` (null, `izin`, `ditolak`), `keputusan_izin_id` (external decree, Module 4), `naskah_masuk_tolak_id` (the refusal letter, Module 3 agenda), audit columns; unique (`portal`, `id_portal`) |
| `revisi_pengajuan` | `id`, `pengajuan_id`, `diterima` (date), `permintaan` (text), `tenggat` (date), `dijawab` (date), `jawaban` (text), audit columns |

A revision answered is also a set of evidence on the dossier activity (`menggantikan` the earlier versions); `revisi_pengajuan` records the request and that it was answered, and points to no file.

**A4. The outcome is a recorded document, not a status set by hand.** `hasil = 'izin'` requires `keputusan_izin_id`, and `hasil = 'ditolak'` requires `naskah_masuk_tolak_id` (check constraints), so the stage `beroperasi` or `ditolak` always has its document.

## 4. Accreditation (PRG-31 to PRG-34; R3, R6)

| Table | Columns |
|---|---|
| `lembaga_akreditasi` | `kode` (`lam_infokom`, `ban_pt`, ...), `nama`, `berlaku`; a closed list with history (Module 5, ACT-10 rules) |
| `akreditasi` | `id`, `unit_id` (the program's unit, or the institution unit, R6), `lembaga`, `nomor`, `peringkat` (text as printed: *Baik*, *Baik Sekali*, *Unggul*, *Terakreditasi*, *Akreditasi Minimum*), `berlaku` (daterange), `keputusan_id` (external decree, Module 4), `menggantikan_id` (the decision it replaces, unique), audit columns |
| `penanggung_akreditasi` | `program_id`, `lembaga`, `berlaku`: which accreditor is responsible for a program over time (PRG-33) |
| `pengingat_akreditasi` | `akreditasi_id`, `bulan` (18, 12, 6), `dikirim_pada`; unique (`akreditasi_id`, `bulan`) |

**A5. Accreditation belongs to the unit, not the program record.** The institution has a unit and no program record, and R6 puts its accreditation here; a program's accreditation exists only once it operates, which is when it has a unit. `akreditasi_pada(unit, tanggal)` gives the decision in force that day: the latest by start date whose period contains the date and which no later decision replaces.

**Reminders (PRG-32).** A daily check, like Module 5's (`PemeriksaKegiatan`), sends each lead time once. The recipients are the person exercising the head position of the accredited unit (Module 1, ORG-07d) and the person exercising the head position of the quality assurance unit. For a program that is the program's head; for the institution, the head of the institution. A unit without a head is reported to the administrator and logged as an error, as in Module 5. An accreditation past its end with no newer decision is reported to the administrator, once.

## 5. Transfer and closure (PRG-35, PRG-40, PRG-41)

| Table | Columns |
|---|---|
| `pindahan_prodi` | `program_id`, `pt_asal`, `izin_asal` (text as printed), `akreditasi_asal` (text), `jumlah_mahasiswa`, `keputusan_id` (the transfer decree) |
| `penutupan_prodi` | `program_id`, `keputusan_id` (the closure decree), `berhenti_menerima` (date), `rencana` (text: transfer arrangements), `perkiraan_selesai` (date) |
| `sisa_mahasiswa` | `program_id`, `tanggal`, `jumlah`, `sumber` (`manual` until SIAKAD provides it) |

The unit is dissolved by a Module 1 change set (`BubarkanUnit`) when `sisa_mahasiswa` reaches zero. A check refuses that change set while the latest count is above zero, as a Module 1 consequence (ORG-24) supplied by this module through the `DampakPerubahan` interface, extended to refuse.

## 6. Rights (R1, R4)

| Action | Who |
|---|---|
| Program record, submission, outcome, accreditation, closure | Administrator of organization data |
| Dossier documents | Recorders of the dossier activity (Module 5, R2), which includes the proposal team when granted, and the administrator |
| Read the list of programs and their state | Every employee |
| Read dossier evidence | Module 5 readers plus `pembaca_kegiatan` (A3) |

## 7. References and reports (PRG-50 to PRG-53)

`KueriProdi` gives the list on a date, a program's record (names, stage, unit, head, submissions with revisions, accreditation history, accreditor, closure), and `status("prodi:<id>")` for references (Module 5, A7). The report (PRG-51) lists, for a date range: accreditations ending, revision requests open or past deadline, proposals without a decision, and programs in teach-out.

## 8. The archive (PRG-60)

Entered through the agent API (Module 5, section 12), with endpoints added for this module under `/api/v1/prodi`: register a program, add a name period, add a submission and its revisions, record an outcome, link a unit, record an accreditation decision. Decrees, incoming letters, and dossier files go through the existing endpoints first; this module's endpoints refer to them by id.

The entries, for reference in the test scenarios:

| Program | Archive |
|---|---|
| SI, TI | `terpasang`; permit 72/D/O/2003; change of name and location 933/E/O/2023; minimum accreditation 090 and 078/SK/LAM-INFOKOM/Ak.Min/2024, replaced by 296 and 286/SK/LAM-INFOKOM/Ak.S/S/VI/2026 (*Baik*, until 31 Dec 2027) |
| Institution | BAN-PT 1034/SK/BAN-PT/Ak.P/PT/V/2024, 46/SK/BAN-PT/Ak-TMSP/PT/II/2025, 184/SK/BAN-PT/AK.S/2.0/PT/IV/2026 (certificate until 14 April 2027) |
| AI, Bisnis Digital, DKV | `usulan`, submitted through SIAGA (`bp` 38262, 16708, 16706) with their dossiers |
| Film dan Televisi, Manajemen Bisnis Syariah | `usulan`, not submitted |

## Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.prodi.unit-penjaminan-mutu` | Code of the quality assurance unit (LPM): reader of dossiers (A3), recipient of reminders |
| `tatakelola.prodi.pengingat-bulan` | Lead times of accreditation reminders: `18,12,6` (R3) |
| `tatakelola.prodi.jadwal-periksa` | Cron of the daily check; `-` off |

All required, no defaults.

## Pages

| Path | Who | Does |
|---|---|---|
| `/prodi` | Employees | Programs on a date: stage, unit, head, accreditor, accreditation and its end |
| `/prodi/{id}` | Employees; dossier for its readers | Record: names, stage, submissions and revisions, accreditation history, closure; link to the dossier activity |
| `/prodi/baru`, `/prodi/{id}/ubah` | Administrator | Register a program, edit before submission |
| `/prodi/{id}/pengajuan`, `/prodi/pengajuan/{id}` | Administrator | Submission, revision requests and answers, outcome |
| `/prodi/{id}/akreditasi`, `/akreditasi-institusi` | Administrator | Accreditation decisions of a program, of the institution |
| `/prodi/{id}/penutupan` | Administrator | Closure, teach-out, remaining students |
| `/prodi/laporan` | Administrator, LPM | PRG-51 |
