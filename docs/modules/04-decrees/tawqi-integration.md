# Tawqi integration: what each side must provide

Status: the Decrees module runs against the stand-in Tawqi (`TawqiUji`) only. This note lists what the real Tawqi installation needs before the integration phase, and the one gap on this application's side.

## Signers

A decree is signed by whoever exercises the issuing position on the day it is set (DEC-10), through the position's Tawqi code (ORG-07c).

| Issuer (register) | Position | Signs |
|---|---|---|
| `KET` | Ketua | Every decree of the Ketua; a Plt also signs, a Plh does not (review R4) |
| `SEN` | Ketua Senat | Every decree of the Senate |

Foundation decrees are signed outside this application and recorded as external decrees (DEC-40); they need nothing in Tawqi.

## Required in Tawqi

1. A position for each issuer above, with a code that is never changed or reused (for example `ketua`, `ketua.senat`).
2. The current holder of each position, with the same email as here, activated (consent, authenticator, key). The application refuses to submit otherwise (DEC-11) and lists mismatches under **Pemeriksaan Tawqi** (DEC-51).
3. A Plt appointed in this application is also appointed in Tawqi as the position's holder, from the same date. A Plh is not (review R4).
4. A document type for decrees from this application; its code goes to `tatakelola.tawqi.jenis-dokumen`.
5. An application API key for this installation (`TAWQI_KUNCI_API`) allowed to: submit documents (`POST /documents`), read a document and its signed PDF, revoke a document (`POST /documents/{id}/revoke`), and read positions (`GET /positions`, `GET /positions/{code}`).
6. A webhook to `TAWQI_URL_CALLBACK` (HTTPS, path `/tawqi/webhook`) for the signed, rejected and ended outcomes, signed with a secret shared as `TAWQI_RAHASIA_WEBHOOK`.

Item 2 stays a manual task in Tawqi until the change request of review R13 (Module 1) lets this application push holders to Tawqi.

## Required in this application

The Tawqi code of a position can be set only when the position is founded (`DirikanJabatan`); no change-set item sets or corrects it later. Positions founded before the integration, Ketua Senat among them, need a new item, for example `tetapkan_kode_tawqi (jabatan, kode)`, before their decrees can be submitted. Until then the application refuses them with `penerbit_tanpa_kode_tawqi` (TK-03).
