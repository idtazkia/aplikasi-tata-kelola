# Tawqi integration: what each side must provide

Status (13 Dec 2026): decrees (Module 4), activity documents (Module 5), requested letters (Module 11) and the push of position holders run against the published Tawqi image 2026.12.12 in CI (`TawqiTerpasangIT`). Memos and the academic calendar run against the stand-in (`TawqiUji`) only. No production Tawqi is connected yet. This note lists what the real Tawqi installation needs before go-live.

## Signers

A decree is signed by whoever exercises the issuing position on the day it is set (DEC-10), through the position's Tawqi code (ORG-07c).

| Issuer (register) | Position | Signs |
|---|---|---|
| `KET` | Ketua | Every decree of the Ketua; a Plt also signs, a Plh does not (DEC-12) |
| `SEN` | Ketua Senat | Every decree of the Senate |

Foundation decrees are signed outside this application and recorded as external decrees (DEC-40); they need nothing in Tawqi.

Activity documents (Module 5: undangan, surat tugas, berita acara, notulen) are signed by one or more positions the recorder chooses, `SINGLE` for one and `ANY_ORDER` for more. A Plt signs, and so does a Plh (decided 12 Dec 2026, when Tawqi gained acting holders): the document names `signers[].acting`, and prints "Plh. <title>".

## Required in Tawqi

1. A position for each issuer above, with a code that is never changed or reused (for example `ketua`, `ketua.senat`).
2. The current holder of each position, with the same email as here, activated (consent, authenticator, key). The application refuses to submit otherwise (DEC-11) and lists mismatches under **Pemeriksaan Tawqi** (DEC-51).
3. A Plt appointed in this application is also appointed in Tawqi as the position's holder, from the same date; a Plh as its acting holder (`acting: true`), beside the definitive one. Both by the push below.
4. One document type per kind, mapped in `tatakelola.tawqi.jenis-dokumen`: `keputusan`, `undangan`, `surat_tugas`, `berita_acara`, `notulen`, `kalender_akademik` (Module 7), `surat` and `memo` (Module 11; tests use `SK_TATA_KELOLA`, `UNDANGAN_TATA_KELOLA`, `ST_TATA_KELOLA`, `BA_TATA_KELOLA`, `NOTULEN_TATA_KELOLA`, `KALENDER_TATA_KELOLA`, `SURAT_TATA_KELOLA`, `MEMO_TATA_KELOLA`). Each type allows the positions that may sign it, and the API key is granted the types; otherwise Tawqi answers 403. Provisioned in the Tawqi deployment repository when this application goes live.
5. Position codes as Tawqi has them: take them from `GET /positions`, not from the test data. STMIK's installation uses `ketua`, `waket1`, `waket2`, `kaprodi.si`, and `kaak` for the Kabag AAK, which is replaced by `kabag.aak` (decided 12 Dec 2026: clearer). Tawqi never renames or reuses a code, so `kabag.aak` is a new position and `kaak` is retired: its holder, if any, is ended and appointed again under `kabag.aak`. The tests use `wk1`, `wk2`, `kabag.aak`.
6. An application API key for this installation (`TAWQI_KUNCI_API`) allowed to: submit documents (`POST /documents`), read a document and its signed PDF, revoke a document (`POST /documents/{id}/revoke`), and read positions (`GET /positions`, `GET /positions/{code}`).
7. A webhook to `TAWQI_URL_CALLBACK` (HTTPS, path `/tawqi/webhook`) for the signed, rejected and ended outcomes, signed with a secret shared as `TAWQI_RAHASIA_WEBHOOK`.

Items 1 and 4 to 6 are configuration, set in the provisioning file of the Tawqi deployment repository (see "Go-live provisioning"). Item 2 and item 3 are data owned by this application and pushed through Tawqi's admin API (see "Pushing holders to Tawqi"). Tawqi appoints a holder only with the appointment decree's PDF and only when the decree names the official's institutional email (`emailNamedInSk`): appointment decrees of positions that sign must print the email of the person appointed.

## Pushing holders to Tawqi (Module 1 review R13)

Design decided 12 Dec 2026; checked against Tawqi release 2026.12.12 (developer guide, "Admin API", and its source). Built in the Integration phase. Scenarios: `test-scenarios.md`, TP.

