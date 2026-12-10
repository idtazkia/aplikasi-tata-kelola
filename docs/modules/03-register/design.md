# Module 3: Register — design

Status: **decided, 10 Dec 2026.** Derived from `requirements.md` and its review (R1 to R4).

## 1. Codes and issuers

### Code lists (REG-03)

Document types, classifications, letter subtypes, and controlled-document types each have their own table (`jenis_naskah`, `klasifikasi`, `subjenis_surat`, `jenis_dokumen`), with `kode` as primary key, `nama`, and `berlaku` as a date range. Separate tables let `nomor` and `dokumen_terkendali` reference each list with a plain foreign key. The code is the primary key, not unique per period, so a retired code cannot be given to something else. Retiring closes the range; the row stays.

Which issuers may use which type is `izin_penerbit (jenis, penerbit)`, plus the flag `semua_penerbit` on a type for S, BA, ND, and MEMO ("all issuers", PENOMORAN-NASKAH §3.1), so a new issuer needs no rows for those.

The lists are institution data, not part of this public repository: a fresh installation imports them from a YAML file (`register.yaml`, same route as Module 1's history import), and the administrator of organization data maintains them on the Register's code pages afterwards. Tests import a sample file with the codes of PENOMORAN-NASKAH.

### Issuers are positions (REG-04)

`penerbit (kode, jabatan_id, berlaku)`. Every issuer is a position in Organization, the Senate included: the Senate signs through its chair, the position its approval steps already use (Module 1, section 4). The same holds for Sekretariat Humas and Komisi Etik, whose heads are positions. An issuer code is unique for all time, like the code lists.

Mapping an issuer to a position, rather than adding the code to the position in Organization, keeps the numbering vocabulary inside this module: a position renamed or moved by a change set keeps its issuer code; a position abolished by the SOTK closes its issuer code here, by the administrator, with history.

The expected signer of a number (REG-04) is `pelaksana_jabatan(jabatan, tanggal)` from Module 1: during a recorded absence it returns the Plh and not the absent holder (ACC-11), so on any date it returns the one person who exercises the position. It is stored on the number as the person and their capacity ("Plh. Ketua"), like an approval step. A position nobody exercises on that date refuses the allocation (`penerbit_tanpa_pelaksana`): a number for a document nobody can sign would only be cancelled later.

### A1. Who manages a register (REG-05, R2)

`pengelola_register (jenis, penerbit, pengelola, berlaku, keterangan)`, with `penerbit` null meaning every issuer of that type. `pengelola` is `aplikasi` or `silincah`. The end state is `aplikasi` for every register (R2); a `silincah` row is transitional and closes when SILINCAH switches to this application's API, opening an `aplikasi` row from that date. A register with a `silincah` row accepts recorded numbers only (section 3). A type and issuer with no row in force is refused (`pengelola_tidak_ditetapkan`): there is no default manager.

Rows at go-live: `MEMO,*,silincah`; an `aplikasi` row with `penerbit` null for every other document type; and, above those, a row per register that SILINCAH numbers in production for another type (checked against SILINCAH before go-live). A row naming the issuer takes precedence over the row for every issuer of the same type. `SK-KET` has no `silincah` row: the academic calendar decree is allocated here from 1 Jan 2027.

## 2. Allocation

### Registers are rows, created on first use

`register (id, jenis, penerbit, tahun, format)`, unique on `(jenis, penerbit, tahun)`. The first allocation of a year creates its register (`insert … on conflict do nothing`), copying the installation's number format (configuration `tatakelola.register.format`, required, no default). The format is copied, not referenced, so a later change of configuration does not change how an existing register composes its numbers.

### One lock per register (REG-11, REG-13)

Allocation runs in one transaction:

1. `select … from register where id = ? for update`: two allocations in the same register wait for each other; two in different registers do not (PENOMORAN-NASKAH §2.1: "without waiting for each other").
2. `urut = max(urut) + 1` over the register's numbers, and the latest date over its non-inserted numbers.
3. Refuse a date earlier than that latest date (`tanggal_mundur`), a date after today (`tanggal_masa_depan`, see A2), or a date whose year is not the register's.
4. Insert the number with status `dicadangkan`.

No counter column: cancelled numbers stay as rows (REG-20), so `max + 1` never reuses one, and there is no second copy of the sequence to drift. A unique index on `(register_id, urut, sisipan)` is the last guard against a duplicate.

### A2. No allocation for a future date

A number is allocated when the document is set, and the date is the signing date. Allocating for a later date would block every document dated between today and that date in the same register (REG-13). The number is allocated on the day of signing; a document signed tomorrow gets its number tomorrow.

### Inserted numbers (REG-14)

`sisipan` is a letter, null for ordinary numbers. Allocating after `014` takes the next free letter for `014` (`A`, then `B`); its date must lie between the dates of `014` and `015` (inclusive; open above if `015` does not exist yet, in which case an ordinary number is the right choice and the insert is refused with `sisipan_tanpa_pengganti`). A reason is required (`alasan_sisipan`).

### What a number records (REG-12)

| Column | Content |
|---|---|
| `register_id`, `urut`, `sisipan` | Position in the sequence |
| `klas`, `subjenis` | Classification; subtype for `S` letters only (`subjenis_hanya_surat`) |
| `tanggal`, `perihal` | Signing date and subject |
| `teks` | The number as composed from the register's format at allocation; what is printed |
| `penandatangan_jabatan_id`, `penandatangan_orang_id`, `penandatangan_sebagai` | Expected signer on that date (section 1) |
| `status` | `dicadangkan`, `ditetapkan`, `batal` |
| `rujukan_dokumen` | Where the document lives (repository folder, later the Decrees record) |
| `merujuk_nomor_id` | Another number this one refers to: an erratum's original (REG-21, Q5) |
| `asal` | `dialokasikan` (here), `dicatat` (issued by another manager, section 3), `impor` (REG-51, REG-52) |
| `alasan_batal`, `alasan_sisipan` | Required with cancellation and inserted numbers |
| `berkas_sha256`, `berkas_nama`, `berkas_pada` | The signed file (section 4) |

Audit columns and the actor trigger as every table (Access design, section 3).

### Correcting the classification (REG-16)

Changes `klas` and recomposes `teks`, with a row in `koreksi` (who, when, why, before and after) as Module 1's corrections. The sequence number, date, and register stay. Every other column of a set number is immutable: a trigger refuses updates except `status` (`dicadangkan` → `ditetapkan` or `batal`), the file columns once, and `klas`/`teks` through the correction.

## 3. Numbers issued elsewhere (REG-05)

In a register SILINCAH still manages during the transition (A1), the administrator records a number that SILINCAH issued: its segments and date, subject, and the document reference. The same uniqueness holds; the order and date rules are not checked at entry, since the managing system decides them, and REG-41's report shows anomalies instead. When SILINCAH calls this application through the integration phase's API, its `silincah` rows close and these registers are allocated here like the others.

## 4. The signed file (REG-20)

Setting a number `ditetapkan` requires the signed PDF. Files are stored in a directory on the server named in configuration (`tatakelola.berkas.direktori`, required, no default), under their SHA-256, never under a name a user chose; the table keeps the hash, the original name, and the time. Reading a file checks its hash. Until the Decrees module signs through Tawqi, this is the scan of a hand-signed document; afterwards the Tawqi-signed PDF, which carries its own signature. The same storage serves the Activities and evidence module later.

## 5. Old numbers (REG-50 to REG-52)

### The archive of 2024–2026

The read-back archive cannot be forced into registers: it has numbers in five formats, duplicates, suffixes, and unreadable entries. It is imported into `nomor_arsip (teks, tanggal, perihal, jenis_dasar, berkas, masalah, kelompok_konflik)` as read-only history: `teks` null with `masalah` stating why when unreadable, never guessed; duplicates share a `kelompok_konflik`. Search (REG-40) covers both tables.

### December 2026 and hand-numbered documents

December 2026 decrees continue the old format. They form a real register `SK-KET` 2026 with format `{URUT}/SK-KET/STMIK-TZK/{BULAN}/{TAHUN}` (`{BULAN}` in Roman numerals), imported with the numbers already issued, so the application could continue it if needed. The hand-numbered documents of early 2027 (REG-51, R1) are imported as numbers with `asal = impor` into the ordinary registers; the next allocation continues after them. The import refuses a gap or a duplicate in what it imports, since these are registers the institution now manages.

## 6. Who may do what (R3)

No new role. The administrator of organization data allocates, cancels, records numbers issued by SILINCAH, attaches signed files, corrects classifications, and maintains the code lists, issuers, and managers. Every employee may search and read numbers (REG-40). There is no approval step per number: the expected signer is recorded, and the signed file is the evidence.

The allocation service takes the document's data, not a person's request: the same method serves the administrator's page now, the Decrees module when a decree is set, and the integration phase's API when another application sends a document. Allocation is therefore never a separate task once documents are issued through the application.

## 7. Checks and warnings (REG-22, REG-41)

- Reserved for more than 14 days without a file: listed on the Register's start page for the administrator, and counted in the menu like approval tasks. The 14 days are configuration (`tatakelola.register.batas-cadangan-hari`), required.
- Per register: gaps without a cancelled number, duplicates, dates out of order outside inserted numbers, codes outside the lists. In registers managed here these cannot arise and the report proves it; it is meant for recorded and imported registers.

## 8. Incoming documents and controlled codes (REG-30, REG-31)

- Incoming documents: `naskah_masuk (agenda_tahun, agenda_urut, nomor_asli, pengirim, tanggal, perihal, berkas)`, agenda numbers `M-{TAHUN}-{URUT}` allocated with the same lock pattern on a per-year row.
- Controlled documents: `dokumen_terkendali (jenis, klas, nn)` with the next `nn` per `(jenis, klas)`; `revisi (dokumen_id, rev, nomor_id)` linking each revision to the decree number that put it in force.

## Configuration

| Key | Meaning |
|---|---|
| `tatakelola.register.format` | Number format with `{URUT}`, `{JENIS}`, `{PENERBIT}`, `{KLAS}`, `{TAHUN}`; copied into each new register |
| `tatakelola.register.batas-cadangan-hari` | Days after which a reserved number without a file is listed |
| `tatakelola.berkas.direktori` | Directory for stored files |

All required; the application refuses to start without them.

## Pages

| Path | Who | Content |
|---|---|---|
| `/register` | Every employee | Search (REG-40); for the administrator, the reserved numbers awaiting files |
| `/register/alokasi` | Administrator | Choose type, issuer, classification, date, subject; preview of the number and the expected signer; allocate |
| `/register/nomor/{id}` | Every employee to read; administrator to act | Detail; attach signed file; cancel with reason; correct classification; inserted number after this one |
| `/register/catat` | Administrator | Record a number issued by another manager |
| `/register/laporan` | Administrator | REG-41 per register |
| `/register/kode`, `/register/penerbit`, `/register/pengelola` | Administrator | Code lists, issuers, managers, with history |
| `/register/impor` | Administrator | Code lists, archive, old-format and hand-numbered registers |

## Glossary of names

| Name | Meaning |
|---|---|
| `jenis_naskah`, `klasifikasi`, `subjenis_surat`, `jenis_dokumen` | Code lists: document type, classification, letter subtype, controlled-document type |
| `penerbit` | Issuer code mapped to a position |
| `izin_penerbit` | Which issuer may use which type |
| `pengelola_register` | Which system manages a register |
| `register` | One sequence: type, issuer, year |
| `nomor` | A number in a register |
| `nomor_arsip` | Read-back numbers of 2024–2026 |
| `naskah_masuk`, `dokumen_terkendali` | Incoming agenda, controlled document codes |
