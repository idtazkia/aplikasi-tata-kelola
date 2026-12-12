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
5. Position codes as Tawqi has them: take them from `GET /positions`, not from the test data. STMIK's installation uses `ketua`, `waket1`, `waket2`, `kaprodi.si`, and `kaak` for the Kabag AAK, which is replaced by `kabag.aak` (decided 12 Dec 2026: clearer). Tawqi never renames or reuses a code, so `kabag.aak` is a new position and `kaak` is retired: its holder, if any, is ended and appointed again under `kabag.aak`. The tests use `wk1`, `wk2`, `kabag.aak`.
6. An application API key for this installation (`TAWQI_KUNCI_API`) allowed to: submit documents (`POST /documents`), read a document and its signed PDF, revoke a document (`POST /documents/{id}/revoke`), and read positions (`GET /positions`, `GET /positions/{code}`).
7. A webhook to `TAWQI_URL_CALLBACK` (HTTPS, path `/tawqi/webhook`) for the signed, rejected and ended outcomes, signed with a secret shared as `TAWQI_RAHASIA_WEBHOOK`.

Items 1 and 4 to 6 are configuration, set in the provisioning file of the Tawqi deployment repository (see "Go-live provisioning"). Item 2 and item 3 are data owned by this application and pushed through Tawqi's admin API (see "Pushing holders to Tawqi"). Tawqi appoints a holder only with the appointment decree's PDF and only when the decree names the official's institutional email (`emailNamedInSk`): appointment decrees of positions that sign must print the email of the person appointed.

## Pushing holders to Tawqi (Module 1 review R13)

Design decided 12 Dec 2026. Checked against Tawqi `cf86b64`, admin API (`/api/v1/admin`, developer guide "Admin API").

**Split.** Configuration that changes about once a year (document types, positions, which types a position and an API client may sign) is set in Tawqi's provisioning file, kept in version control in the Tawqi deployment repository. This application does not create positions or document types in Tawqi, so it never holds rights over Tawqi's own setup. Who holds a signing position is data from this application's decrees, so this application sends it; nobody enters it again in Tawqi.

**What is sent.** A holding of a position with a Tawqi code (ORG-07c) produces one push job when it takes effect, whether from a decree issued here (Module 4) or a recorded external decree (DEC-40):

| Event here | Tawqi call | Payload |
|---|---|---|
| Definitive holder or Plt appointed | `POST /admin/appointments/check`, then `POST /admin/appointments` | `position` (Tawqi code), `email`, `displayName`, `nip`, `nidn`, `skNumber`, `skDate`, `termStart`, `termEnd`, `emailNamedInSk`; `skFile` = the appointment decree's signed PDF |
| Holding ended early (dismissal, resignation, death, successor before term end) | `POST /admin/holders/{id}/end` | `reason` from the decree or record that ends it |
| NIP or NIDN corrected on the employee record (ORG-10) while holding a signing position | `POST /admin/holders/{id}/identifiers` | `nip`, `nidn`, `reason` |

A Plh is not sent (review R4). A holding that ends on its own `termEnd` needs no call: Tawqi ends it on that date.

**Rules.**
- Jobs for one position run in effective-date order, an end before the next appointment: Tawqi refuses overlapping terms.
- The application stores Tawqi's holder `id` on the holding when the appointment succeeds; ending and correcting use it. A holding with no stored id cannot be ended through the API, and the job says so.
- A retry is safe: `check` answers `ALREADY_APPOINTED` and `appointments` returns `200` with the existing holder for the same decree file (same SHA-256).
- A missing required field (`nip`, `termEnd`, the decree PDF, `emailNamedInSk` false) refuses the job here, before any call, naming the field. Nothing is filled in.
- A refusal from Tawqi (`400`, `409`) leaves the job failed with Tawqi's problem text, listed under **Pemeriksaan Tawqi** beside the mismatches of DEC-51 and logged. The job runs again only after the record here is corrected.
- Activation stays in Tawqi: the official receives Tawqi's invitation and enrolls the authenticator and key there.

**Credential.** Tawqi's admin token is personal, issued by a Tawqi admin, and valid for at most `tawqi.portal.admin-token-max-hours` (24 hours in Tawqi's defaults). It cannot be a deployment secret of this application. Until Tawqi offers an application credential (R13 item 1), pending jobs are sent from an admin page: the operator pastes a token issued in Tawqi, the application runs every pending job with it and keeps it only for that request. When Tawqi provides an application credential, the same jobs run in the background as soon as a holding takes effect.

**First load at go-live.** The current holders of every signing position are pushed with the same jobs, each with its appointment decree's PDF. Decrees issued before this application exist only as scans, so they are recorded first as imported history (Module 1 review R17). No holder is entered by hand in Tawqi.

**Requested from Tawqi (R13).** Idempotent appointment with the decree file, early end, and identifier correction came first; the application credential, acting holders, the lock of Tawqi's signer pages, and the list of emergency changes came with release 2026.12.12, described next.

**Available in Tawqi (reported by the Tawqi maintainers, release 2026.12.12; not yet exercised from here).** For the Integration phase to build on, after checking each against the Tawqi developer guide:

- An application credential limited to positions, holders, and overrides, sent as a bearer token; it replaces the personal admin token above. Its value is a deployment secret.
- `POST /admin/appointments` takes a required boolean `acting`, so a Plh can be sent: the certificate title, the visible signature, and mails show "Plh. <title>", and an acting holder may overlap the definitive one. `GET /admin/positions` returns `holder` and `actingHolder`. In a document submission `signers[].acting` is refused as missing when both are in term. Review R4 (a Plh is not sent) was decided when Tawqi had no such notion; whether it changes is the product owner's decision.
- A setting makes holders managed outside Tawqi: its admin pages then need an emergency reason, and `GET /admin/manual-overrides?since=` lists what was changed there. STMIK's installation stays on `local` until this application pushes holders.

## Go-live provisioning

Entries for the provisioning file in the Tawqi deployment repository (`ProvisionFile`), added when this application goes live:

- `documentTypes`: `SK_TATA_KELOLA`, `UNDANGAN_TATA_KELOLA`, `ST_TATA_KELOLA`, `BA_TATA_KELOLA`, `NOTULEN_TATA_KELOLA`, `KALENDER_TATA_KELOLA`, with their names, and the same codes in `tatakelola.tawqi.jenis-dokumen`.
- `positions`: every position that signs here with its Tawqi code (`ketua`, `ketua.senat`, `waket1`, `waket2`, `kabag.aak` (the Kabag AAK, who signs the academic calendar, Module 7), `kaprodi.si`, `kaprodi.ti`), each with the document types it may sign and this application as API client. A code is chosen once and never changed or reused; the same code is set on the position here (ORG-07c).
- `apiClients`: this application's client with the six document types.
- `admins`: the Tawqi admins who issue the token used for pushing holders.

Then the first load above, then DEC-51 must list no mismatch before the first document is submitted.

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
