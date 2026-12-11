# Tawqi integration: what each side must provide

Status: decrees (Module 4) and activity documents (Module 5) run against the stand-in Tawqi (`TawqiUji`) only. This note lists what the real Tawqi installation needs before the integration phase, and the one gap on this application's side. Checked against Tawqi `8b3372e` (developer guide `docs/developer-guide/README.md`) on 11 Dec 2026: no conflict with what this application sends.

## Signers

A decree is signed by whoever exercises the issuing position on the day it is set (DEC-10), through the position's Tawqi code (ORG-07c).

| Issuer (register) | Position | Signs |
|---|---|---|
| `KET` | Ketua | Every decree of the Ketua; a Plt also signs, a Plh does not (review R4) |
| `SEN` | Ketua Senat | Every decree of the Senate |

Foundation decrees are signed outside this application and recorded as external decrees (DEC-40); they need nothing in Tawqi.

Activity documents (Module 5: undangan, surat tugas, berita acara, notulen) are signed by one or more positions the recorder chooses, `SINGLE` for one and `ANY_ORDER` for more. A Plt signs; a Plh signs none: Tawqi holds one holder per position, with no acting holder beside the definitive one.

## Required in Tawqi

1. A position for each issuer above, with a code that is never changed or reused (for example `ketua`, `ketua.senat`).
2. The current holder of each position, with the same email as here, activated (consent, authenticator, key). The application refuses to submit otherwise (DEC-11) and lists mismatches under **Pemeriksaan Tawqi** (DEC-51).
3. A Plt appointed in this application is also appointed in Tawqi as the position's holder, from the same date. A Plh is not (review R4).
4. One document type per kind, mapped in `tatakelola.tawqi.jenis-dokumen`: `keputusan`, `undangan`, `surat_tugas`, `berita_acara`, `notulen`, `kalender_akademik` (Module 7; tests use `SK_TATA_KELOLA`, `UNDANGAN_TATA_KELOLA`, `ST_TATA_KELOLA`, `BA_TATA_KELOLA`, `NOTULEN_TATA_KELOLA`, `KALENDER_TATA_KELOLA`). Each type allows the positions that may sign it, and the API key is granted the types; otherwise Tawqi answers 403. Provisioned in the Tawqi deployment repository when this application goes live.
5. Position codes as Tawqi has them: take them from `GET /positions`, not from the test data. STMIK's installation uses `ketua`, `waket1`, `waket2`, `kaak`, `kaprodi.si`; the tests use `wk1`, `wk2`.
6. An application API key for this installation (`TAWQI_KUNCI_API`) allowed to: submit documents (`POST /documents`), read a document and its signed PDF, revoke a document (`POST /documents/{id}/revoke`), and read positions (`GET /positions`, `GET /positions/{code}`).
7. A webhook to `TAWQI_URL_CALLBACK` (HTTPS, path `/tawqi/webhook`) for the signed, rejected and ended outcomes, signed with a secret shared as `TAWQI_RAHASIA_WEBHOOK`.

Item 2 stays a manual task in Tawqi until the change request of review R13 (Module 1) lets this application push holders to Tawqi. Tawqi appoints a holder only with the appointment decree's PDF and only when the decree names the official's institutional email (`emailNamedInSk`, Tawqi admin API): appointment decrees of positions that sign must print the email of the person appointed.

## Required in this application

The Tawqi code of a position can be set only when the position is founded (`DirikanJabatan`); no change-set item sets or corrects it later. Positions founded before the integration, Ketua Senat among them, need a new item, for example `tetapkan_kode_tawqi (jabatan, kode)`, before their decrees can be submitted. Until then the application refuses them with `penerbit_tanpa_kode_tawqi` (TK-03).

## Testing against a real Tawqi

`TawqiTerpasangIT` runs the signing scenarios against the sandbox of Tawqi's published image (Tawqi developer guide, "Sandbox for client CI"; release pinned in CI as `TAWQI_IMAGE_TAG`). `docker/tawqi-uji/compose.yml` is Tawqi's compose file with this application's email domain; `docker/tawqi-uji/pack.yml` seeds the officials of the fabricated history with the same emails, the five document types, an API client and an admin token. Keys, secrets and TOTP seeds there are public on purpose and valid only in the sandbox.

```bash
cd docker/tawqi-uji && TAWQI_IMAGE_TAG=2026.12.11.3 docker compose up -d --wait
./mvnw -B -Ptawqi-terpasang verify          # only the *IT classes
docker compose down -v                       # reset; the pack is loaded again on the next up
```

Officials sign and reject in Tawqi's portal through Playwright, with the code computed from their seed (one code per official per 30-second step); ending a holding and appointing a successor (with the decree's PDF) go through Tawqi's admin API, and the successor activates through the portal's activation page, its authenticator key read from the page. Tawqi's webhook reaches the application at `host.docker.internal`. CI runs this as its own job (`Integration with Tawqi`); the default build keeps the in-process stand-in `TawqiUji`, and these tests check that it behaves as Tawqi does.

The image is published for `linux/amd64` only: on an arm64 machine, pull it with `docker pull --platform linux/amd64 ghcr.io/artivisi/tawqi:<tag>` before `compose up`.
