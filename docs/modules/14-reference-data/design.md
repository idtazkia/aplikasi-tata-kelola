# Module 14: Reference data and interview material — design

Status: **written 13 Dec 2026**, on the requirements as reviewed (R1, R2). Built 13 Dec 2026. The SILINCAH side read the contract of section 5 as built and needs no change; its client is not built yet.

Package `id.ac.tazkia.tatakelola.bahan`; one migration per build step, the first `V2026.12.13.4__data_rujukan.sql`. No trigger, view, or stored procedure: rules are checked in Java inside the transaction, with plain constraints behind them.

## 1. Sheets (RUJ-01 to RUJ-07)

| Table | Columns |
|---|---|
| `topik_rujukan` | `id`, `unit_id`, `nama`; one name once per unit |
| `lembar` | `id`, `topik_id`, `nomor` (null until published), `per_tanggal`, `naskah_id` (the memo made from it), `sumber` (what the published values rest on, the memo included), `terbit_pada`. The activity is the memo's; who published is in the audit trail |
| `baris_lembar` | `lembar_id`, `urutan`, `label`, `nilai` (text), `satuan` (nullable), `keterangan` (nullable) |

**E1. One row of `lembar` is one version.** A topic has at most one unpublished version; `nomor` is given at publication. A published version and its lines never change (RUJ-04).

**E2. The state is computed, not stored**, so nothing has to tell this module what happened to the memo:

| State | When |
|---|---|
| `terbit` | `terbit_pada` is set and the source still stands |
| `sumber_gugur` | `terbit_pada` is set and the source was revoked or is no longer in force |
| `menunggu_tanda_tangan` | The memo waits for its signature |
| `draf` | Otherwise: no memo, a memo in draft, or one the signer rejected |

Lines are edited in `draf` only. A rejected memo therefore returns the sheet by itself, with the signer's reason.

**E3. The memo is an activity document** (Module 5), of a new template `memo_data`, as the academic calendar is (`IsiNaskah`). Its draft holds the id of the sheet, not a copy of the lines; the table is read from the sheet when the PDF is rendered, and the lines cannot change from then on. The signature publishes the sheet in the same transaction. This gives numbering, letterhead, Tawqi, rejection, a new holder, and revocation without new code, and the signed memo is evidence of the activity, which is what fulfils the yearly obligation (RUJ-11).

The activity is the one started from the obligation when there is one; otherwise the sheet registers one for the unit. The signer is the head position of the unit and nobody else (R1); a sheet of a unit whose head position is vacant waits, with the reason shown.

**E4. An existing source is confirmed by the head.** A sheet can rest on a decree in force, a signed activity document, final evidence, or the revision in force of a controlled document (RUJ-02). No signature covers the lines in that case, so the holder of the head position publishes it, not a recorder. `KeadaanBukti` (Module 10, C6) says whether the source is final.

**E5. Personal data** (RUJ-06). A line with a 16-digit number or an email address is refused. Names cannot be recognized; the form states the rule, and the signer answers for it.

**E6. Copying labels** (RUJ-05). The new version takes labels, units of measure, and order; values stay empty, with the earlier value and its date beside each field. Publication is refused while a value is empty.

`Rujukan` gains `lembar` (`/data-rujukan/lembar/`), final for Module 10 in state `terbit`, with the files of its source. A search `data_rujukan` (parameter: topic name) offers sheets to audit and accreditation items.

## 2. Asking for data (RUJ-10 to RUJ-12)

`permintaan_data`: `id`, `keperluan` (`audit:<id>` or `akreditasi:<id>`), `topik_id`, `tenggat`, `lembar_id`, `dibatalkan_pada`, `alasan_batal`. One topic once per occasion.

**E7. A request is answered by one named version.** Starting a version links every request of the topic that no published version answers, and a request made while a version is being drafted is linked to it. A request whose version lost its source returns to the unit. Quality assurance may also name a version already published, when its date is recent enough for the occasion; the unit then has nothing to do. The occasion keeps that version when a later one appears (RUJ-04).

The state of a request is *missing*, or the state of its sheet. Until `terbit` it stands in the to-do list (`SumberTugas`, kind *Mutu*) of the unit's head and recorders with its due date, and the unit is notified once when it is asked.

