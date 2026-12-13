# Quality cycle API: guide for agents

Reading standards, audits, checklists, answers, findings, RTM inputs and decisions, and the cycle report (QC-72); entering the standards book in force (QC-80) and past cycles as they happened (QC-81). The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`: read the documents, resolve ids by lookup, show the person what you read and wait for confirmation, then submit. Every path below is under `/api/v1/mutu`.

The token acts as its person. Standards, audit plans, checklists, counts, surveys, and the cycle report are open to every employee. Audit reports, findings, RTLs, monitoring judgments, and RTMs are read by the officials and recorders of the unit and of the units above it, the audit team for its auditees, the Ketua and Wakil Ketua, whoever carries `penjaminan_mutu`, and the administrator (Module 13, UI-30). The owner of a follow-up also reads the finding behind it. Before a report is final, only the auditee's head, its audit team, `penjaminan_mutu`, and the administrator read it. To anyone else a closed record answers `404`, a list leaves it out, and a reference to it gives its kind and number only. Writing follows the rights of the pages (design B7): standards, audit plans, checklists, surveys, monitoring judgments and RTM records by the administrator and whoever carries `penjaminan_mutu`; findings by the auditee's auditors; RTLs by the auditee's head. For an archive audit quality assurance records findings, reports and RTLs. Another token is refused with `422` and the rule code.

A standards book is a plan of kind `standar` (design B1): plans, versions, indicators, targets, and findings are read and written through `docs/api/strategi.md`. This API adds the standards, their statements with the ABCD parts, references, revision reasons, and the Yayasan approval.

## Entering the standards book in force (QC-80)

Record the adopting decree and the Yayasan approval first through the decrees import (`asal: arsip` or `eksternal`, status `dicatat`) and keep their ids.

1. `POST /api/v1/strategi/rencana` with `{jenis: "standar", unitId: <institution>, kode, judul, mulai: null, sampai: null, arsip: true}`: the answer is the id of the first draft.
2. `POST /standar/{versi}/standar` for each standard, then `POST /standar/{versi}/butir` for each statement under it. Take codes from the audit's usage (`A.6`, `A.6.3`) where the book gives none.
3. `POST /pernyataan/{id}/rujukan` for the regulation or accreditation item a statement cites.
4. Indicators and targets through the Strategy API, as for any plan. Leave out what the book does not state; it shows as findings.
5. `POST /standar/{versi}/yayasan` with the Yayasan decree's id, then `POST /api/v1/strategi/versi/{id}/arsip` with the adopting decree's id.

## Recording a past audit (QC-81)

1. `POST /audit` with `arsip: true`; `POST /audit/{id}/auditi` for each unit; `POST /auditi/{id}/auditor` for each auditor (the independence rule is not applied to an archive audit).
2. `POST /audit/{id}/arsip`: the plan is recorded as approved and an AMI activity is registered per unit (`asal: arsip`).
3. `POST /auditi/{id}/temuan` for each finding, then `POST /auditi/{id}/final` with the report's date: findings still proposed are recorded as accepted.
4. `POST /temuan/{id}/rtl` with the action and due date the report gave. The category's maximum is not applied to history. Findings with no closure record stay open until their owners close them.
5. An RTM: `POST /rtm` with `kegiatan.asal: "arsip"`, `POST /rtm/{id}/putusan` per decision, `POST /rtm/{id}/temuan` per decision on a finding.

## Endpoints

| Method and path | Does |
|---|---|
| `GET /standar/{versi}` | Standards and statements of a version: kind, parent, group (`sn_dikti`, `melampaui`), ABCD parts, references, revision reasons |
| `POST /standar/{versi}/standar` | `{kode, teks, urutan, kelompok}` |
| `POST /standar/{versi}/butir` | `{indukKode, kode, teks, urutan, abcd: {audience, behavior, condition, degree}}` |
| `POST /pernyataan/{id}/rujukan` | `{jenis, rujukan}`; `jenis`: `regulasi`, `akreditasi` |
| `POST /pernyataan/{id}/alasan` | `{rujukan, catatan}`: what moved a changed statement in a draft revision (QC-60), e.g. `temuan:<id>`, `tindak_lanjut:<id>`, `kegiatan:<id>` |
| `POST /standar/{versi}/yayasan` | `{keputusan}`: the Yayasan approval, an external decree |
| `GET /audit` | Audit plans |
| `GET /audit/{id}` | `{audit, auditi, butir, konsolidasi}`; `konsolidasi` counts findings per category, unit and standard, outcomes per kind, standards in scope with no checklist item, good practice, closure |
| `GET /auditi/{id}` | `{auditi, tim, jawaban, temuan}` |
| `GET /temuan?audit=&unit=&kategori=` | Findings of final reports with their RTL and its status |
| `POST /audit` | `{kode, tahunAkademik, tujuan, rencanaStandarKode, tinjauanMulai, tinjauanSampai, arsip}` |
| `POST /audit/{id}/auditi` | `{unitId, mulai, selesai, standar: [kode], tempat, moda}` |
| `POST /auditi/{id}/auditor` | `{orang, peran}`; `peran`: `ketua`, `anggota` |
| `POST /audit/{id}/butir` | `{kode, pernyataanKode, pertanyaan, jenisBukti, pencari, parameter, uraianBukti}`; `jenisBukti` `aplikasi` with `pencari` and `parameter` (JSON text), or `unggah` with `uraianBukti`. Searches: `kegiatan_lengkap {"jenis": [...]}`, `keputusan_berlaku {"tentang": "..."}`, `dokumen_revisi_terkini {"kode": "SOP-AK-01"}`, `tindak_lanjut_audit_lalu_selesai {}` |
| `POST /audit/{id}/keputusan-tim` | `{keputusan}`: the decree appointing the team |
| `POST /audit/{id}/arsip` | Records an archive audit as approved |
| `POST /auditi/{id}/temuan` | `{pernyataanKode, kategori, kondisi, akarPenyebab, akibat, rekomendasi, bukti}`; a nonconformity needs the last three, an observation a recommendation, good practice none |
| `POST /auditi/{id}/final` | `{tanggal}`: an archive auditee's report |
| `POST /temuan/{id}/rtl` | `{tindakan, tenggat}` |
| `POST /survei` | `{kegiatan, survei: {kelompok, periode, populasi, responden}}`; no response or respondent is stored (QC-40). Indexes are realizations through the Strategy API |
| `GET /rtm`, `GET /rtm/{id}` | RTMs; one RTM with its inputs (live until frozen), decisions, and decisions on findings |
| `POST /rtm` | `{kegiatan, tinjauanMulai, tinjauanSampai}` |
| `POST /rtm/{id}/bekukan` | Freezes the inputs now |
| `POST /rtm/{id}/putusan` | `{uraian, jabatan, tenggat, menjawab}`; `menjawab` a reference |
| `POST /rtm/{id}/temuan` | `{temuan, putusan, tenggatBaru, catatan}`; `putusan`: `terima_rtl`, `perpanjang` (with `tenggatBaru`), `eskalasi` |
| `GET /siklus?tahun=2026/2027` | The cycle report: per PPEPP stage the records of the academic year, and the stages with none |

`kegiatan` in a body is `{unitId, judul, mulai, selesai, tempat, moda, penanggungJawab, peserta, asal, alasanTerlambat}`, the fields of an activity (Module 5).
