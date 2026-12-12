# Module 10: Accreditation — design

Status: **written 12 Dec 2026**, on the requirements as reviewed and corrected (R1 to R5).

Package `id.ac.tazkia.tatakelola.akreditasi`; migration `V2026.12.12.2__akreditasi.sql`. The decisions of accreditors stay in Module 6 (`akreditasi`, `lembaga_akreditasi`).

## 1. Instruments (AKR-01 to AKR-04)

| Table | Columns |
|---|---|
| `instrumen` | `id`, `kode` (`LAM-INFOKOM-2.1-S1`), `lembaga`, `nama`, `versi`, `jenjang`, `skema`, `skor_maks` (the highest score of a key, 4), `sumber` (the document it was loaded from) |
| `kriteria_instrumen` | `instrumen_id`, `kode`, `nama`, `urutan` |
| `ambang_peringkat` | `instrumen_id`, `peringkat`, `batas_bawah`, `termasuk` (whether the bound itself qualifies: 2.1 says above 200) |
| `indikator_instrumen` | `id`, `instrumen_id`, `kriteria_kode`, `kode` (`2.a`), `teks`, `bobot` (nullable, R5), `kunci` (`pita`, `terpenuhi`, `rubrik`), `pita` (jsonb, for `pita`), `indikator_kode` (the Module 8 indicator that gives the figure, for `pita`) |
| `butir_instrumen` | `id`, `instrumen_id`, `nomor`, `indikator_id`, `sub_kriteria`, `bukti_diminta`, `lingkup` (`institusi`, `prodi`), `jenis_bukti` (`aplikasi`, `luar`), `pencari`, `parameter` |
| `butir_pernyataan` | `butir_id`, `rencana_id`, `pernyataan_kode`: the statement that answers the item (AKR-04), by code so that it survives a revision |

**C1. An instrument is loaded from a YAML file and is immutable.** Loading validates the whole file and refuses it with every fault named; nothing is half loaded. A correction is a new version. The file of the LAM's instrument stays in the institution's document repository; this public repository holds only the invented one.

**C2. Bands are data with explicit bounds**: `[{"skor": 4, "maks": 60}, {"skor": 3, "min": 61, "maks": 70}, ...]`, each bound with `min_termasuk` / `maks_termasuk` written out. Overlapping bands are refused at loading. A figure in no band has no score (R5).

**C3. Evidence searches are those of Module 9** (`PencariBukti`). An `aplikasi` item shows what its search finds, as suggestions; unlike an audit item, other records may be cited too, since the LAM's items are broad. A `luar` item has no search: the outside document is recorded as evidence of an activity (AKR-10) and cited from there, so no file is uploaded in this module.

## 2. Batches, rounds, evidence (AKR-10 to AKR-15, AKR-20 to AKR-22)

| Table | Columns |
|---|---|
| `gelombang` | `id`, `kode`, `instrumen_id`, `tinjauan` (daterange the searches read) |
| `periode_figur` | `gelombang_id`, `indikator_id`, `periode`: the Module 8 period of each banded indicator's figure; a ratio per academic year and research per calendar year meet in one batch |
| `pengajuan` | `id`, `gelombang_id`, `unit_id`, `akreditasi_id` (the decision, Module 6, null until it arrives) |
| `tahap_pengajuan` | `pengajuan_id`, `tahap` (`pendaftaran`, `penyerahan`, `asesmen_kecukupan`, `asesmen_lapangan`), `tanggal`, `kegiatan_id` (nullable) |
| `isian_butir` | `id`, `butir_id`, `gelombang_id`, `pengajuan_id` (null for an institution item), `absen_alasan`, `putusan` (`diterima`, `dikembalikan`), `putusan_oleh`, `putusan_pada`, `putusan_hash`, `catatan_kembali` |
| `bukti_butir` | `isian_id`, `rujukan`, `dikutip_oleh`, `dikutip_pada` |
| `skor_indikator` | `indikator_id`, `gelombang_id`, `pengajuan_id` (null when all its items are institution-wide: scored once for the batch), `skor`, `catatan`, `dinilai_oleh`, `dinilai_pada`: `terpenuhi` and `rubrik` keys only |
| `temuan_asesmen` | `id`, `pengajuan_id`, `tahap`, `kriteria_kode`, `uraian`, `tindak_lanjut_id` |

**C4. Institution-wide evidence belongs to the batch, program evidence to the round.** A citation on an institution item is entered once and read by every round of the batch (AKR-11). The alternative, one row per round, is today's double mapping.

**C5. Acceptance keeps a fingerprint; readiness is always computed.** At acceptance the application stores a hash (`putusan_hash`) over the item's references, each with its state and the hashes of its files. When an item is read the fingerprint is computed again; a difference means *to review*. Nothing in the other modules has to notify this one, so a decree revoked or an evidence file replaced anywhere is caught. States, first match wins:

| State | When |
|---|---|
| `absen` | A reason for structural absence is recorded and nothing is cited |
| `tanpa_bukti` | Nothing is cited |
| `belum_final` | A cited record is not final (below) |
| `diterima` | Accepted and the fingerprint is unchanged |
| `dikembalikan` | Returned with a note and nothing cited has changed since |
| `ditinjau` | Otherwise |

