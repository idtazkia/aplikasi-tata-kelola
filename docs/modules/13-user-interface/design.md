# Module 13: User interface — design

Status: **decided, 13 Dec 2026**, from the reviewed requirements and the accepted mockup (`docs/ux/mockup/index.html`). Built in three steps, each released on its own:

| Step | Content | Requirements |
|---|---|---|
| 1 | Roles, permissions, the page *Peran dan izin*, the menu from the table | UI-01 to UI-10, UI-13 |
| 2 | One to-do list, search, own activities, pages at 360 pixels | UI-11, UI-12, UI-14 to UI-16 |
| 3 | *Ringkasan kinerja*, closing the details | UI-20 to UI-36 |

Step 1 changes what is checked, not who may do what, so the existing tests stay valid as they are. Step 3 changes who may read, and adjusts the tests of Modules 9 and 10.

## 1. Roles (UI-01)

`bersama/Peran` becomes an enum. Its code is what `peran_izin` and the audit trail store.

| Code | Role | Held today by |
|---|---|---|
| `pegawai` | Employee | Every account of an employee |
| `pejabat` | Named official | Whoever exercises a position, Plt and Plh included; the person in charge of an activity that is not cancelled |
| `perekam` | Recorder of a unit | Whoever exercises a position, or holds a recorder's grant |
| `kepala_unit` | Head of a unit | Whoever exercises a unit's head position |
| `ketua` | Ketua | Whoever exercises the head position of the institution |
| `wakil_ketua` | Wakil Ketua | Whoever exercises a position of the institution's own unit that reports to its head |
| `penjaminan_mutu` | Quality assurance | Who carries the function for the institution |
| `perencanaan` | Planning | Who carries the function for the institution |
| `auditor` | Auditor | Member of the team of an audit |
| `admin_organisasi` | Administrator of organization data | Granted, as today |
| `admin_sistem` | System administrator | Granted, as today |

A Wakil Ketua is recognized by the reporting line and not by the position's name or code, so a third one needs no change. Positions of the institution's unit without a reporting line, such as the chair of the Senate, are not included.

**Who holds a role is answered by the module that knows it**, through the shared interface `SumberPeran`, the same arrangement as `SumberTugas` (Module 12): Organization answers for positions, heads, and functions, Activities for recorders and persons in charge, Quality for auditors, Access for the granted ones. `bersama/HakAkses` collects the answers and adds the permissions. Roles are computed on each request (ACC-10). The installation account has the two granted roles, as before.

## 2. Permissions (UI-01 to UI-03)

`bersama/Izin` is an enum. Each constant has a name shown on the page, a group for the page, and for menu entries its address and menu group.

Two forms exist, and the name says which:

- `LIHAT_…`: open a screen. Most of these are menu entries.
- `KELOLA_…`, `CATAT_…`, `SUSUN_…`, and similar: change something, on the records the person's unit, step, or name gives them. The service checks that, as it does today. Where a role may do the same on every record, it has a second constant with the suffix `_SEMUA`.

| Table `peran_izin` | |
|---|---|
| `peran`, `izin` | Codes of the enums; together the primary key |
| `di_menu` | Whether the entry is in this role's menu; only for permissions with an address |

No row means not allowed. The rows are loaded by the migration that creates the table, generated from the matrix. History columns are not added: the audit trail has every change (UI-08).

### What replaces what

| Today | Becomes |
|---|---|
| `hasAuthority(Peran.…)` in `KonfigurasiKeamanan` | One table, `AturanHalaman`, with the permissions that open each address of the pages and the API. An address without a rule is refused, and a test compares the table with the controllers |
| `pengguna.boleh(Peran.ADMIN_ORGANISASI)` in controllers and templates | `pengguna.boleh(Izin.…)` |
| `kueri.admin(akun)`, `pengelola(akun)`, `adminOrganisasi(akun)` in services | `hak.boleh(akun, Izin.…)`, computed from the same roles, so a scheduled job or an import passes the same check |
| `'admin_organisasi'` in `boleh_catat_kegiatan` and the other SQL functions | Stays in this step. The functions decide on *records*; the new check runs before them |

**Addressing is not a check.** Notifications go to the people who hold a role ("the administrators of organization data"), not to those who hold a permission, and the audit trail's `kapasitas` stays the role. Both use the enum `Peran`.

**The pages' own buttons** follow the same permission as the action behind them.

## 3. The menu (UI-05, UI-06, UI-10)

`MenuPengguna` builds it per request from the person's rows with `di_menu`. Groups in order: the entries on top without a heading (Beranda, Ringkasan kinerja, Bahan wawancara), Cari, Pekerjaan unit, Mutu dan akreditasi, Laporan, Sekretariat, Pengaturan, Pemuatan data awal. A group without entries is not shown. Groups are `<details>`: open are *Cari*, *Pekerjaan unit*, and the one with the current page; no script is needed.

Two rules stand in the code because they depend on more than one role:

- For the Ketua the rows of `perekam` do not add menu entries. The permissions stay (D1).
- While nobody carries `penjaminan_mutu`, its menu entries are added for `admin_organisasi`, as far as that role has the permission. The same for `perencanaan` (D3).

The groups and their order are in the enum, not in the table: the page decides who sees an entry, not where it stands.

*Pemberitahuan* leaves the menu for the top bar. *Tugas persetujuan* and *Kewajiban saya* leave it in step 2, when the to-do list replaces them.

## 4. The page *Peran dan izin* (UI-04, UI-07, UI-08)

