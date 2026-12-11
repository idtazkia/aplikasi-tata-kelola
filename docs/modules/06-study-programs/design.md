# Module 6: Study programs — design

Status: **decided, 11 Dec 2026.** A1 to A5 reviewed with the product owner: the stage stored as dated changes with their documents (A1), the unit founded on the permit's effective date (A2), dossier readers through the quality assurance function of Module 1 (A3), outcomes as stage changes (A4), accreditation on the unit (A5).

## 1. The program (PRG-01 to PRG-04)

| Table | Columns |
|---|---|
| `program_studi` | `id`, `jenjang` (`D3`, `S1`, `S2`, `S3`, `profesi`), `asal` (`usulan`, `terpasang`, `pindahan`), `unit_id` (null until the permit takes effect; unique), `rencana_induk` (planned parent by name, until it exists), `kegiatan_usulan_id` (the dossier activity, Module 5; null for `terpasang`), `diputuskan` and `dasar_keputusan` (the decision to submit: date, and a text reference to its decree or minutes), `kode_pddikti` (unique, null until assigned), audit columns |
| `nama_program` | `program_id`, `nama`, `gelar` (degree title as abbreviated, e.g. *S.Kom.*), `rumpun` (scientific cluster), `berlaku` (daterange), `keputusan_id` (the decree that set it; null for the name as proposed), audit columns; no overlap per program |

**A1. The stage is stored as dated changes, each with its document** (decided in review, 11 Dec 2026). `tahap_program` holds one row per change, appended, never edited:

| Column | Meaning |
|---|---|
| `program_id`, `tahap` | `usulan`, `diajukan`, `ditolak`, `beroperasi`, `penutupan`, `ditutup` |
| `mulai` | The date the stage starts: the permit's or closure decree's effective date, the submission date, the date the refusal was received |
| `keputusan_id`, `naskah_masuk_id`, `pengajuan_id` | The document the change rests on, exactly one per change except `usulan` (check): a decree (permit, closure, transfer) of Module 4, an incoming letter (refusal) of Module 3, or the submission of this module. `usulan` is the record being opened and rests on nothing yet; its dossier is the activity (section 2) |
| `catatan`, audit columns | |

The stage on a date is the latest row with `mulai` on or before that date (`tahap_pada(program, tanggal)`), so a permit recorded today with a later effective date counts from that date without a nightly job, and the list of programs on a past date (PRG-50) reads the same rows. The program's page shows the rows as its timeline: stage, date, document.

Checks in the database (ADR-0003):

| Rule | Refuses |
|---|---|
| Order | A change that does not follow the last: `usulan` then `diajukan`; then `beroperasi` or `ditolak`; `ditolak` back to `diajukan` with a new submission; `beroperasi` then `penutupan` then `ditutup`. A transferred program starts at `beroperasi` with its transfer decree; a program operating at installation (SI, TI) starts at `beroperasi` with its permit (72/D/O/2003) |
| Document per stage | `diajukan` without a submission; `ditolak` without a letter; `beroperasi`, `penutupan` without a decree |
| Unit | `beroperasi` unless the program's unit exists from `mulai` (deferred, so the unit's change set and the stage change can be enacted together); `ditutup` unless the unit is dissolved by `mulai` |
| Dates | A change dated before the previous one |

Only this module writes stage changes, always with the document; Module 1 never does. Its change sets found and dissolve the unit, and the unit rule above keeps the two in step.