**C6. Which state of a record is final**, and its files:

| Reference | Final when | Files |
|---|---|---|
| `keputusan` | in force | the signed file |
| `kegiatan` | complete (ACT-30) | every final evidence of it |
| `bukti` | final | its file, or that of the number, decree, or letter it names |
| `naskah` | signed | the signed file |
| `nomor` | issued | its file |
| `dokumen` | has a revision | the current revision's file |
| `versi`, `pernyataan` | the version is in force | none: the index carries text and state |
| `temuan`, `tindak_lanjut` | closed | none |
| `audit` | approved | none |
| `prodi` | operating | none |
| `indikator:<kode>:<periode>` | the unit has a value for the period | none |

A new kind of reference without a rule here is an error, not *final*. Obligations (`kewajiban`), rounds, and assessment findings are not evidence and are refused. An archived audit of the past and a decree no longer in force are common in accreditation, which looks back three years: the state of a decree is read at the end of the batch's `tinjauan` if that has passed, otherwise today.

**C7. The score.** `pita`: the figure is `KueriStrategi.nilai(indikator, unit, periode)`; the score is the band holding it. `terpenuhi`: the reviewer records met (the highest score) or not met (1). `rubrik`: the reviewer records 1 to `skor_maks`. Total = Σ `bobot` × skor / `skor_maks`, only when every indicator has both; otherwise the report lists those without a weight and those without a score. The rank is the highest threshold reached. The page and the API name it *perkiraan*.

A stage's activity is registered by the user in Module 5 and named on the stage. A finding becomes a follow-up through `LayananKegiatan.catatTindakLanjutUntuk` on the stage's activity, `menjawab` = `temuan_asesmen:<id>`; a finding of a stage without an activity can be recorded and not followed up until one is named. The decision is named from Module 6 and must be of the round's unit and the instrument's accreditor.

## 3. Packages (AKR-30 to AKR-32)

| Table | Columns |
|---|---|
| `zona_rujukan` | `rujukan`, `zona` (`publik`, `terbatas`), `alasan`, `ditetapkan_oleh`, `ditetapkan_pada` |
| `paket` | `id`, `pengajuan_id`, `nomor`, `dibuat_oleh`, `dibuat_pada`, `indeks` (jsonb), `berkas_sha256` (the zip) |

**C8. Zones have no default.** An export is refused while a cited record with files has no zone, naming each. Whoever sets `publik` confirms that the document holds no diploma, identity card, or other personal data (UU 27/2022); the confirmation is in the audit trail. The application cannot read a scan's content, so this stays a person's statement.

**C9. An address is the record's kind and id**: `publik/keputusan-<id>.pdf`; an activity's evidence files are `publik/bukti-<id>.pdf`, with the id of the first version, so a replaced file keeps its address. A controlled document keeps one address across revisions. A file cited from both zones stays restricted. `indeks.json` holds criteria, items, state, references with title, state, address, and SHA-256. A file appears once in the zip however many items cite it. An export holds accepted items only; the index lists the others with their state. Two packages are compared by address and hash.

**C10. Only a reader of a record cites it.** A citation opens the record's files, on the item's page, to whoever judges or fills the item. Without this rule a decree meant for a few readers could be opened by citing it. Activity evidence is already read by quality assurance (Module 5).

**C11. A decision closes the evidence.** When a round has its decision, its citations, scores, and acceptances no longer change; institution-wide items close when every round of the batch is decided. Stages and findings stay open, so that an archive round is completed afterwards. What was submitted is the package: a cited record may still change later, and the item then shows that.

## 4. Rights

| Who | May |
|---|---|
| `penjaminan_mutu` of the institution, administrator | Load instruments, open batches and rounds, stages, findings; cite on any item; accept, return, record absence; score; set zones; export |
| Head of the round's program | Cite and withdraw evidence on the round's program items (AKR-15) |
| Employees | Read all pages; a cited file opens for the readers of its record and on the item's page for the two above (C10); a package is downloaded by the first only |

Agent API `/api/v1/akreditasi`, guide `docs/api/akreditasi.md`: every action of the pages except acceptance, scoring, and zones, which are a person's judgment; an agent may read them.

`Rujukan` gains `akreditasi` (a round, `/akreditasi/pengajuan/`) and `temuan_asesmen` (AKR-41).

## 5. Pages

| Path | Does |
|---|---|
| `/akreditasi` | Batches and rounds with readiness counts |
| `/akreditasi/instrumen`, `/akreditasi/instrumen/{id}` | Load an instrument; criteria, indicators, items; items no statement answers |
| `/akreditasi/gelombang/{id}` | Rounds; institution-wide items |
| `/akreditasi/pengajuan/{id}` | Readiness by criterion, estimated score, stages, findings, packages |
| `/akreditasi/isian/{id}` | One item: evidence, suggestions, acceptance. A citation is entered by pasting the address of the record's page |
| `/akreditasi/paket/{id}` | A package: contents, changes since the previous one, download |
