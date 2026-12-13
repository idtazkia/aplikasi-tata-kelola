# Activities API: guide for agents

An AI agent (Claude Code or another) records activities and their evidence on behalf of one person, through that person's API token (ACT-80 to ACT-83). The agent reads the documents; the application never reads a file's text. The agent never writes to the database.

Machine-readable description: `GET /api/v1/openapi.json`.

## Workflow

1. **Read the file.** Open the PDF or photo and read what it states: date, number, signatories as printed, what happened, who attended.
2. **Resolve ids by lookup.** Never guess an id. Units: `GET /unit?cari=`; positions: `GET /jabatan?cari=`; employees: `GET /orang?cari=`; codes: `GET /jenis-kegiatan`, `GET /jenis-artefak`. Check whether the activity is already recorded: `GET /kegiatan?unit=&dari=&sampai=`.
3. **Show the reading to the person and wait.** List the fields to be sent, the ids with their names, and anything uncertain (an unreadable signature, a missing date). Send nothing before the person confirms.
4. **Submit the record**, then **upload the original** with its content.
5. **Report** the ids returned, and every refusal with its `aturan` and `pesan`.

A document that still holds placeholders, or one whose signatures are missing, is uploaded with `"akhir": false`: it stays a draft and the activity stays incomplete. Do not mark it final.

## Conventions

- Base path `/api/v1`. Header `Authorization: Bearer <token>`; the person makes the token at `/akun/token`. The token acts with the person's rights on the day of each request, no more.
- JSON field names as in the OpenAPI description; dates `YYYY-MM-DD`; ids are UUIDs.
- Every field is stated. There are no defaults: an absent required field is refused.
- Errors: always `{"aturan": "<rule code>", "pesan": "<message in Indonesian>"}`.

| Status | Meaning |
|---|---|
| 201 | Created; body `{"id": "..."}` |
| 204 | Done |
| 400 | Malformed request or missing field |
| 401 | Token missing, unknown, revoked, or expired; or its person may no longer act |
| 404 | No such record |
| 422 | Refused by a rule; `aturan` names it. Same rules and codes as the pages |

## Endpoints

| Method and path | Does |
|---|---|
| `GET /unit?cari=` | Units whose name or code contains the text |
| `GET /jabatan?cari=` | Positions whose name or code contains the text |
| `GET /orang?cari=` | Employees whose name or email contains the text |
| `GET /jenis-kegiatan` | Activity types in force today |
| `GET /jenis-artefak` | Artefact kinds in force today |
| `GET /kegiatan?unit=&dari=&sampai=&jenis=` | Activities of a unit overlapping the period |
| `GET /kegiatan/{id}` | The record: sources, artefacts, evidence (only if the person may read it), follow-ups, corrections |
| `POST /kegiatan` | Register an activity (`Daftar`) |
| `PUT /kegiatan/{id}` | Edit an activity that has not started (`Daftar`) |
| `POST /kegiatan/{id}/koreksi` | Correct `unit_id`, `jenis`, `mulai` or `selesai` of a started activity, with a reason |
| `POST /kegiatan/{id}/batal` | Cancel, with a reason |
| `POST /kegiatan/{id}/bukti` | Upload a file: multipart `berkas` (the original) and `data` (JSON `Lampiran`) |
| `POST /kegiatan/{id}/rujukan` | Attach a number, decree, or agenda entry of this application by id |
| `POST /bukti/{id}/final` | Mark an uploaded draft final, with its content (`Isi`) |
| `POST /kegiatan/{id}/tindak-lanjut` | Record a follow-up: description, owner position, due date |
| `POST /tindak-lanjut/{id}/tutup` | Close a follow-up with a note and the reference that carried it out (`kegiatan:<id>`, `keputusan:<id>`, `dokumen:<id>`) |
| `POST /tindak-lanjut/{id}/buka` | Reopen a follow-up closed in error, with a reason |
| `GET /status?rujukan=` | Current state of any reference; of a record the token's person may not read, its kind and number, with `keadaan` null (`kegiatan:`, `bukti:`, `tindak_lanjut:`, `keputusan:`, `nomor:`, `dokumen:`) |
| `GET /openapi.json` | This API's description |

`Daftar.asal` is `dicatat` for an activity recorded now, `arsip` for one entered from the archive (administrator only); `rekonstruksi` is `true` only for an archive activity whose existence is inferred from a stand-alone file. An activity registered after its start date needs `alasanTerlambat`.

A document is marked final only with its content: `tanggal`, `penandatangan` and `ringkasan` as read from the file, and `nomor` when one is printed. Photos and recordings are final when uploaded.

## Worked example: a berita acara of an LPM meeting

The person hands over `ba-rapat-lpm-2027-01-08.pdf`.

The agent reads it: Berita Acara Rapat Koordinasi SPMI, number `001/BA-LPM/PM/STMIK-TZK/2027`, held 8 January 2027 in Ruang Rapat 1, signed by the Kepala LPM and the Sekretaris LPM, five attendees named.

Lookups:

```
GET /api/v1/unit?cari=LPM                → [{"id": "0194…a1", "nama": "Lembaga Penjaminan Mutu [LPM]"}]
GET /api/v1/jenis-kegiatan               → [… {"kode": "rapat", "nama": "Rapat"} …]
GET /api/v1/orang?cari=Fajar             → [{"id": "0194…b7", "nama": "Fajar Kepala LPM"}]
GET /api/v1/kegiatan?unit=0194…a1&dari=2027-01-08&sampai=2027-01-08   → []
```

The agent shows the person: unit LPM, type rapat, 8 January 2027, Ruang Rapat 1, offline, person in charge Fajar Kepala LPM, five participants (with their ids), and the content it will record. The person confirms.

```
POST /api/v1/kegiatan
{"unitId": "0194…a1", "jenis": "rapat", "judul": "Rapat Koordinasi SPMI",
 "mulai": "2027-01-08", "selesai": "2027-01-08", "tempat": "Ruang Rapat 1", "moda": "luring",
 "uraian": null, "penanggungJawab": "0194…b7", "peserta": ["0194…b7", "…"], "dasar": [],
 "alasanTerlambat": "Dicatat dari berkas sesudah rapat", "asal": "dicatat", "rekonstruksi": false}
→ 201 {"id": "0195…c3"}

POST /api/v1/kegiatan/0195…c3/bukti   (multipart)
  berkas = ba-rapat-lpm-2027-01-08.pdf
  data   = {"jenisArtefak": "berita_acara", "akhir": true,
            "isi": {"tanggal": "2027-01-08", "nomor": "001/BA-LPM/PM/STMIK-TZK/2027",
                    "penandatangan": "Fajar Kepala LPM; Dewi Sekretaris LPM",
                    "ringkasan": "Rapat menyepakati jadwal AMI semester genap dan pembagian auditor."},
            "menggantikan": null}
→ 201 {"id": "0195…d9"}
```

A refusal, for example uploading before the agent has the person's recording right:

```
→ 422 {"aturan": "bukan_perekam_unit", "pesan": "Anda tidak berhak mencatat kegiatan unit Lembaga Penjaminan Mutu."}
```

The agent reports this to the person and stops; it does not retry with other values.