**Split.** Configuration that changes about once a year (document types, positions, which types a position and an API client may sign) is set in Tawqi's provisioning file, kept in version control in the Tawqi deployment repository. This application does not create positions or document types in Tawqi. Who holds a signing position is data from this application's decrees, so this application sends it; nobody enters it again in Tawqi.

**What is sent.** Holdings of positions with a Tawqi code (ORG-07c), definitive, Plt, and Plh:

| Here | Tawqi call | Payload |
|---|---|---|
| A holding in force or still to begin, not yet in Tawqi | `POST /admin/appointments` | `position`, `email`, `displayName`, `nip`, `nidn`, `skNumber`, `skDate`, `termStart`, `termEnd`, `emailNamedInSk`, `acting` (true for a Plh, false for definitive and Plt); `skFile`: the appointment document's PDF |
| A holding ended before the term sent | `POST /admin/holders/{id}/end`, on the day it ends | `reason`: the change set that ended it |
| NIP or NIDN corrected (ORG-10) during the term | `POST /admin/holders/{id}/identifiers` | `nip`, `nidn`, `reason`: the correction's reason |

A holding that reaches its own last day needs no call: Tawqi ends it by its term.

**P1. Compared, not queued.** Each run compares the holdings here with what was sent (`pemegang_tawqi`, one row per holding: Tawqi's holder id, the term and identifiers sent) and makes the calls that are missing. A run that did not happen is made up by the next one. Order within a run: ends, corrections, then appointments by first day.

**P2. The appointment document.** Tawqi appoints only with the PDF of the document that appoints the person. It is the decree of the change set that opened the holding, issued here, recorded (DEC-40), or archived (DEC-41). A holding without a decree, which is the usual case of a Plh designated by letter (ORG-12b), gets its letter on the page: number, date, PDF.

**P3. The email in the document is confirmed by a person.** Tawqi refuses an appointment unless `emailNamedInSk` is true, and the statement is about what the PDF shows. The administrator opens the file and confirms it; the confirmation holds for that file and that email, and is in the audit trail. The application does not derive it.

**P4. Incomplete holdings are not sent.** The page names what is missing: no appointment document, the email not confirmed, no NIP, no last day, or a term of one day (Tawqi requires an end after the start, so a one-day Plh cannot be appointed there). Nothing is filled in. Administrators are told once per holding.

**P5. A successor waits for the predecessor's last day.** Tawqi refuses overlapping terms of the same kind and cannot shorten a term in advance, so while the predecessor's term as sent overlaps, the successor is listed as waiting; on the day the predecessor ends, the end and the appointment go in one run. The successor activates from then on.

**P6. Refusals.** Tawqi's refusal (`400`, `404`, `409`) is kept on the holding with Tawqi's text, shown, logged, and told to the administrators; the holding is sent again when what would be sent changes, or on request. A failure that is not about the holding (unreachable, `401`, `403`, `5xx`) stops the run, is logged, and the next run tries again.

**P7. The answer is checked.** For a document already used on that position Tawqi answers `200` with the holder appointed then, who may be another person or term. The returned email, term, and `acting` must be those sent; otherwise it is a refusal (the same letter cannot appoint twice).

**P8. Changes made in Tawqi.** With `signer-management: external`, Tawqi's admin pages change a holder only with an emergency reason. The page lists those changes (`GET /admin/manual-overrides`) of the last 90 days beside the mismatches of DEC-51. They are never undone automatically: a holder ended there while the holding here continues is appointed again only on request.

**Credential.** `TAWQI_KUNCI_PEMEGANG`: the API key of a client with `holder-admin`, sent as a bearer token. At STMIK the same client submits documents, so the value equals `TAWQI_KUNCI_API`; they are two settings because the rights are separate. The schedule is `tatakelola.tawqi.jadwal-pemegang`; `-` turns it off, and the page's button still runs it.

**First load at go-live.** The same run: holdings imported as history (Module 1 review R17) are listed as incomplete until each has its document and confirmation. A holder already entered in Tawqi by hand is linked when the same PDF is given; with another scan, Tawqi refuses the overlap, and its admin ends the old entry first. After the first load, Tawqi's installation is set to `external`.

## Go-live provisioning

Checked 13 Dec 2026 against Tawqi 2026.12.13. Provisioning creates document types, API clients and positions, and refuses existing ones. Since 2026.12.13 its section `position-grants` also adds document types and client access to existing positions; it never removes any. An older release ignores that section without a message.

| Position | Document types it signs here |
|---|---|
| `ketua` | `SK_`, `SE_`, `UNDANGAN_`, `ST_`, `BA_`, `NOTULEN_`, `SURAT_`, `MEMO_`, `ND_TATA_KELOLA` |
| `ketua.senat` | the same without `SE_` |
| `waket1`, `waket2` | the same as `ketua` without `SK_` |
| `kaprodi.si`, `kaprodi.ti`, `kabag.auk`, `kabag.sdm`, `kabag.lpm` | the same as `ketua` without `SK_` and `SE_` |
| `kabag.aak` | the same as `ketua` without `SK_` and `SE_`, plus `KALENDER_TATA_KELOLA` (Module 7) |

`ND_`, `SE_` and the positions `kabag.auk`, `kabag.sdm` and `kabag.lpm` came with Module 15, in a provisioning file of their own, run after the two of steps 1 and 2.

A code is chosen once and never changed or reused; the same code is set on the position here (ORG-07c), and the same document types in `tatakelola.tawqi.jenis-dokumen`.

Steps, in order. Steps 1, 2 and 6 belong to Tawqi's operator.

1. Run the provisioning file that creates the document types, the missing positions, and the client's document types. `api-client-scopes` replaces the client's whole set, so the file lists the complete set: eight types then, ten since Module 15.
2. Run the file with `position-grants` that adds the types above to the positions other applications already use, and gives the client access to them. The client then has eight types and seven positions; with the file of Module 15, ten and ten. The client's access form on the admin pages replaces the whole set, so use it only to correct something.
3. Put Tawqi's credentials in this application's deployment secrets: the API key as `TAWQI_KUNCI_API` and `TAWQI_KUNCI_PEMEGANG` (one client with `holder-admin`), and the webhook secret as `TAWQI_RAHASIA_WEBHOOK`.
4. Set `TAWQI_URL_CALLBACK` (HTTPS, path `/tawqi/webhook`). Tawqi does not store it: it is sent as `callbackUrl` with each document.
5. Run the first load above; holders activate; DEC-51 must list no mismatch before the first document is submitted.
6. Set Tawqi's signer management to `external`.

## Required in this application

The change-set item `tetapkan_kode_tawqi (jabatan, kode)` sets the Tawqi code of a position founded without one, Ketua Senat among them; until then its decrees are refused with `penerbit_tanpa_kode_tawqi` (TK-03). A code already used, by a submitted document or a holder sent to Tawqi, is not replaced: Tawqi never renames a code. The code has no period: it is an identifier in another system, not a fact of a date.

## Testing against a real Tawqi

`TawqiTerpasangIT` runs the signing scenarios against the sandbox of Tawqi's published image (Tawqi developer guide, "Sandbox for client CI"; release pinned in CI as `TAWQI_IMAGE_TAG`). `docker/tawqi-uji/compose.yml` is Tawqi's compose file with this application's email domain; `docker/tawqi-uji/pack.yml` seeds the officials of the fabricated history with the same emails, the document types the tests use, an API client and an admin token. Keys, secrets and TOTP seeds there are public on purpose and valid only in the sandbox.

```bash
cd docker/tawqi-uji && TAWQI_IMAGE_TAG=2026.12.12 docker compose up -d --wait
./mvnw -B -Ptawqi-terpasang verify          # only the *IT classes
docker compose down -v                       # reset; the pack is loaded again on the next up
```

Officials sign and reject in Tawqi's portal through Playwright, with the code computed from their seed (one code per official per 30-second step); ending a holding and appointing a successor (with the decree's PDF) go through Tawqi's admin API, and the successor activates through the portal's activation page, its authenticator key read from the page. Tawqi's webhook reaches the application at `host.docker.internal`. CI runs this as its own job (`Integration with Tawqi`); the default build keeps the in-process stand-in `TawqiUji`, and these tests check that it behaves as Tawqi does.

The image is published for `linux/amd64` only: on an arm64 machine, pull it with `docker pull --platform linux/amd64 ghcr.io/artivisi/tawqi:<tag>` before `compose up`.
