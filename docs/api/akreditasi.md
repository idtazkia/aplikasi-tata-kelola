# Accreditation API: guide for agents

Loading an accreditor's instrument, opening batches and rounds, citing evidence, recording stages, findings and decisions, and exporting packages (Module 10). The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`: read the documents, resolve ids by lookup, show the person what you read and wait for confirmation, then submit. Every path below is under `/api/v1/akreditasi`.

The token acts as its person. Instruments, batches, stages, and decisions are open to every employee. In `GET /pengajuan/{id}` the fields `butir`, `perkiraan`, and `temuan`, and in `GET /gelombang/{id}` the field `butirInstitusi`, are `null` for whoever does not read them: they are for the program's head, the Ketua and Wakil Ketua, whoever carries `penjaminan_mutu`, the administrator, and the owners of evidence cited in the round (Module 13, UI-36). Packages are read by the program's head, `penjaminan_mutu`, and the administrator; to anyone else they answer `404`. Writing follows the pages (design section 4): the administrator and whoever carries `penjaminan_mutu` do everything here; a program's head cites and withdraws evidence on the program items of the program's round. Another token is refused with `422` and the rule code.

Accepting or returning an item, scoring an indicator, and giving a document its zone are a person's judgment. They have no endpoint: the person does them on the pages. Readiness is never written; it is computed from the cited records each time it is read.

## Recording a round

1. The accreditor must be on the list of Module 6, and each indicator named in `figur` must exist in Module 8.
2. `POST /instrumen`, once per instrument version. The answer to a faulty one names every fault.
3. `POST /gelombang` with the review period and, for each indicator whose `kunci` is `pita`, the period of its figure. A figure per academic year or semester can be recorded only once that year's academic calendar is (Module 7).
4. `POST /gelombang/{id}/pengajuan` for each program. The institution-wide items belong to the batch and are cited once.
5. `GET /pengajuan/{id}` lists the items with their ids. `GET /isian/{id}` adds what the item's search finds (`saran`).
6. Resolve each document to the record that holds it: a decree, an activity's evidence, a controlled document. A document with no record is not cited; report it to the person, who records it first.
7. `POST /isian/{id}/bukti` per record. Where no evidence exists because no cycle has run, `POST /isian/{id}/absen` with the reason the person gives.
8. Stages, findings, and follow-ups; then the decision, recorded in Module 6 first (`docs/api/prodi.md`). Cite all evidence before the decision: it closes the evidence of the round.

## References accepted as evidence

`keputusan`, `kegiatan`, `bukti`, `naskah`, `nomor`, `dokumen`, `versi`, `pernyataan`, `temuan`, `tindak_lanjut`, `audit`, `prodi`, each `<kind>:<id>`, and `indikator:<kode>:<periode>`. The token's person must be allowed to read the record's files.

## Endpoints

| Method and path | Does |
|---|---|
| `GET /instrumen`, `GET /instrumen/{id}` | Instruments; one with criteria, rank thresholds, indicators, items |
| `POST /instrumen` | `{kode, versi, lembaga, nama, jenjang, skema, skor_maks, sumber, peringkat: [{nama, batas, termasuk}], kriteria: [{kode, nama}], indikator: [{kode, kriteria, teks, kunci, bobot, figur, pita}], butir: [{nomor, indikator, sub_kriteria, bukti, lingkup, jenis_bukti, pencari, parameter}]}`. `kunci`: `pita`, `terpenuhi`, `rubrik`. `pita`: `[{skor, min, min_termasuk, maks, maks_termasuk}]`, one bound may be absent. `lingkup`: `institusi`, `prodi`. `jenis_bukti`: `aplikasi` with `pencari` and `parameter`, or `luar`. Leave `bobot` out when the instrument states no weight; the total is then not computed |
| `POST /butir/{id}/pernyataan` | `{rencana, pernyataan}`: codes of the plan or standards book and the statement that answers the item |
| `GET /gelombang`, `GET /gelombang/{id}` | Batches; one with its rounds and institution-wide items |
| `POST /gelombang` | `{kode, instrumen, mulai, sampai, periodeFigur: {<indicator code>: <period>}}` |
| `POST /gelombang/{id}/pengajuan` | `{unit}`: a program or the institution |
| `GET /pengajuan/{id}` | `{pengajuan, tahap, butir, perkiraan, temuan}`. `butir[].status`: `tanpa_bukti`, `belum_final`, `ditinjau`, `diterima`, `dikembalikan`, `absen`. `perkiraan` is an estimate; `total` is null with the reasons in `kurang` |
| `PUT /pengajuan/{id}/tahap/{tahap}` | `{tanggal, kegiatan}`; `tahap`: `pendaftaran`, `penyerahan`, `asesmen_kecukupan`, `asesmen_lapangan` |
| `POST /pengajuan/{id}/temuan` | `{tahap, kriteria, uraian}` |
| `POST /temuan/{id}/tindak-lanjut` | `{tindakan, jabatan, tenggat}`: a follow-up of the stage's activity, which the stage must name |
| `POST /pengajuan/{id}/keputusan` | `{akreditasi}`: the decision's id in Module 6 |
| `GET /isian/{id}` | `{butir, saran}` |
| `POST /isian/{id}/bukti` | `{rujukan}` |
| `POST /isian/{id}/lepas` | `{rujukan}`: withdraws a citation |
| `POST /isian/{id}/absen` | `{alasan}` |
| `GET /pengajuan/{id}/paket` | Packages of a round |
| `POST /pengajuan/{id}/paket` | Exports a package; refused while an accepted document has no zone |
| `GET /paket/{id}` | The index: criteria, items, documents, files with address, zone, and SHA-256 |
| `GET /paket/{id}/selisih` | Files added, removed, and changed since the previous package |
| `GET /paket/{id}/berkas` | The zip: `indeks.json`, `publik/`, `terbatas/` |
