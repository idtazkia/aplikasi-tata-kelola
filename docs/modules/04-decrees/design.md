# Module 4: Decrees — design

Status: **decided, 11 Dec 2026**, from the reviewed requirements (`requirements.md`, `review.md`). Choices the requirements left open are marked **A1** to **A4**; the product owner's decisions on them are review R4.

## 1. The decree as rows (DEC-01 to DEC-04)

`keputusan` is one decree: `asal` (`diterbitkan` here, `eksternal`, `arsip`), issuer, subject, status, dates, signer, number, file, and the change set it carries. Issued decrees use a Register issuer code (`penerbit`); external decrees name their issuer as text (`penerbit_luar`: "Yayasan Tazkia Cendekia", "Kementerian …"), since the Foundation and the ministry issue under their own numbering (REG-30).

The parts of a decree are ordered rows, one table per kind of part, so each can carry its own link:

| Table | Rows | Link |
|---|---|---|
| `keputusan_bagian` | `jenis` in `menimbang`, `mengingat`, `memperhatikan`, `tembusan`; `urutan`; `teks` | `merujuk_keputusan_id` for a `mengingat` that is a decree of this institution (DEC-21) |
| `diktum` | `urutan`, `teks` | — |
| `lampiran_keputusan` | `urutan`, `judul`, file by SHA-256 (`PenyimpananBerkas`) | — |

The clause label (KESATU, KEDUA, …) is derived from `urutan` when rendering, so reordering cannot leave two clauses labelled KEDUA.

**Names come from Module 1 (DEC-02).** The signer's name, title, and position, and the names of units and positions in a decision, are looked up as of `tanggal_ditetapkan` when the PDF is rendered and stored with the decree (`penandatangan_nama`, `penandatangan_sebutan`), as the Register stores a number's signer. A later rename changes neither the PDF nor the stored names. The name printed under the signature, with the NIP, is the one Tawqi holds for the signer that day (Module 11, R8), so it names whom Tawqi binds the decree to.

**Status.**

| Status | Meaning | Next |
|---|---|---|
| `draf` | Editable; no number, no date (DEC-03) | `ditelaah` when sent for review; `menunggu_tanda_tangan` when submitted without one |
| `ditelaah` | Under review, not editable (DEC-62) | `disetujui` when every step is approved; `draf` when returned or taken back |
| `disetujui` | Review finished, not editable | `menunggu_tanda_tangan` when submitted; `draf` when taken back |
| `menunggu_tanda_tangan` | Number allocated, PDF rendered and submitted (DEC-10) | `ditetapkan` on `SIGNED`; `draf` on the signer's rejection or a withdrawn failed send |
| `ditetapkan` | Signed, file stored, decisions taken effect | — (revoked or amended only by another decree) |
| `dicatat` | External or archive decree recorded with its file | — |

Whether a draft carrying a change set is awaiting approval or ready for signing is read from the change set (`LayananPersetujuan.siapDitandatangani`), not stored on the decree: two stored copies of one fact could disagree. Submission is refused while the change set is not ready (`perubahan_belum_disetujui`).

The service changes the decree's columns and parts only in `draf`, apart from the status moves above and the columns each move sets (DEC-04). Every change first locks the decree's row, so an edit and a submission at the same moment follow each other (ADR-0003).

## 2. Setting and signing (DEC-10 to DEC-17)

### Submitting

`LayananKeputusan.ajukan(id)` in one transaction:

1. Checks the issuing position: a Tawqi code (ORG-07c), someone exercising it today (`pelaksana_jabatan`), the acting policy (DEC-12, below), and `GET /positions/{code}` returning a holder that is `activated` (DEC-11). Each failure is a refusal with its own rule code.
2. Allocates the number through `LayananRegister.alokasi` (type `SK`, the decree's issuer and classification, today's date, the subject), with `rujukan_dokumen` = `keputusan:<id>`.
3. Renders the PDF (section 3) and stores it as the unsigned file.
4. Records the submission row (`pengajuan_tawqi`) with the external reference `tatakelola:keputusan:<id>:<putaran>`.

