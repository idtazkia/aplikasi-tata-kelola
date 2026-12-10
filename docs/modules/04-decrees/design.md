# Module 4: Decrees — design

Status: **draft, 11 Dec 2026**, from the reviewed requirements (`requirements.md`, `review.md`). Choices the requirements left open are marked **A1**, **A2**, … with the reason; the product owner may overturn any of them before the build.

## 1. The decree as rows (DEC-01 to DEC-04)

`keputusan` is one decree: `asal` (`diterbitkan` here, `eksternal`, `arsip`), issuer, subject, status, dates, signer, number, file, and the change set it carries. Issued decrees use a Register issuer code (`penerbit`); external decrees name their issuer as text (`penerbit_luar`: "Yayasan Tazkia Cendekia", "Kementerian …"), since the Foundation and the ministry issue under their own numbering (REG-30).

The parts of a decree are ordered rows, one table per kind of part, so each can carry its own link:

| Table | Rows | Link |
|---|---|---|
| `keputusan_bagian` | `jenis` in `menimbang`, `mengingat`, `memperhatikan`, `tembusan`; `urutan`; `teks` | `merujuk_keputusan_id` for a `mengingat` that is a decree of this institution (DEC-21) |
| `diktum` | `urutan`, `teks` | — |
| `lampiran_keputusan` | `urutan`, `judul`, file by SHA-256 (`PenyimpananBerkas`) | — |

The clause label (KESATU, KEDUA, …) is derived from `urutan` when rendering, so reordering cannot leave two clauses labelled KEDUA.

**Names come from Module 1 (DEC-02).** The signer's name, title, and position, and the names of units and positions in a decision, are looked up as of `tanggal_ditetapkan` when the PDF is rendered and stored with the decree (`penandatangan_nama`, `penandatangan_sebutan`), as the Register stores a number's signer. A later rename changes neither the PDF nor the stored names.

**Status.**

| Status | Meaning | Next |
|---|---|---|
| `draf` | Editable; no number, no date (DEC-03) | `menunggu_persetujuan` when the change set is submitted, or `menunggu_tanda_tangan` directly when there is none |
| `menunggu_persetujuan` | The change set it carries is on its approval route (DEC-31) | `draf` when a step returns or rejects it; `siap` when every step except the signature is approved |
| `siap` | Approved, not yet submitted to Tawqi | `menunggu_tanda_tangan` |
| `menunggu_tanda_tangan` | Number allocated, PDF rendered and submitted (DEC-10) | `ditetapkan` on `SIGNED`; `draf` on the signer's rejection |
| `ditetapkan` | Signed, file stored, decisions taken effect | — (revoked or amended only by another decree) |
| `dicatat` | External or archive decree recorded with its file | — |

A trigger refuses any change to the decree's columns and parts outside `draf`, except the status moves above and the columns each move sets (DEC-04), the same pattern as `jaga_nomor`.

## 2. Setting and signing (DEC-10 to DEC-17)

### Submitting

`LayananKeputusan.ajukan(id)` in one transaction:

1. Checks the issuing position: a Tawqi code (ORG-07c), someone exercising it today (`pelaksana_jabatan`), the acting policy (DEC-12, below), and `GET /positions/{code}` returning a holder that is `activated` (DEC-11). Each failure is a refusal with its own rule code.
2. Allocates the number through `LayananRegister.alokasi` (type `SK`, the decree's issuer and classification, today's date, the subject), with `rujukan_dokumen` = `keputusan:<id>`.
3. Renders the PDF (section 3) and stores it as the unsigned file.
4. Records the submission row (`pengajuan_tawqi`) with the external reference `tatakelola:keputusan:<id>:<putaran>`.

After the transaction commits, the PDF is sent to `POST /documents`. Sending inside the transaction would leave Tawqi holding a document whose number was rolled back when anything later failed. When the call fails, the failure is stored on the submission row and shown, and the administrator either sends it again (same external reference, so Tawqi returns the same document if the first call did arrive) or withdraws the submission, which cancels the number with the reason "pengiriman ke Tawqi gagal" (DEC-15).

### A1. The acting policy without a policy table per document type

ORG-12d's policy per document type was deferred to the modules issuing documents (Module 1 design D4). Decrees enforce it as rules, not as configurable rows, since the requirement states the policy once and nothing yet varies it:

- A Plh signs no decree.
- A Plt signs no decree that carries a change set (structure and appointments) and none marked as concerning the budget. `menyangkut_anggaran` is a required yes/no on every draft, chosen explicitly.

When the person exercising the position may not sign, `ajukan` refuses with `pelaksana_tidak_berwenang` and names the definitive holder and their absence.