**A2. A program becomes a unit through Module 1, not here** (decided in review, 11 Dec 2026: a consequence of the architecture decision of 10 Dec 2026 and of Module 1 being the only writer of the organization tree; the unit is founded on the permit's effective date, the only written and legal date; no shortcut that drafts the change set, since opening and closing a program is deliberate and rare). When the permit takes effect, the administrator enacts a change set that founds a unit of type `prodi` under its parent, with the permit decree as basis (Module 1, ORG-21; a decree recorded in Module 4). This module then links the program to that unit. A deferred check refuses a link to a unit that is not of type `prodi`, or whose founding date differs from the permit's effective date. The program keeps its own record before and after the unit: the proposal exists before any unit, and the record outlives the unit's dissolution.

Names before the permit live in `nama_program`. From the permit on, the unit's name (Module 1, `unit_nama`) is the program's name. A rename is a Module 1 change set with its decree, and `nama_program` gains a row for the degree title and cluster, which Module 1 does not hold.

## 2. Proposal and dossier (PRG-10 to PRG-13; R2, R4)

The dossier is a Module 5 activity of type `usulan_prodi`, created with the program record:

- **Holding unit:** the planned parent unit, or the institution unit when the parent does not exist yet (a faculty of the future university). The planned parent, by name, is kept in `program_studi.rencana_induk` until it exists.
- **Participants:** the proposal team.
- **Artefact list:** the portal form's required documents, as artefact kinds maintained in Module 5 (ACT-10), for example `siaga_studi_kelayakan`, `siaga_kurikulum_1_1` to `siaga_kurikulum_1_5`, `siaga_pernyataan_dosen`. The starting list is installation data (Module 5, ACT-12), not a migration.
- **Evidence:** documents attached as evidence, with state, hash, and supersession (ACT-20 to ACT-23); revision answers attach to the same activity.

**A3. Readers of the dossier: whoever carries quality assurance for the program** (decided in review, 11 Dec 2026). R4 adds the quality assurance function to the readers of a dossier. Its form is the institution's choice: a dedicated unit, the structural officials, an ad-hoc team, or a combination (PP 4/2014 Pasal 28 and 29, Permendikbud 139/2014, SPMI guideline 2026). So it is not named as a unit here. Module 1 gains bodies and functions (ORG-09a to ORG-09f), and Module 5's evidence readers (`boleh_baca_bukti`) gain one rule: the persons who carry `penjaminan_mutu` for the activity's holding unit on the date (ORG-09e). There is no per-activity reader list and no configured unit.

The decision to submit is `program_studi.diputuskan` with `dasar_keputusan` (a text reference, Module 5 A7).

**Curriculum (PRG-12).** `kurikulum_rujukan (program_id, jalur, tag, dicatat_pada)`: the path of the spec in the document repository and the tag or commit the submitted PDFs were built from. One row per submission or revision; nothing is copied.

**Proposed lecturers (PRG-13).** `dosen_usulan (program_id, orang_id, peran, keterangan)`, persons of Module 1. Their personal documents are not uploaded (R4); `keterangan` records what was submitted for them.

## 3. Submission and revisions (PRG-20 to PRG-22)

| Table | Columns |
|---|---|
| `pengajuan_prodi` | `id`, `program_id`, `portal` (`siaga`), `id_portal` (the `bp` id), `diajukan` (date), audit columns; unique (`portal`, `id_portal`). The outcome is a stage change (A1), not a column here |
| `revisi_pengajuan` | `id`, `pengajuan_id`, `diterima` (date), `permintaan` (text), `tenggat` (date), `dijawab` (date), `jawaban` (text), audit columns |

A revision answered is also a set of evidence on the dossier activity (`menggantikan` the earlier versions); `revisi_pengajuan` records the request and that it was answered, and points to no file.

**A4. The outcome is a stage change carrying its document.** The permit is recorded as `beroperasi` with the permit decree, a refusal as `ditolak` with the refusal letter (A1). A submission has no outcome column of its own, so the outcome lives in one place.

## 4. Accreditation (PRG-31 to PRG-34; R3, R6)

| Table | Columns |
|---|---|
| `lembaga_akreditasi` | `kode` (`lam_infokom`, `ban_pt`, ...), `nama`, `berlaku`; a closed list with history (Module 5, ACT-10 rules) |
| `akreditasi` | `id`, `unit_id` (the program's unit, or the institution unit, R6), `lembaga`, `nomor`, `peringkat` (text as printed: *Baik*, *Baik Sekali*, *Unggul*, *Terakreditasi*, *Akreditasi Minimum*), `berlaku` (daterange), `keputusan_id` (external decree, Module 4), `menggantikan_id` (the decision it replaces, unique), audit columns |
| `penanggung_akreditasi` | `program_id`, `lembaga`, `berlaku`: which accreditor is responsible for a program over time (PRG-33) |
| `pengingat_akreditasi` | `akreditasi_id`, `bulan` (18, 12, 6), `dikirim_pada`; unique (`akreditasi_id`, `bulan`) |

**A5. Accreditation belongs to the unit, not the program record** (decided in review, 11 Dec 2026, with replacement recorded explicitly as the decrees state it, and the rank kept as printed text since accreditors rename their ranks). The institution has a unit and no program record, and R6 puts its accreditation here; a program's accreditation exists only once it operates, which is when it has a unit. `akreditasi_pada(unit, tanggal)` gives the decision in force that day: the latest by start date whose period contains the date and which no later decision replaces.

**Reminders (PRG-32).** A daily check, like Module 5's (`PemeriksaKegiatan`), sends each lead time once. The recipients are the person exercising the head position of the accredited unit (Module 1, ORG-07d) and the persons carrying `penjaminan_mutu` for that unit (ORG-09e). For a program that is the program's head; for the institution, the head of the institution. A unit without a head is reported to the administrator and logged as an error, as in Module 5. An accreditation past its end with no newer decision is reported to the administrator, once.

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
| Read dossier evidence | Module 5 readers, which include the persons carrying quality assurance (A3) |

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
| `/prodi/laporan` | Administrator, whoever carries quality assurance | PRG-51 |