After the transaction commits, the PDF is sent to `POST /documents`. Sending inside the transaction would leave Tawqi holding a document whose number was rolled back when anything later failed. When the call fails, the failure is stored on the submission row and shown, and the administrator either sends it again (same external reference, so Tawqi returns the same document if the first call did arrive) or withdraws the submission, which cancels the number with the reason "pengiriman ke Tawqi gagal" (DEC-15).

### A1. The acting policy as a rule (review R4)

ORG-12d's policy per document type was deferred to the modules issuing documents (Module 1 design D4). For decrees it is one rule, not configurable rows: a Plt signs every decree; a Plh signs none. When a Plh exercises the issuing position, `ajukan` refuses with `plh_tidak_menandatangani_keputusan` and names the definitive holder and their absence.

### The webhook and polling (DEC-14)

`POST /tawqi/webhook` takes no session; it has its own security chain, outside the sign-in filter and CSRF, and accepts only a body whose `X-Tawqi-Signature` matches the HMAC-SHA256 of the raw body under the webhook secret, compared in constant time. The delivery ID is inserted into `kiriman_tawqi` first; a duplicate key means the event was already handled, and the endpoint answers `200` without acting.

Writes from the webhook and the poll need an actor (ADR-0003). They act as a system account, `akun.sistem` = `tawqi` (subject `sistem:tawqi`, no person, created on first use), which cannot sign in because Google subjects never start with `sistem:`; the audit trail shows it as "Sistem: tawqi", with the delivery ID or "pemeriksaan berkala" in the entry. When handling fails, the delivery ID is released and the endpoint answers `500`, so Tawqi's retry is handled rather than dropped as a duplicate.

The body is only a trigger. The handler reads `GET /documents/{id}` and acts on the status Tawqi reports, so a forged body that somehow passed the signature still cannot set a status Tawqi does not hold. The same handler runs from a scheduled poll for submissions waiting longer than `tatakelola.tawqi.periksa-setelah` (DEC-14).