The yearly request before the internal audit is an obligation with the activity type that requires `memo_data`. It is installed as data; the code knows no activity type by name except the one in the setting of section 6.

## 3. Interview material (RUJ-20 to RUJ-27)

| Table | Columns |
|---|---|
| `bahan` | `id`, `keperluan`, `kelompok` (`tendik`, `dosen`, `mahasiswa`), `program_id` (null exactly for `tendik`), `ditarik_pada`, `ditarik_oleh`, `alasan_tarik` |
| `unit_bahan` | `bahan_id`, `unit_id`: only for `tendik`; none means every unit |
| `versi_bahan` | `id`, `bahan_id`, `nomor` (null until published), `judul`, `kegiatan` (what the reader sees as the occasion, such as *Asesmen lapangan*), `mulai`, `selesai`, `terbit_pada`, `terbit_oleh`, `isi` (jsonb, null until published), `berubah_diberitahukan` |
| `bagian_bahan` | `id`, `versi_id`, `urutan`, `judul` |
| `butir_bahan` | `id`, `bagian_id`, `urutan`, `jenis`, `rujukan` (a record, or the code of an indicator), `unit_id` (whose vision or figure), `periode`, `teks` |

**E8. The draft holds references; the published version holds text.** An item names a record. Publication turns every item into blocks and stores them in `isi`, which the pages and the API show as stored (RUJ-25). Kinds of item:

| `jenis` | Names | Becomes |
|---|---|---|
| `lembar` | A published sheet | One `fakta` per line; date and source of the sheet |
| `vmts` | The vision and mission in force of the institution or the program | `paragraf`, `daftar`; source is its decree |
| `indikator` | Indicator, period | `tabel`: target, result, unit of measure |
| `survei` | A survey, with the follow-up it led to in `teks` when there was one | `fakta`: number of respondents and response rate, then that text. The index is an `indikator` |
| `dokumen` | A controlled document | `fakta`: title, code and revision in force |
| `temuan` | An audit finding or an assessor's finding, with the wording for this material in `teks` | `paragraf` of that wording |
| `teks` | Nothing | `paragraf` |

**E9. What cannot be published**, each item named in one refusal: a sheet not in state `terbit`; a plan, document, indicator value, or indicator target that is absent; a survey below the minimum response of its group, or an indicator that cites one (the rule of the summary page); a finding without its own wording; a decree meant for named readers, which the whole group would see cited; a table with more than four columns (RUJ-48).

**E10. Changes are found by comparing.** The items of a published version are turned into blocks again and compared with `isi`, on the page when it is opened and once a day by a job. A difference, or an item that could no longer be published, notifies quality assurance once per version, and the page shows both values. A later valid version of a cited sheet counts as a change, and its values are the ones shown as current; the date of an indicator alone does not, since it moves every day until the period ends. Nothing in the other modules has to report a change. The material itself stays until quality assurance publishes a replacement.

**E11. A replacement is a new version of the same material** (RUJ-43). Its draft starts with the items of the one before, each sheet at its latest valid version, so that publishing it does not repeat the old figures. `nomor` is given at publication, so a discarded draft leaves no gap. Withdrawn material cannot be published again; a new one is composed.

**E12. Leaving view** (RUJ-24) is a comparison of dates when reading. No job ends a period, and no event is sent for it: the consumer has `selesai`.

## 4. Who reads and does what

| Who | Sheets | Material |
|---|---|---|
| Recorder of the unit, its head, units above | Draft, make the memo | |
| Head of the unit | Signs the memo; publishes on an existing source | |
| `penjaminan_mutu`, administrator of organization data | Ask, name a version | Compose, publish, replace, withdraw |
| Head of a program | | Reads the material for that program's lecturers and students |
| Every employee | Read published ones | Read published material for staff |

**E13. Material for lecturers and students is not open to every employee here.** A finding becomes readable by that group (RUJ-27), not by others. Employees who teach read theirs in SILINCAH.

New permissions: `LIHAT_DATA_RUJUKAN` (employee; menu *Cari*), `ISI_DATA_RUJUKAN` (recorder, head of unit; menu *Kerja*), `LIHAT_BAHAN` (employee; on top of the menu), `KELOLA_BAHAN` (quality assurance, administrator; reached from the audit or the accreditation round).

**Home page** (RUJ-26): above the to-do list, the published staff material whose period includes today. Material limited to units shows to those who hold a position in, or record for, one of those units or a unit below; the list page shows all of it.