`/akses/peran`, permission `KELOLA_PERAN`. The page shows the whole table, permissions as rows in groups and roles as columns, and changes one role at a time: a role is chosen and its permissions are listed with three values, `tidak`, `boleh`, and `boleh, di menu`; the third only where the permission has an address. Editing the whole table at once would send some 1,800 fields, more than the server accepts in one form, and could not be used on a phone.

The values are sent together with those the page showed. A value that somebody else changed meanwhile is refused by name, and nothing is saved. Refused as well:

- taking `KELOLA_PERAN` or `KELOLA_AKSES` from `admin_sistem` (UI-07);
- taking a permission from the last role that has it. Nobody could use that part of the application, and the next start would stop on it (UI-09a). To hide something that is no longer used, take it out of the menu. This is also how *Pemuatan data awal* disappears after loading.

Each changed cell writes one entry in the audit trail: role, permission, value before and after. The next request uses it, since permissions are read on each request.

## 5. Checks at startup (UI-09a)

`PemeriksaIzin` compares table and enums before the application accepts requests. It stops with the names when a row has an unknown role or permission, when a permission has no role, when `di_menu` is set for a permission without an address, or when `admin_sistem` lacks one of the two fixed permissions. A new permission therefore comes with a migration that says who gets it.

## 6. Refusals (UI-09, UI-13)

Without the permission a page answers 403 with one sentence and the name of the permission as shown on the page; the log has the address, the account, and the constant. The API answers 403 `izin_kurang`. A record a person may not know of keeps answering 404 (ACC-24); the permission is checked first, so a 403 says nothing about the record.

Forms that were refused only on saving (defect 5 of the matrix) check on opening: ACT-3, ACT-4, ACT-5, PRG-3, ACR-2, OBL-5. The address table refuses who lacks the permission; for ACT-4 and ACT-5, where the record decides, the person returns to the activity with the reason.

## 7. Step 2: to-do list, search, narrow screens

**To-do list.** `SumberTugas` gains a kind for each task: approval, obligation, follow-up, activity, register, and so on. The home page filters by it. `/persetujuan` and `/kewajiban/saya` redirect to the filter, so old links work. A filter also lists what is due later, up to a year ahead, since the list of obligations showed it before; finished obligations are in the list of occurrences. The list of follow-ups keeps its page, where the administrator sees those of every position. Two sources are added: a unit's yearly plan waiting for the parent unit's head (who is also notified), and an indicator whose value is due.

**Search** (UI-16). `/cari` asks each module through `SumberCari` (text, person, at most ten results) and shows the results by kind. Each module applies the rule of its own list page, so the search returns nothing that the list would not. People are found by name only, not by personal data. Text is taken literally (`Pola`).

**Own activities** (UI-14). `/kegiatan?milik=saya` is where the menu entry leads for a person who records for no unit: person in charge or participant.

**360 pixels** (UI-15). Change set, decree under review, audit plan, and yearly plan: tables become blocks per row, each value under the name of its column (`js/komponen.js` copies the names, so every table of the application gets this), and the decision stands at the end of the page, after the content it decides on.

## 8. Step 3: summary and closing

**The reading rule** (UI-30) is one class, `AksesMutu`. `boleh(akun, unit)` is permission `BACA_MUTU_SEMUA` (Ketua, Wakil Ketua, quality assurance, administrator), or `BACA_MUTU` with a unit the person may record for: `boleh_catat_kegiatan` already answers "officials and recorders of the unit and the units above". A position attached to the institution's unit therefore reads every unit (R5). A member of the audit team reads its auditee, and the owner of a follow-up the one finding behind it. Before a report is final the narrower rule of QC-71 stays. A list filters in SQL by the set of units.

| Place | What others see |
|---|---|
| Auditee, finding, RTM, follow-up from one of them | Not found |
| Audit plan | Everything but the good practices and the links to the auditees |
| Monitoring | Target, result, and outcome; not the judgement, analysis, and follow-up |
| List of findings, list of RTMs | Only what the reader may open |
| An activity with such a follow-up | Its owner, due date, and status |
| Calendar | The visit, linked to the audit plan |

**References** (UI-31, UI-32). A module that closes records implements `bersama/BatasBaca`; `bersama/HakBaca` asks all of them, the same arrangement as `SumberTugas`. Whatever shows a reference goes through `KueriKegiatan.statusUntuk`, which gives kind and number for a closed record. `status`, without a reader, is left for the checks of the services.

**Accreditation** (UI-35, UI-36) is `AksesAkreditasi`: a package needs `BACA_PAKET` or the head position of the program; readiness needs one of those, `BACA_KESIAPAN`, or cited evidence of one's own. Evidence belongs to the person in charge and the recorders of the activity behind it, and a cited follow-up to the holder of its position. A cited decree or controlled document has no owner in this sense.

***Ringkasan kinerja*** (`/ringkasan/{tahun}`) reads figures only, from the reports that hold them. A year covers the periods that end in it: 2027 is the year 2027, the academic year 2026/2027, and its two semesters. A survey below its group's minimum response rate shows the rate only, and an indicator whose value cites that survey is left out with the reason.

## 9. Decisions

| # | Question | Decision | Why |
|---|---|---|---|
| U1 | Permission per screen or per action? | Both, in one enum | A menu entry needs a permission, and so does a right without a page; two lists would have to be kept in step |
| U2 | Cache roles and permissions? | No | One query per request; a withdrawn right has to end at once (ACC-10) |
| U3 | Move the record rules from SQL into Java now? | No | They are right and tested; changing both layers at once would hide an error in either |
| U4 | Let the page switch a permission off for everyone? | No, out of the menu only | UI-09a treats it as an error, and the two must agree |
| U5 | Which year does an academic year belong to in the summary? | The one it ends in | Audits, surveys, and results of 2026/2027 become known in 2027 |
