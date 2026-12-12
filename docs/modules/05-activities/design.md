# Module 5: Activities and evidence — design

Status: **decided, 11 Dec 2026**, from the reviewed requirements (`requirements.md`, `review.md`). Choices the requirements left open are marked **A1** to **A7**: A1, A2, A5, A6, A7 accepted and A4 decided otherwise (reviews R7, R8), A3 withdrawn (R6).

Package `id.ac.tazkia.tatakelola.kegiatan`; migration `V2026.12.11.3__kegiatan.sql` and a second one for the shared signing pipeline (section 6).

## 1. Types and artefact kinds (ACT-10 to ACT-12)

| Table | Columns |
|---|---|
| `jenis_artefak` | `kode` (primary key, `^[a-z_]+$`), `nama`, `berkas` (`dokumen`, `foto`, `rekaman`), `naskah` (null, or the Typst template it is issued from: `undangan`, `surat_tugas`, `berita_acara`, `notulen`), `jenis_naskah` and `subjenis` (Register codes when it is numbered: `S`/`undangan`, `ST`, `BA`; null for notulen), `internal_bawaan` (ACT-70 default), `berlaku` |
| `jenis_kegiatan` | `kode`, `nama`, `hari_lengkap` (ACT-11), `butuh_tindak_lanjut` (ACT-50), `berlaku` |
| `artefak_jenis_kegiatan` | `jenis_kegiatan`, `jenis_artefak`, `wajib`, `berlaku`; no overlap per pair |

