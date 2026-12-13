# Running this application locally to test against its API

For developers of an application that calls `docs/api/integrasi.md`. It runs on one machine with the fabricated institution of the tests and Tawqi's sandbox, so a document goes from your request to a signature and back to your callback. Every person, key and TOTP seed in it is invented and public; the key made for your application is not, so it stays in a local file.

Requirements: Docker, JDK 25, `typst`. Ports 5433, 8080, 8081, 8090, 8180, 8181, 8025 free. `*.localhost` must lead to this machine (`/etc/hosts`: `127.0.0.1 sign.localhost verify.localhost oidc.localhost`; macOS and Chromium do so by themselves).

```bash
docker compose up -d --wait                                  # PostgreSQL, stand-in for Google sign-in
(cd docker/tawqi-uji && TAWQI_IMAGE_TAG=2026.12.12 docker compose up -d --wait)
./mvnw test-compile exec:java -Dexec.classpathScope=test \
  -Dexec.mainClass=id.ac.tazkia.tatakelola.InstalasiLokal \
  "-Dexec.args=siakad http://localhost:3000/callback"        # your application's code, its callback
```

The first run fills its own database, `tatakelola_lokal`, registers your application with permission for every classification and the issuers below, and writes `data/lokal/<code>.env` (readable by you only, ignored by git) with `TATA_KELOLA_URL`, `TATA_KELOLA_KUNCI` and `TATA_KELOLA_RAHASIA_CALLBACK`. Let your application read that file; do not copy its values into chats or issues. Later runs only start.

| Issuer | Types | Signer | In the sandbox |
|---|---|---|---|
| `KET` | `S`, `ST`, `MEMO`, `SK` | `rina@contoh.invalid` | Signs |
| `WK1` | `S`, `ST`, `MEMO` | `budi@contoh.invalid` | Signs |
| `WK2` | `S`, `ST`, `MEMO` | `sari@contoh.invalid` | Signs |
| `AAK` | `S`, `MEMO` | `lina@contoh.invalid` | Signs |
| `SI` | `S`, `MEMO` | `sari@contoh.invalid` (Plt) | Signs |
| `TI` | `S`, `MEMO` | `dedi@contoh.invalid` | Not activated: the request waits, with the reason in `tertundaKarena` |

Subtypes of `S`: `undangan`, `keterangan`, `pengantar`, `permohonan`, `pemberitahuan`, `ralat`. An installation sets its own; read them from `GET /kode`.

**Signing or rejecting.** Open `http://sign.localhost:8080`, sign in with the signer's email as username and `{"email": "lina@contoh.invalid", "email_verified": true}` as claims, open the document, and enter a TOTP code of the seed in `docker/tawqi-uji/pack.yml`. The callback follows within ten seconds.

**Decrees.** They wait for the administrator here: open `http://localhost:8180`, sign in as `wati@contoh.invalid` with the claims `{"email": "wati@contoh.invalid", "email_verified": true, "hd": "contoh.invalid"}`, then add readers to the draft and submit it.

**Starting over.** Stop the application, `docker compose exec postgres dropdb -U tatakelola tatakelola_lokal`, and in `docker/tawqi-uji` `TAWQI_IMAGE_TAG=2026.12.12 docker compose down -v`. Reset both: Tawqi refuses a document it already holds with other content. Do the same after Tawqi's containers were stopped and started again: signing fails until they are created anew.
