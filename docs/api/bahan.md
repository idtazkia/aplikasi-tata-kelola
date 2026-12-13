# Interview material API: guide for agents

Composing drafts of interview material (Module 14, RUJ-20 to RUJ-27) through the agent API. The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`. Applications such as the academic system read published material through `docs/api/integrasi.md` instead.

**An agent drafts; a person publishes.** Publishing, starting a replacement, and withdrawing are done on the pages (`/bahan/{id}`). Only quality assurance and the administrator of organization data compose.

## Endpoints

Paths below `/api/v1/bahan`.

| Method and path | Does |
|---|---|
| `GET /terbit` | Published material the token's owner may open |
| `GET /{id}` | One published material with its text; 404 `bahan_tidak_ada` when the owner may not open it |
| `POST /draf` | Starts material: `keperluan` (`audit:<id>` or `akreditasi:<id>`), `kelompok` (`tendik`, `dosen`, `mahasiswa`), `programId` (null exactly for `tendik`), `unitId` (list; staff only, empty for every unit), `judul`, `kegiatan`, `mulai`, `selesai` |
| `GET /{id}/draf` | The draft with its parts and items. `halangan` says what keeps it from being published, or is null |
| `PUT /{id}/draf` | Replaces all parts: `bagian`, each `judul` and `butir` |

Items (`butir`) have `jenis`, `rujukan`, `unitId`, `periode`, and `teks`; leave out what the kind does not use:

| `jenis` | Fields |
|---|---|
| `lembar` | `rujukan`: `lembar:<id>`, from `GET /api/v1/data-rujukan` |
| `vmts` | `unitId`: the institution or the program's unit |
| `indikator` | `rujukan`: the code of the indicator; `unitId`; `periode` |
| `survei` | `rujukan`: `kegiatan:<id>` of the survey; `teks`: the follow-up it led to, optional |
| `dokumen` | `rujukan`: `dokumen:<id>` of a controlled document |
| `temuan` | `rujukan`: `temuan:<id>` or `temuan_asesmen:<id>`; `teks`: the finding and what was done, worded for the reader |
| `teks` | `teks` |

## Rules you will meet

| Rule | Meaning |
|---|---|
| `bukan_penjaminan_mutu` | The token's owner does not compose material |
| `bahan_sudah_terbit` | There is no draft; a person starts a replacement on the page |
| `bahan_program_kelompok` | Material for lecturers or students names a program, material for staff does not |
| `butir_bahan_isi` | An item lacks a field of its kind, or has one its kind does not use |

The material states facts and their sources. Do not write model answers, names, or other personal data, and do not copy the text of a finding: the readers may not read the audit.
