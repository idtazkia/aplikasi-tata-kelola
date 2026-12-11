# Strategy API: guide for agents

Reading plans, links, indicators, realization, and findings, filing suspected findings (STR-15), and entering the institution's current documents as they are (STR-60). The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`: read the documents, resolve ids by lookup, show the person what you read and wait for confirmation, then submit. Every path below is under `/api/v1/strategi`.

The token acts as its person. Reading is open to every employee. Writing follows the rights of the pages (design A7): institution plans and indicators by the administrator of organization data and whoever carries `perencanaan`; a program's VMTS and a unit's Renop by the head of that unit; suspected findings by the maintainers of the plan concerned and whoever carries quality assurance; a realization by the indicator's person in charge, the head of the unit reported, or the administrator. Another token is refused with `422` and the rule code.

## Reviewing a chain

The application finds what a query can find (missing links, stale links, dates outside the period, conflicting targets, targets an aggregate cannot reach, targets against the indicator's direction, indicators without a method, missing realization, plan lines without activity) and returns it from `GET /temuan?versi=`. Judgment is the agent's: whether a lower statement serves the higher one it cites, whether two statements contradict, whether a document outside the application copies a statement faithfully (STR-16). File each judgment with `POST /dugaan`; a person accepts or dismisses it on the findings page. A dismissal holds until a text it names changes. Do not file what `GET /temuan` already reports.

1. `GET /rencana` for the plans and the ids of their versions in force and drafts.
2. `GET /versi/{id}` for each version: statements, links with their contribution statements, indicators cited, targets, findings, and the suspected findings already filed on it.
3. `GET /pernyataan/{id}/jejak` to follow a statement up to the vision and down to plan lines, indicators, and activities.
4. `POST /dugaan` for each judgment, naming its subjects.

## Entering the current documents

The documents in force when the application starts are recorded as they are, gaps included, without the adoption gate (STR-60). Record the adopting decree first through the decrees import (`asal: arsip` or `eksternal`, status `dicatat`) and keep its id.

1. `POST /rencana` with `arsip: true`: the answer is the id of the plan's first draft.
2. `POST /versi/{id}/pernyataan` for each statement, higher statements first.
3. `POST /pernyataan/{id}/turunan` for each link the document states. A link names the higher statement by plan code and statement code. Leave out links the document does not state; they show as findings.
4. `POST /indikator` for each indicator (with `isian.arsip: true` when the document gives no method), then `POST /versi/{id}/indikator` and `POST /versi/{id}/target`.
5. `POST /versi/{id}/arsip` with the decree's id: the version is in force from the decree's effective date.

## Endpoints

| Method and path | Does |
|---|---|
| `GET /rencana` | Plans: kind, unit, code, title, first and last year, ids of the version in force today and of the open draft |
| `GET /rencana/{id}/versi` | The versions of one plan with status, dates in force, and the decree or approval that adopted them |
| `GET /versi/{id}` | `{versi, pernyataan, turunan, indikator, target, temuan, dugaan}`. A link has `basi: true` when the higher statement's text changed or is gone in the version in force |
| `GET /temuan?versi=` | The findings of a version, computed now: `{jenis, rujukan, pesan, menghalangi}`. `menghalangi` findings block adoption |
| `GET /pernyataan/{id}/jejak` | `{pernyataan, rencanaKode, atas, bawah}`: the statements above and below, each with its depth, contribution, indicators with target and realization, and activities |
| `GET /indikator?tanggal=` | Indicators in force on the date |
| `GET /capaian?indikator=&unit=&periode=` | The realization of an indicator for a unit and period: `{nilai, peringkat, asal, rujukan, kurang, catatan}`. `kurang` lists child units whose value is missing for an aggregate |
| `GET /capaian/laporan?periode=&tanggal=` | Every target of the plans in force on `tanggal` for periods starting with `periode`, with realization and whether it is met |
| `GET /dugaan` | Suspected findings with their status; `status` reads `terbuka` again when a judged text changed |
| `POST /dugaan` | `{jenis, subjek, alasan}`. `jenis`: `duplikat`, `kontradiksi`, `tidak_sesuai`, `kontribusi_kosong`, `teks_berbeda`. `subjek`: references `pernyataan:<id>`, `turunan:<id>`, `indikator:<id>`. Filed with source `agen` |
| `POST /rencana` | `{jenis, unitId, kode, judul, mulai, sampai, arsip}`: a plan and its first draft. `mulai` and `sampai` are years, null for a VMTS; a Renop covers one year |
| `POST /versi/{id}/pernyataan` | `{jenis, kode, teks, urutan, jabatanId, mulai, selesai}` on a draft. A plan line (`butir`) needs its position in charge and dates; a RIP phase (`fase`) its dates |
| `POST /pernyataan/{id}/turunan` | `{atasRencana, atasKode, kontribusi}`: links a statement of a draft to a higher one |
| `POST /versi/{id}/indikator` | `{pernyataan, indikator, klasifikasi}`: cites an indicator as measuring a statement of the draft; `klasifikasi` is `iku` or `ikt` |
| `POST /versi/{id}/target` | `{indikatorKode, unitId, periode, nilai, peringkat}`: one of `nilai` (a number) or `peringkat` (the scale's name). Setting it again replaces it |
| `POST /versi/{id}/arsip` | `{keputusan}`: records the draft as adopted by a recorded archive or external decree |
| `POST /indikator` | `{mulai, isian}`. `isian`: `kode, nama, definisi, satuan, skalaKode, arah, metode, pengukur, parameter, sumberLuar, rujukanLuar, jenisPeriode, jabatanId, fungsi, agregasi, bobotIndikator, arsip`. Fields of another method are null |
| `POST /capaian` | `{indikator, unit, periode, nilai, peringkat, bukti, baseline}`: a reported realization; `baseline` (true for a starting value) is required; `bukti` lists references to records of this application. A file is attached on the indicator's page |

## Values

| Field | Values |
|---|---|
| Plan `jenis` | `vmts`, `rip`, `renstra`, `renop` |
| Statement `jenis` | VMTS: `visi`, `misi`, `tujuan`, `nilai`; RIP: `fokus`, `fase`; Renstra: `sasaran`, `program`; Renop: `butir` |
| `satuan` | `persen`, `jumlah`, `skor`, `peringkat` (with `skalaKode`, e.g. `akreditasi`) |
| `metode` | `hitung` (with `pengukur` and `parameter`), `lapor`, `aplikasi_lain` (with `sumberLuar`: `pddikti`, `sister`, `silincah`, `hris`; and `rujukanLuar`, e.g. `TI K2024 CPL-07`) |
| `pengukur` | `kegiatan_lengkap` `{"jenis": [...]}`, `kewajiban_tepat_waktu` `{"kode": [...]}`, `akreditasi_prodi`, `keputusan_berlaku` `{"tentang": "..."}` |
| `agregasi` | `jumlah`, `rata_tertimbang` (with `bobotIndikator`), `minimum`, `tidak_ada` |
| `jenisPeriode` and `periode` | `tahun` `2027`; `tahun_akademik` `2027/2028`; `semester` `20271`, `20272` |

Which statement kinds link to which, and on which level (the same plan, a higher plan, the parent unit's plan), is in the design, section 2. A link that breaks these rules is refused with `turunan_tingkat_sah`.