Codes are primary keys, so a retired code is never reused (the Register's rule). The ACT-12 starting content is seed data of the installation repository, not a migration: an installation with other activity types starts from its own list.

**The list an activity was registered with (ACT-11)** is copied into `artefak_kegiatan (kegiatan_id, jenis_artefak, wajib)` at registration. Reading it back from `artefak_jenis_kegiatan` at the registration date would give the same answer until someone corrects a period; a copy cannot drift. The recorder may add an optional artefact to one activity; required rows are fixed.

## 2. The activity (ACT-01 to ACT-05)

`kegiatan`: `id`, `unit_id`, `jenis`, `judul`, `mulai`, `selesai` (`selesai >= mulai`), `tempat`, `moda` (`luring`, `daring`, `hibrida`), `uraian`, `penanggung_jawab` (`orang_id`), `didaftarkan_pada`, `alasan_terlambat` (required when `didaftarkan_pada::date > mulai`, check constraint), `dibatalkan_pada`, `alasan_batal`, `asal` (`dicatat`, `arsip`), and the audit columns.

**A1. Status is computed, not stored.** Only cancellation is stored. `direncanakan` and `terlaksana` follow from `mulai` and today; a stored status would need a job to flip it at midnight and could disagree with the dates. A SQL function `status_kegiatan(kegiatan, tanggal)` gives `batal`, `direncanakan`, `terlaksana`; `kelengkapan_kegiatan(kegiatan)` gives `lengkap`, `belum_lengkap`, `terlambat` (ACT-30, ACT-31).

**Corrections (ACT-05).** While `direncanakan`, the columns change freely, with the author of the last change recorded. Afterwards `unit_id`, `jenis`, `mulai`, `selesai` change only through `LayananKegiatan.koreksi(id, perubahan, alasan)`, which writes `koreksi_kegiatan (kegiatan_id, kolom, lama, baru, alasan)` in the same transaction; `ubah` refuses an activity that has started. A change of `jenis` keeps the copied artefact list; it is a correction of a label, and evidence already attached must not lose its slot.

**Participants (R3).** `peserta_kegiatan (kegiatan_id, orang_id)`, internal persons only. External participants appear in the attendance list file, not as rows: they have no account and would only add personal data.

**Sources (ACT-02).** `dasar_kegiatan (kegiatan_id, jenis, ...)` with `jenis` in `eksternal`, and later `renop` (Module 8) and `kewajiban` (Module 7), which add their own nullable foreign key and widen the check. An external source has `jenis_luar` (`hibah`, `regulasi`, `undangan`, `permintaan_mitra`, `asesmen_eksternal`), `keterangan`, and optionally `agenda_id` (REG-30) or `keputusan_id`.

## 3. Who records (R2)

**A2. A recorder grant per unit.** `perekam_unit (orang_id, unit_id, diberikan_pada, diberikan_oleh, alasan_beri, dicabut_pada, dicabut_oleh, alasan_cabut)`, the same shape as `peran_orang`; granted by the system administrator. `peran_orang` is not widened: its roles are institution-wide, and a recorder grant without a unit would let a tendik of one unit write another's records.

`boleh_catat_kegiatan(unit, orang, tanggal)` is true for:

- the administrator of organization data;
- whoever exercises (`jabatan_berwenang`) a position of the unit or of an ancestor unit (`jalur_unit`) on that date;
- a person with an open `perekam_unit` grant for the unit or an ancestor.

Every write of the module checks it against the activity's unit and today.

## 4. Evidence (ACT-20 to ACT-23)

`bukti`: `id`, `kegiatan_id`, `jenis_artefak`, `sumber` (`berkas`, `nomor`, `keputusan`, `agenda`, `naskah`), one of `berkas_hash` / `nomor_id` / `keputusan_id` / `agenda_id` / `naskah_id` by a check on `sumber`, `nama_asli`, `media`, `ukuran`, `status` (`draf`, `final`, `dicabut`), `menggantikan_id` (the evidence it supersedes, unique, so a chain has no branches), and the audit columns.

- **Superseded** is computed: another row points to it with `menggantikan_id`. Only the head of each chain counts.
- **Never replaced (ACT-20).** No statement updates `berkas_hash`, `sumber`, or the reference columns, or deletes a row (`TanpaPemicuTest`). Evidence replaces evidence of the same activity only: a foreign key on (`menggantikan_id`, `kegiatan_id`).
- **State of a reference (ACT-22)** is not stored on the row: `status_bukti(bukti)` reads the source (decree `ditetapkan`/`dicatat` and in force; number `ditetapkan` with a file; agenda entry with a file; internal document signed) every time, so a decree revoked next year stops counting without anyone touching the evidence. ACT-53 reads the same function.
- **The same file twice (ACT-23)** is two rows with one hash; storage holds it once.

### Content and marking final (ACT-21, ACT-82)

`bukti` has `isi_tanggal`, `isi_nomor` (as printed), `isi_penandatangan` (text, as printed), `isi_ringkasan`; a check requires the date and summary when `status = final` and the artefact kind's `berkas` is `dokumen`. A reference to a record of this application (decree, number, agenda entry, internal document) takes its content from that record and has none of its own. The application does not open the file: no PDF library in the main code, no placeholder patterns (R6). `tatakelola.kegiatan.media-diizinkan` lists the media types accepted.

## 5. Completeness, deadlines, notifications (ACT-30, ACT-31, ACT-41)

`kelengkapan_kegiatan` compares the copied required artefacts with the heads of the evidence chains whose `status_bukti` is `final`. It is a SQL function so that lists, reports, and Module 9's lookups use one definition.

**The head of a unit (A4, decided in review R7)** is the position recorded as the unit's head on that date (ORG-07d), read through Module 1's interface `KueriOrganisasi.kepalaUnit(unit, tanggal)`; the person exercising it that day (`pelaksana_jabatan`, so a Plt or Plh) is notified. Module 1 gains `kepala_unit (unit_id, jabatan_id, berlaku, perubahan_buka, perubahan_tutup)`, one head per unit per date (exclusion constraint), the position belonging to the unit for the whole period (checked in `periksa_unit`), and a change-set item `tetapkan_kepala_unit` / `akhiri_kepala_unit` on the record-only route of the SOTK. A unit with no head recorded, or a head position nobody exercises, cannot receive the notice: the job logs an error naming the unit and notifies the administrator of the missing head; nobody else receives the overdue notice in the head's place.

A scheduled job (`tatakelola.kegiatan.jadwal-periksa`, cron, `-` turns it off) runs daily:

- activities that became `terlambat`: one `pemberitahuan` to the head, recorded in `peringatan_kegiatan (kegiatan_id, jenis, dikirim_pada)` so it is sent once;
- follow-ups past due: one notification to the owner, same record.

`pemberitahuan` gains a nullable `rujukan` (text, `kegiatan:<id>`, `tindak_lanjut:<id>`) for the link; its `perubahan_id` stays for approval tasks.

## 6. Internal documents (ACT-70 to ACT-76)

### A5. One signing pipeline for decrees and activity documents (accepted, review R8)

Module 4 built Tawqi submission for decrees with one signer: `pengajuan_tawqi` keyed on `keputusan_id`, one `kode_jabatan` and one box. Activity documents need several signers. Two copies of submission, webhook, polling, and reconciliation code would drift, so the pipeline moves to a shared package `id.ac.tazkia.tatakelola.naskah` that both modules use:

- `pengajuan_tawqi` gains `naskah_id`, with a check that exactly one of `keputusan_id`, `naskah_id` is set;
- signers move to `penanda_pengajuan (pengajuan_id, urutan, kode_jabatan, kotak_*, status, ditandatangani_pada, alasan)`; the migration copies each decree submission's signer into it and drops the columns from `pengajuan_tawqi` (a new migration; `V2026.12.11.1` is not edited);
- `KlienTawqi.ajukan` takes a list of signers and sends `SINGLE` for one, `ANY_ORDER` for more;
- the webhook dispatches on the external-reference prefix (`tatakelola:keputusan:`, `tatakelola:naskah:`) to the owning module's handler, through an interface `PemilikPengajuan` each module implements, so `naskah` does not depend on either.
- Module 4's tests pass unchanged against the shared package; that is the evidence decree behaviour did not change.

### The document

`naskah_kegiatan`: `id`, `kegiatan_id`, `jenis_artefak`, `isi` (`jsonb`, the fields of its template), `penerbit` and `klas` when numbered, `tanggal`, `status` (`draf`, `menunggu_tanda_tangan`, `ditandatangani`, `dicabut`), `nomor_id`, `berkas_hash` (unsigned PDF), `berkas_tertanda_hash`. Signers: `penanda_naskah (naskah_id, urutan, jabatan_id)`.

**A6. Content is one JSON value per document, validated per kind in Java.** Each template has its own fields (undangan: kepada, acara, waktu, tempat; surat tugas: yang ditugaskan as person ids, tugas, waktu; notulen: pimpinan rapat, pembahasan, keputusan; berita acara: uraian). A table per kind would mean four schemas that change whenever a template does; the fields have no invariants the database must keep beyond being present, which `ValidasiIsiNaskah` checks per kind before render and submission. Persons in the content are ids, resolved to names as of `tanggal` when rendering (ACT-71).

**Templates.** `naskah/{undangan,surat-tugas,berita-acara,notulen}.typ` beside `keputusan.typ`, same letterhead mechanism (`tatakelola.naskah.kop`). Each signature block places `metadata` labelled `<ttd-1>`, `<ttd-2>`, … in signer order; the renderer reads all of them, and every box is sized for the QR code (ACT-72).

**Submitting** follows the decree's `ajukan`: checks for every signer (Tawqi code, someone exercising it, the acting policy, `GET /positions/{code}` activated), then the number from `LayananRegister.alokasi` when the kind is numbered, render, submission row, and the send after commit. The acting policy for activity documents: a Plt and a Plh both sign (decided 12 Dec 2026). A Plh is Tawqi's acting holder of the position; the submission states `acting` for each signer, so Tawqi asks the Plh while the absent holder remains its definitive holder. Decrees differ: a Plh signs none (DEC-12).

**Outcomes.**

| Tawqi | Action |
|---|---|
| `SIGNED` | Signed PDF stored; number `ditetapkan` with it; document `ditandatangani`; an evidence row `sumber = naskah` created as final (ACT-74) |
| `REJECTED`, `SIGNER_REJECTED` | Number cancelled with the reason; document back to `draf` |
| `REJECTED`, `HOLDER_ENDED` / `TERM_ENDED` | Waits for the new signer, number kept; resubmitted when every signer is ready, re-rendered with the new holder, all signers again (ACT-75; as for decrees). A change set ending a holding lists the documents it affects (`DampakPerubahan`) |

**Progress (ACT-74).** The document page reads `GET /documents/{id}` when opened and shows each signer's status; nothing is stored per signature, since Tawqi sends no per-signature event and a stored copy would go stale.

**Revocation (ACT-76).** `POST /documents/{id}/revoke` with the reason; document and its evidence row `dicabut`.

## 7. Follow-ups (ACT-40 to ACT-43)

`tindak_lanjut`: `id`, `kegiatan_id`, `uraian`, `jabatan_id` (owner), `tenggat`, `status` (`terbuka`, `selesai`), `ditutup_pada`, `ditutup_oleh`, `catatan_tutup`, `ditutup_dengan` (a reference, section 9), audit columns. `riwayat_tindak_lanjut` keeps every close and reopen with who, when, why (ACT-43).

Closing needs a note and a reference; reopening needs a reason. Who may close: whoever exercises the owner position that day, or the administrator. Modules 9 and 10 extend a follow-up with a table keyed on `tindak_lanjut.id` (ACT-42).

## 8. Readers (ACT-51, R3)

`boleh_baca_bukti(kegiatan, orang, tanggal)`: true for `boleh_catat_kegiatan`, the participants, and the person in charge. Activity records are read by every person with an employee record. A file an employee may not read answers `404`, as decrees do. The text of an internal document has the same readers from draft to signed: its preview as well as its file (the preview was open to every employee until 12 Dec 2026, found while drawing the screen and role matrix, `docs/ux/05-role-screen-matrix.md`). Module 10 adds assessors by extending the function.

## 9. References and lookups for other modules (ACT-53)

A reference is text `kegiatan:<uuid>`, `bukti:<uuid>`, `tindak_lanjut:<uuid>`, `keputusan:<uuid>`, `nomor:<uuid>`, `dokumen:<uuid>`. `KueriKegiatan` exposes:

- `status(rujukan)`: current state and a title for any of these, read through the owning module's interface;
- `cari(Kriteria)`: activities by type, unit (with or without descendants), period, completeness, and whether follow-ups are open — the lookup an audit checklist item "from the application" uses (`docs/03-modules.md`).

**A7. References are text, not foreign keys.** A checklist answer or a follow-up's closing may cite any of six kinds of record owned by four modules; six nullable foreign keys per citing table, repeated in Modules 9 and 10, would tie those modules' schemas to every other. The price: the database does not stop a reference to a record that does not exist. Records of this application are never deleted (corrections and cancellations keep the row), so a valid reference stays valid; `status` reports an unknown reference as an error.

## 10. Reports (ACT-50)

`/kegiatan/laporan` per unit and period: no source, registered late, overdue, evidence in draft, follow-ups past due, missing expected follow-ups. Each is a query over the functions above; no stored counters.

## 11. The archive (ACT-60)

No importer. An agent works through `kegiatan/` and `mutu/siklus/` with the API of section 12, folder by folder, showing its reading to the administrator before each submission. Activities entered this way have `asal = arsip`, and `rekonstruksi = true` when assembled from stand-alone files; the API accepts `asal` and `rekonstruksi` only from the administrator, and with `asal = arsip` takes a start date in the past without a lateness reason, since the archive records what happened before the application.

## 12. The agent API (ACT-80 to ACT-83)

**Paths.** `/api/v1/...`, JSON, one endpoint per page action of this module, calling the same `Layanan*` methods. A refusal answers `422` with `{"aturan": "<rule code>", "pesan": "<message>"}`, a missing field `400`, a record the person may not read `404`. Lookups: `GET /api/v1/unit?cari=`, `/jabatan?cari=`, `/orang?cari=`, `/jenis-kegiatan`, `/kegiatan?unit=&dari=&sampai=&jenis=`. Files: `POST /api/v1/kegiatan/{id}/bukti`, multipart with the original as `berkas` and the record as `data` (JSON).

**Tokens.** `token_api (id, orang_id, nama, hash, dibuat_pada, berakhir, dicabut_pada)`: the secret is 32 random bytes shown once, stored as SHA-256; `berakhir` is required and at most `tatakelola.api.token-maks-hari` days ahead. A separate security chain for `/api/**` reads `Authorization: Bearer`, finds the token by hash, and sets the actor to its person, with `catat_pelaku` recording the token's name; no session and no CSRF, since no cookie is involved. Rights are evaluated per request as for the pages (ACC-10). `/akun/token` lets a person create, list, and revoke their own tokens.

**Description for agents.** `docs/api/kegiatan.md` (workflow, conventions, endpoints, a worked example of entering a berita acara) and `/api/v1/openapi.json`. A test fails when an endpoint is missing from the guide, as `UserManualCoverageTest` does for screenshots.

**Not here.** The API other applications call (SILINCAH sending documents to issue, HRIS reading position holders) has its own authentication per application and is built in the integration phase; it reuses this section's error format.

## Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.kegiatan.media-diizinkan` | Accepted media types |
| `tatakelola.kegiatan.jadwal-periksa` | Cron of the daily check; `-` off |
| `tatakelola.api.token-maks-hari` | Longest validity of a personal API token |
| `tatakelola.naskah.*`, `tatakelola.tawqi.*` | As Module 4; `tatakelola.tawqi.jenis-dokumen` becomes one value per kind (`keputusan`, `undangan`, …), each granted to the API key |

All required, no defaults.

## Pages

| Path | Who | Does |
|---|---|---|
| `/kegiatan` | Employees | Activities by unit, type, period, status, completeness |
| `/kegiatan/baru`, `/kegiatan/{id}/ubah` | Recorders | Register, edit while planned |
| `/kegiatan/{id}` | Employees; evidence for readers | Record, sources, artefacts with state, evidence chains, documents, follow-ups |
| `/kegiatan/{id}/koreksi`, `/kegiatan/{id}/batal` | Recorders | Correction and cancellation with a reason |
| `/kegiatan/{id}/bukti` | Recorders | Attach a file or a reference; mark final |
| `/kegiatan/{id}/naskah/baru`, `/naskah/{id}` | Recorders | Draft, preview, submit an internal document; signer progress |
| `/tindak-lanjut` | Owners, administrator | Open follow-ups of the positions one exercises; close, reopen |
| `/kegiatan/laporan` | Recorders, administrator | ACT-50 |
| `/kegiatan/jenis` | Administrator | Activity types and artefact kinds |
| `/akses/perekam` | System administrator | Recorder grants |
| `/akun/token` | Anyone signed in | Personal API tokens |
| `/api/v1/**` | A person's agent, by token | Section 12 |

## Changes made with Module 7 (11 Dec 2026)

- **Date an evidence turned final**: `bukti.final_tanggal`, written by the application from its clock when the evidence becomes final; the date an activity became complete is derived from it (`tanggal_lengkap_kegiatan`, Module 7 design A4).
- **The person in charge records the activity**, as a recorder of its unit does (`bolehCatatKegiatan`): an obligation's owner may sit outside the unit holding its planned activity.
- **System registration**: `daftarkanSistem` and `jadwalUlangSistem`, for the scheduler's account only, register and move an obligation's planned activity.
- **Templates owned by other modules**: the interface `IsiNaskah` adds a template's own draft checks, display fields, and what follows its signature; the academic calendar (`kalender_akademik`) is the first.
