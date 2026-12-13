# Reference data API: guide for agents

Drafting sheets of reference data (Module 14, RUJ-01 to RUJ-07) through the agent API. The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`: read the source, resolve ids by lookup, show the person what you read and wait for confirmation, then submit.

A sheet holds figures a unit declares on a date, such as the number of computers in a laboratory. It is published by the signature of the unit's head on the memo made from it, or by that head confirming a document that existed already. **An agent drafts; a person publishes**: sending the memo for signature and confirming a source are done on the pages.

The token's owner must be allowed to record for the unit: its officials, its recorders, or those of the units above.

## Endpoints

Paths below `/api/v1/data-rujukan`.

| Method and path | Does |
|---|---|
| `GET /?cari=` | The latest published sheet of every topic; `cari` matches the topic, the unit, or a line |
| `GET /lembar/{id}` | One version with its lines; a draft answers 404 `lembar_tidak_ada` to anyone who does not work on it |
| `GET /unit/{unit}/topik` | The topics of a unit with the latest version of each |
| `POST /unit/{unit}/topik` | Starts a topic: `nama` |
| `POST /topik/{id}/lembar` | Starts the next version: `perTanggal`. Labels and units of measure are copied from the last published one, values are empty |
| `PUT /lembar/{id}` | Replaces `perTanggal` and all lines: `baris`, each `label`, `nilai`, `satuan`, `keterangan` |
| `POST /lembar/{id}/memo` | Drafts the memo, or updates its draft: `tempat`, `klas`, and `kegiatanId` (null registers an activity). Answers the id of the document; a person previews and submits it at `/kegiatan/naskah/{id}` |

States of a version (`status`): `draf`, `menunggu_tanda_tangan`, `terbit`, `sumber_gugur` (its memo was revoked, or its source is no longer in force).

## Rules you will meet

| Rule | Meaning |
|---|---|
| `bukan_perekam_unit` | The token's owner does not record for that unit |
| `lembar_draf_tunggal` | The topic has a version that is not published yet; continue that one |
| `lembar_menunggu_tanda_tangan`, `lembar_sudah_terbit` | The lines are closed; a published version is replaced by a new one |
| `lembar_data_pribadi` | A line holds a 16-digit number or an email address. Never put names, identity numbers, or contacts in a sheet: names are not detected |
| `lembar_nilai_wajib` | A value is empty when the memo is made |
| `lembar_tanggal_sah` | The date of the data is empty or after today |
| `unit_tanpa_kepala`, `kepala_bukan_penerbit` | Nobody can sign for the unit; organization data or the register must be completed first |

Never fill a value you did not read in the unit's own source, and never carry over the earlier version's value without the person confirming it on the new date.