### The webhook and polling (DEC-14)

`POST /tawqi/webhook` takes no session; it is outside the sign-in filter and CSRF, and accepts only a body whose `X-Tawqi-Signature` matches the HMAC-SHA256 of the raw body under the webhook secret, compared in constant time. The delivery ID is inserted into `kiriman_tawqi` first; a duplicate key means the event was already handled, and the endpoint answers `200` without acting.

The body is only a trigger. The handler reads `GET /documents/{id}` and acts on the status Tawqi reports, so a forged body that somehow passed the signature still cannot set a status Tawqi does not hold. The same handler runs from a scheduled poll for submissions waiting longer than `tatakelola.tawqi.periksa-setelah` (DEC-14).

| Tawqi status | Action |
|---|---|
| `SIGNED` | Download `signed.pdf`; `LayananRegister.lampirkan` (number `ditetapkan`); decree `ditetapkan`; enact the change set and adopt the controlled-document revisions (section 4) |
| `REJECTED`, `SIGNER_REJECTED` | Number cancelled with the signer's reason (R2); decree back to `draf` with the reason shown; the change set's signature step recorded as returned (A2) |
| `REJECTED`, `HOLDER_ENDED` or `TERM_ENDED` | New submission round to the next holder: the decree keeps its number (the document did not change), re-rendered with the new signer's name, new external reference |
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

All required, no defaults; the application does not start without them. The API key and secret live in the installation repository's secrets (ADR-0002).

## 3. Rendering (DEC-17, R1)

The template is `naskah/keputusan.typ` in this repository's resources, with a generic letterhead `naskah/kop/` (invented institution, placeholder logo). At startup both are copied to a working directory; `tatakelola.naskah.kop` names the letterhead directory to use, required, no default. Development and tests point it at the generic one; the installation repository supplies the institution's own `kop/` (`kop.typ` and its images) with the same entry function `kop(isi)`. A missing directory or a missing `kop.typ` stops the startup.

Rendering writes the decree as JSON (`data.json`) next to the template and runs `typst compile --root <dir> --input data=data.json keputusan.typ out.pdf`, then `typst eval` for the signature box. The template places the box with `metadata` labelled `<ttd>` carrying `here().page()` and `here().position()`; the application converts the top-left position to Tawqi's bottom-left `signaturePlacement`. The box therefore follows the text wherever the signature block lands, rather than sitting at fixed coordinates the text could overrun.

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

`pembaca_keputusan (keputusan_id, jenis, sasaran_id, ditambahkan_oleh, ditambahkan_pada, alasan)`, insert-only: `jenis` in `semua_pegawai`, `jabatan`, `unit`, `orang`. Submission is refused while a decree has no reader row (`pembaca_wajib`); there is no default.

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

After the import, `/keputusan/tautan` lists Module 1 change sets whose `keterangan_dasar` contains an imported decree's number text, each with the candidate decree; the administrator confirms or rejects each match, and a confirmation sets the change set's `keputusan_id` through Module 1's interface.

## 8. Reconciling with Tawqi (DEC-51)

`/keputusan/tawqi` reads `GET /positions` and compares, for each position with a Tawqi code, Tawqi's `holder.email` with the email of the person exercising the position today here:

| Case | Shown as |
|---|---|
| Holder here, none in Tawqi | New holder not yet appointed in Tawqi |
| Holder in Tawqi, none here, or a different person | Holder in Tawqi to be ended (listed first, the dangerous case of Module 1 review R12) |
| Same person, `activated: false` | Waiting for activation; decrees of that issuer cannot be submitted |
| Position in Tawqi without a code here, or the reverse | Code mismatch |

## 9. Tests without a real Tawqi

The tests run against a stand-in Tawqi inside the test application context: a controller under `/uji-tawqi/api/v1` that implements the calls this module makes, keeps submissions in memory, and lets a test sign or reject a document, which sends the webhook with a correct HMAC to the application. Its own security chain admits it; it exists only in test sources. The real contract is checked against Tawqi's staging installation by hand before go-live (Tawqi developer guide, Testing).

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
| `/keputusan/baru`, `/keputusan/{id}/ubah` | Administrator | Draft: issuer, subject, classification, budget flag, parts, clauses, attachments, change set, relations, controlled documents, readers |
| `/keputusan/{id}/pratinjau` | Administrator | The PDF as it would be rendered, marked as a draft |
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
| `pengajuan_tawqi` | One submission round to Tawqi |
| `kiriman_tawqi` | Webhook deliveries received, by delivery ID |
| `asal` | `diterbitkan`, `eksternal`, `arsip` |
| `menyangkut_anggaran` | The decree concerns the budget (acting policy) |