## 5. Integration (RUJ-30 to RUJ-49)

`aplikasi` gains `baca_bahan`. Without it the two endpoints answer `izin_aplikasi_kurang`, and no event is written.

```http
GET /api/v1/integrasi/bahan-wawancara?tanggal=2027-01-25
GET /api/v1/integrasi/bahan-wawancara/{id}
```

The list gives each material without `bagian`; the second gives it whole:

```json
{
  "id": "01a3...", "versi": 2, "status": "terbit", "kelompok": "mahasiswa",
  "prodiId": "01a0...", "kodePddikti": "00000", "judul": "Bahan wawancara mahasiswa",
  "kegiatan": "Asesmen lapangan", "mulai": "2027-01-25", "selesai": "2027-02-05",
  "diterbitkanPada": "2027-01-24T09:00:00+07:00",
  "bagian": [
    {"judul": "Sarana", "blok": [
      {"tipe": "fakta", "label": "Ruang kuliah", "nilai": "12", "satuan": "ruang", "perTanggal": "2027-01-10",
       "sumber": {"judul": "Memo data sarana", "nomor": "003/MEMO-AUK/SP/STMIK-TZK/2027", "tautan": null}}
    ]}
  ]
}
```

- `status` is `terbit` or `ditarik`. Withdrawn material has `versi` of its last publication and `bagian: null`.
- Staff material answers 404: it is not offered (RUJ-30).
- `paragraf` carries `perTanggal` and `sumber`, as `fakta` and `tabel` do, null when it states no fact. A quoted vision needs its source too (RUJ-22).
- `daftar` is that of the document API: `penomoran`, `butir`.

**E14. `tautan` is given only for a file that is on the site**: a reference in the public zone that is in an exported package (Module 10, C9). A zone alone does not put a file there. It is worked out when the material is read, from the latest package of each round and the zone as it is then: the address of the site, a setting, followed by the address in the package.

**E15. Events go through the existing outbox.** `bahan` calls an interface `PengamatBahan` in the transaction that publishes or withdraws; `integrasi` implements it, as it does `PengamatOrganisasi`. The check on `peristiwa_aplikasi` that ties an event to a request is replaced, since these events have none. The body names the material under `bahan`, because the event has an `id` of its own, as `naskah` does for documents:

```json
{"id": "01a4...", "peristiwa": "bahan-wawancara.diganti", "waktu": "2027-01-26T09:00:00+07:00",
 "bahan": {"id": "01a3...", "versi": 2, "status": "terbit", "kodePddikti": "00000", "kelompok": "mahasiswa"}}
```

## 6. Settings

No defaults; the application does not start without them.

| Setting | Meaning |
|---|---|
| `tatakelola.bahan.jenis-kegiatan` | Activity type a sheet registers when no obligation started one |
| `tatakelola.bahan.situs-bukti` | Address of the accreditation site, for `tautan` |
| `tatakelola.bahan.jadwal-periksa` | Cron of the daily comparison, `-` turns it off |

## 7. Pages

| Path | Does |
|---|---|
| `/data-rujukan` | Published sheets by unit and topic; search |
| `/data-rujukan/unit` | For those who fill data: what is asked, the topics of their units, a new topic |
| `/data-rujukan/topik/{id}` | The versions of a topic, who asked for it, start a version |
| `/data-rujukan/lembar/{id}` | One version: lines, source, other versions, occasions that used it; make the memo, or name a source |
| `/data-rujukan/lembar/{id}/ubah` | Lines with the earlier values beside them |
| `/bahan/keperluan/{jenis}/{id}` | One occasion: requests with state and due date, material per group |
| `/bahan` | Material the reader may open |
| `/bahan/{id}` | As its group reads it; for quality assurance also the changes since publication |
| `/bahan/{id}/ubah` | Parts and items, preview, publish |

The occasion is reached from the page of the audit and of the accreditation round. Agents: `/api/v1/data-rujukan` drafts sheets and `/api/v1/bahan` composes drafts; publishing, withdrawing, and confirming a source are done by a person.

## 8. Build order

1. Sheets, memo, reference kind, requests, to-do list.
2. Material, publication, comparison, home page.
3. Endpoint, events, guide, OpenAPI, after the SILINCAH side has checked section 5.