| Tawqi status | Action |
|---|---|
| `SIGNED` | Download `signed.pdf`; `LayananRegister.lampirkan` (number `ditetapkan`); decree `ditetapkan`; enact the change set and adopt the controlled-document revisions (section 4) |
| `REJECTED`, `SIGNER_REJECTED` | Number cancelled with the signer's reason (R2); decree back to `draf` with the reason shown; the change set's signature step recorded as returned (A2) |
| `REJECTED`, `HOLDER_ENDED` or `TERM_ENDED` | The round ends as `berakhir`; the decree keeps its number and status and waits for the new signer. `LayananPengajuan.coba` resubmits it (re-rendered with the new signer's name, new external reference) when the signer check passes; otherwise the reason is kept on the ended round (`tertunda_karena`). Tried at once, by the scheduled check (`cobaSemua`), and from the decree's page |
| `PENDING` | Nothing |

Everything after the download runs in one transaction, so the decree is never `ditetapkan` with its change set unenacted.

### A2. The signer's rejection returns the change set

The signature completes the route's last step when that step belongs to the issuing position (R2, DEC-31). A rejection in Tawqi is therefore that step's decision, recorded as `kembalikan` with the signer's reason: the change set goes back to draft with the decree, and is resubmitted on a new round (putaran), as a returned change set is in Module 1. Recording it as `tolak` would end the change set for good over what is usually a wording error.

### Revocation (DEC-16)

`POST /documents/{id}/revoke` is called when a revoking decree (section 5) reaches `ditetapkan`, for each earlier decree it revokes wholly and that was signed in Tawqi. Archive decrees have no Tawqi document and are only marked.

### Configuration of the Tawqi client

| Setting | Meaning |
|---|---|
| `tatakelola.tawqi.url` | API base URL of the institution's installation |
| `tatakelola.tawqi.kunci-api` | API key (`X-API-Key`) |
| `tatakelola.tawqi.rahasia-webhook` | Webhook secret |
| `tatakelola.tawqi.url-callback` | This application's public webhook URL, HTTPS |
| `tatakelola.tawqi.jenis-dokumen` | Tawqi document type for decrees, as granted to the API key |
| `tatakelola.tawqi.periksa-setelah` | Waiting time before a submission is polled |
| `tatakelola.tawqi.ukuran-maks` | Largest file Tawqi accepts (`spring.servlet.multipart.max-file-size` there, 20 MB) |
| `tatakelola.tawqi.jadwal-periksa` | Cron expression of the poll; `-` turns it off (tests call it directly) |

All required, no defaults; the application does not start without them. The API key and secret live in the installation repository's secrets (ADR-0002).

## 3. Rendering (DEC-17, R1)

The template is `naskah/keputusan.typ` in this repository's resources, with a generic letterhead `naskah/kop/` (invented institution, placeholder logo). At startup both are copied to a working directory; `tatakelola.naskah.kop` names the letterhead directory to use, required, no default. Development and tests point it at the generic one; the installation repository supplies the institution's own `kop/` (`kop.typ` and its images) with the same entry function `kop(isi)`. A missing directory or a missing `kop.typ` stops the startup.

Rendering writes the decree as JSON (`data.json`) next to the template and runs `typst compile --root <dir> --input data=data.json keputusan.typ out.pdf`, then `typst eval` for the signature box. The template places the box with `metadata` labelled `<ttd>` carrying `here().page()` and `here().position()`; the application converts the top-left position to Tawqi's bottom-left `signaturePlacement`. The box therefore follows the text wherever the signature block lands, rather than sitting at fixed coordinates the text could overrun. The block around the box (position, name, NIP) is `naskah/tanda.typ`, shared by every signed document.

**Attachments (DEC-18).** `PenggabungLampiran` appends them with PDFBox after Typst has rendered the decree, so the signature box keeps its page number. Typst could place an attachment as an image, but then comments and the original page sizes are lost. Each attachment page is made 20 points taller at the edge shown on top, and a strip rendered by `identitas_lampiran.typ` goes there: attachment number, decree number and date, page of pages. Nothing on the page is covered or scaled. Links inside an attachment are dropped, since they lead to pages of its own file. The preview is joined the same way.

`tatakelola.naskah.typst` names the Typst executable, required. CI installs Typst; the installation repository installs it on the server.

## 4. Decisions as data (DEC-30 to DEC-33)

### The change set

A decree carries at most one change set (`perubahan`, Module 1), drafted on Module 1's pages and attached to the draft decree. Its basis becomes the decree itself: Module 1's `perubahan` gains `keputusan_id`, and `jenis_dasar` `sk` with a `keputusan_id` needs no text (`keterangan_dasar` stays for cited decrees not in the application). The decree's effective date is the change set's `tanggal_berlaku`; one date for both, entered once.

Decisions are attached to the decree as a whole, not clause by clause (**A3**): the clauses are the legal text, the change set the data, and the decree's page shows both. Mapping each item to a clause would be entered by hand and checked by nothing.

### A4. A change set carried by a decree waits for the signature

Module 1 enacts a change set at its final approval (immediate effect, confirmed for Module 1). A change set carried by a decree must take effect only when the decree is signed (DEC-30), so two cases:

- **The route's last step belongs to the issuing position** (most decrees of the Ketua): the decree is submitted once every earlier step is approved; the signature is the last step, and enactment follows it.
- **The last step belongs to someone else** (a statute change decided by the Foundation, then set by a decree): the route completes, and the change set stops in a new status `disetujui` instead of being enacted; the signature enacts it.

Module 1 offers both through its Java interface (`LayananPersetujuan.putuskanDenganTandaTangan`, `LayananPerubahan.berlakukanDisetujui`); the Decrees module does not write Module 1's tables. The signature step is recorded with the person Tawqi reports as signer, capacity `jabatan`, and the Tawqi document code as `rujukan`.

### Controlled documents

`keputusan_dokumen` lists the controlled-document revisions a decree adopts: an existing document (`dokumen_terkendali_id`) for a revision, or a new one (`jenis`, `klas`, `judul`). They are recorded through `LayananAgenda` when the decree reaches `ditetapkan`, with the decree's number.

### Holdings whose decree is no longer in force (DEC-32)

A query lists every current holding, unit, and position whose change set's decree is revoked, wholly amended, or past its end date. Nothing ends automatically.

### Assignments per person (DEC-33)

From change sets carried by decrees: every `Angkat` and `Akhiri` item naming the person, with the decree's number, date, and the term. Shown on the person's page in Module 1 for those who may read the decree.

## 5. Amendment, revocation, validity (DEC-20 to DEC-23)

`relasi_keputusan (keputusan_id, terhadap_id, jenis, diktum)`: `jenis` in `mengubah`, `mencabut`; `diktum` null for the whole decree, else the clause number amended or revoked. A decree cannot amend or revoke itself or a later decree (by date set).

In force on date `t`: status `ditetapkan` or `dicatat`; effective date ≤ `t`; end date null or ≥ `t`; no decree in force on `t` revokes it wholly. Computed in a SQL function `keputusan_berlaku(t)` used by every list. Partly amended or revoked decrees stay in force and show which clauses were touched.

DEC-23 lists decrees whose end date, or whose appointment term (`pemegang_jabatan` planned end), falls within `tatakelola.keputusan.peringatan-hari` days. Shown to the administrator beside the menu, as overdue numbers are.

## 6. Readers (DEC-50, DEC-53, R3)

`pembaca_keputusan (keputusan_id, jenis, jabatan_id | unit_id | orang_id, alasan)`, with who added it and when in the audit columns, insert-only after the draft: `jenis` in `semua_pegawai`, `jabatan`, `unit`, `orang`. Submission is refused while a decree has no reader row (`pembaca_wajib`); there is no default.

A SQL function `boleh_baca_keputusan(keputusan, orang, tanggal)` decides, and every query of the module filters through it:

- the administrator of organization data (role), always;
- the signer, and every person named in the decree's change set;
- `semua_pegawai`: anyone with an employee record;
- `jabatan`: whoever exercises that position on the date of reading;
- `unit`: whoever exercises a position in that unit or its descendants on the date of reading;
- `orang`: that person.

A decree the user may not read answers `404`, not `403`, so its existence is not disclosed. The signed PDF is served by the same check.

## 7. External decrees and the archive (DEC-40, DEC-41)

**External.** The administrator records the issuer's name, number as printed, dates, subject, file, readers, and optionally a change set on the record-only route (ORG-25g), enacted when the decree is recorded. The agenda number comes from `LayananAgenda.catatMasuk`.

**Archive.** A zip of one YAML file and the scans it names. Per decree: number text (matched to `nomor_arsip`, REG-50), issuer, subject, dates, relations by number, readers, scan, and the JSON source's parts when there is one. One transaction for the whole file; the archive decrees have `asal` `arsip` and status `dicatat`.

Each archive number must match exactly one `nomor_arsip` entry by text; a number the read-back shares between two decrees is told apart by its date, and an unmatched number refuses the whole file.

After the import, `/keputusan/tautan` lists Module 1 change sets whose `keterangan_dasar` contains an imported decree's number text, each with the candidate decree; the administrator confirms or rejects each match, and a confirmation sets the change set's `keputusan_id` through Module 1's interface. A rejection is kept in `tautan_ditolak` so the pair is not offered again. `perubahan.keputusan_id` is the link every query follows (readers, assignments, DEC-32); `keputusan.perubahan_id` only records the change set a draft carries.

## 8. Reconciling with Tawqi (DEC-51)

`/keputusan/tawqi` reads `GET /positions` and compares, for each position with a Tawqi code, Tawqi's `holder.email` with the email of the person exercising the position today here:

| Case | Shown as |
|---|---|
| Holder here, none in Tawqi | New holder not yet appointed in Tawqi |
| Holder in Tawqi, none here, or a different person | Holder in Tawqi to be ended (listed first, the dangerous case of Module 1 review R12) |
| Same person, `activated: false` | Waiting for activation; decrees of that issuer cannot be submitted |
| Position in Tawqi without a code here, or the reverse | Code mismatch |

## 9. Tests without a real Tawqi

The tests run against a stand-in Tawqi in test sources (`TawqiUji`): a plain JDK HTTP server started once for every test context, as the OIDC stand-in is, so that service tests without a web server reach it too. It implements the calls this module makes, keeps submissions in memory, and lets a test sign or reject a document and build the webhook with a correct HMAC, which the test then delivers to `/tawqi/webhook`. The real contract is checked against Tawqi's staging installation by hand before go-live (Tawqi developer guide, Testing).

## 10. Drafting by units and review (DEC-60 to DEC-68, R5)

**Who drafts.** `keputusan.unit_penyusun_id` is set when the draft is made and does not change. A drafter passes `boleh_catat_kegiatan` for that unit, the rule Module 5 uses for its records, so a unit has one list of people who write for it. `KueriKeputusan.bolehSusun` answers it and the controller asks it on every request that changes a draft. The URL rules name the drafting paths that are open to a signed-in person; every other path that writes stays the administrator's.

**Reviewers.** `penelaah_keputusan` is the list on the draft. `LayananTelaah.kirim` copies it into `telaah_keputusan`, one row per position and round. The list can then change between rounds without changing what an earlier round says. The rounds have no status of their own: a step is open when it belongs to the latest round, the decree is `ditelaah`, and it is undecided; a consideration also needs every review of the round decided.

**Checks when sent.** The same completeness checks as submission (clauses, readers), and `AkibatKeputusan.periksaSebelumAjukan`, so a plan that cannot be adopted is refused before anyone reads it. The plan's draft is locked while the decree is under review (Module 8).

**Parallel, not in sequence.** Reviewers read independently and one return is enough to send the decree back; a sequence would add each official's waiting time to the next.

**Decisions** lock the decree's row first, so two reviewers deciding at once follow each other and the last one closes the round.

**Submission.** `ajukan(id, alasanTanpaTelaah)` takes a `disetujui` decree without a reason, or a `draf` decree of no unit with one. `alasan_tanpa_telaah` is cleared when the decree returns to draft.

**Not merged with Module 1's route.** The route of a change set is fixed per kind of change by the statute; reviewers of a text are chosen per decree. A decree that carries a change set passes both, in any order, before it is submitted.

## Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.naskah.kop` | Letterhead directory (`kop.typ` and images) |
| `tatakelola.naskah.typst` | Typst executable |
| `tatakelola.keputusan.peringatan-hari` | Days before an end date or term end that a decree is listed (DEC-23) |
| `tatakelola.tawqi.*` | Section 2 |

## Pages

| Path | Who | Does |
|---|---|---|
| `/keputusan` | Anyone signed in | Decrees they may read, in force or all, search by subject, number, issuer, date |
| `/keputusan/{id}` | Readers | Parts, decisions, relations, status, signed PDF, history of its subject |
| `/keputusan/baru`, `/keputusan/{id}/ubah` | Administrator, drafting unit | Draft: issuer, subject, classification, parts, clauses, attachments, change set, relations, controlled documents, readers |
| `/keputusan/{id}/telaah`, `/keputusan/{id}/telaah/{langkah}`, `/keputusan/{id}/buka` | Drafting unit; reviewer; drafting unit | Send for review; decide a step; take back |
| `/keputusan/{id}/pratinjau` | Readers of the draft | The PDF as it would be rendered, marked as a draft |
| `/keputusan/{id}/ajukan` | Administrator | Submit for approval or signing |
| `/keputusan/{id}/pembaca` | Administrator | Widen the readers with a reason |
| `/keputusan/eksternal` | Administrator | Record an external decree |
| `/keputusan/impor`, `/keputusan/tautan` | Administrator | Archive import and confirmation of links to Module 1 |
| `/keputusan/tawqi` | Administrator | Reconciliation |
| `/tawqi/webhook` | Tawqi (HMAC) | Signing outcome |

## Glossary of names

| Name | Meaning |
|---|---|
| `keputusan` | A decree |
| `keputusan_bagian` | Considerations, legal basis, matters noted, copies |
| `diktum` | Decision clauses |
| `lampiran_keputusan` | Attachments |
| `relasi_keputusan` | Amends and revokes |
| `keputusan_dokumen` | Controlled-document revisions a decree adopts |
| `pembaca_keputusan` | Who may read a decree |
| `penelaah_keputusan` | Positions that will review a draft |
| `telaah_keputusan` | Review steps, by round |
| `pengajuan_tawqi` | One submission round to Tawqi |
| `kiriman_tawqi` | Webhook deliveries received, by delivery ID |
| `asal` | `diterbitkan`, `eksternal`, `arsip` |
