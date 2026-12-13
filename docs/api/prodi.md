# Study programs API: guide for agents

Entering the study-program archive (PRG-60) through the agent API. The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`: read the documents, resolve ids by lookup, show the person what you read and wait for confirmation, then submit. Only the administrator of organization data records programs; another person's token is refused with `422` and rule `bukan_admin_organisasi`.

## Order of entry

The stage of a program is a history of changes, each resting on its document, so documents come first:

1. **Decrees** (permit, change of name, closure, accreditation decisions) are recorded as external decrees in the Decrees module; keep their ids.
2. **Refusal letters** are recorded in the agenda of incoming documents (Register); keep their ids.
3. **Units**: a program operating since its permit has its unit in the organization tree (Module 1), founded on the permit's effective date. Look it up with `GET /unit?cari=`.
4. Then the program, its names, submissions, outcome, and accreditation, below.
5. **Dossier files** of a proposal are evidence of its dossier activity (`kegiatanUsulanId` in the program's record), attached with `POST /kegiatan/{id}/bukti` as in the activities guide.

## Endpoints

| Method and path | Does |
|---|---|
| `GET /prodi?tanggal=` | Programs recorded by that date: name then, stage, head, accreditation in force and its end |
| `GET /prodi/{id}` | The record: stage timeline with documents, names, submissions and revisions, accreditation history, closure |
| `GET /lembaga-akreditasi` | Accreditor codes |
| `POST /lembaga-akreditasi` | `{kode, nama, mulai}`: an accreditor, before the first decision that names it. `kode` in lower case with underscores, e.g. `ban_pt` |
| `POST /prodi/usulan` | A proposal: level, name, degree, cluster, planned parent, holding unit, person in charge, team. Creates its dossier activity; stage `usulan` |
| `POST /prodi/terpasang` | A program operating at installation: level, name, degree, cluster, its unit, its permit decree, the permit's effective date; stage `beroperasi` |
| `POST /prodi/{id}/nama` | A name, degree title, and cluster from a date, with the decree that set them |
| `POST /prodi/{id}/pengajuan` | A submission through a portal (`siaga`) with the portal's id and date; stage `diajukan` |
| `POST /prodi/pengajuan/{id}/revisi` | A revision request: received, what it asks, deadline |
| `POST /prodi/revisi/{id}/jawab` | Its answer: date and summary |
| `POST /prodi/{id}/ditolak` | The refusal, with its letter from the agenda; stage `ditolak` |
| `POST /prodi/{id}/beroperasi` | The permit took effect: the unit founded for it and the permit decree; stage `beroperasi` from the decree's effective date |
| `POST /akreditasi` | An accreditation decision of a program's unit or the institution's unit: accreditor, number, rank as printed, valid from and until, its decree, and the decision it replaces |
| `POST /prodi/{id}/penanggung` | The accreditor responsible for the program from a date |

## Rules you will meet

| Rule | Meaning |
|---|---|
| `tahap_urutan` | The stage does not follow the last one (usulan → diajukan → beroperasi or ditolak; ditolak → diajukan; beroperasi → penutupan → ditutup). A program at installation starts at `beroperasi` |
| `tahap_tanggal_keputusan` | `beroperasi` and `penutupan` start on their decree's effective date |
| `program_unit_tanggal_izin` | The program's unit must be founded on the permit's effective date |
| `akreditasi_bukan_prodi_atau_institusi` | Only a program with a unit, or the institution, is accredited |
| `akreditasi_menggantikan_unik` | A decision is replaced at most once |

## Worked example: Sistem Informasi at installation

```
GET /api/v1/unit?cari=SI                       → [{"id": "0194…51", "nama": "Sistem Informasi [SI]"}]
POST /api/v1/prodi/terpasang
{"jenjang": "S1", "nama": "Sistem Informasi", "gelar": "S.Kom.", "rumpun": "Ilmu Komputer",
 "unitId": "0194…51", "keputusanIzin": "0195…a0", "mulai": "2023-08-01"}
→ 201 {"id": "0195…c1"}

POST /api/v1/akreditasi
{"unitId": "0194…51", "lembaga": "lam_informatika_contoh", "nomor": "090/SK/LAM/2024", "peringkat": "Akreditasi Minimum",
 "mulai": "2024-07-01", "sampai": "2029-06-30", "keputusanId": "0195…a2", "menggantikan": null}
→ 201 {"id": "0195…d1"}

POST /api/v1/akreditasi
{"unitId": "0194…51", "lembaga": "lam_informatika_contoh", "nomor": "296/SK/LAM/2026", "peringkat": "Baik",
 "mulai": "2026-06-26", "sampai": "2027-12-31", "keputusanId": "0195…a3", "menggantikan": "0195…d1"}
→ 201 {"id": "0195…d2"}
```

The numbers above are invented. The second decision replaces the first explicitly, as the decree says; from 26 Jun 2026 the first is no longer in force although its own period has not ended.
