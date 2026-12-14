# 5. Role and screen matrix

Rows are the screens of [step 4](04-screens.md), columns the roles of [step 3](03-roles-and-features.md#roles): E employee, N named official, C recorder, H head of a unit, K Ketua, Q quality assurance, P planning, A auditor, O administrator of organization data, S system administrator.

## 1. How to read it

| Mark | Access in the code |
|---|---|
| W | Change any record on the screen |
| w | Change only their own part: their unit, their step, their item |
| R | Read |
| r | Read in part: own records, or the record without its files |
| – | No access |
| **bold** | The role needs this screen for its work (analyst's judgement from the requirements) |

Roles add up, and everyone is an employee. Column E is therefore the base, and another column is filled only where that role may do more than an employee, or needs the screen. An empty cell means "as an employee, and not needed". HOM-2 (sign-in) is open to all and left out.

## 2. Matrix

### Home and account

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| HOM-1 | Beranda | **R** |  |  |  |  |  |  |  |  |  |
| HOM-3 | Akses saya | **R** |  |  |  |  |  |  |  |  |  |
| HOM-4 | Pemberitahuan | **w** |  |  |  |  |  |  |  |  |  |
| HOM-5 | Token API | w |  |  |  |  |  |  |  | **w** |  |

### Organization

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| ORG-1 | Struktur organisasi | **R** |  |  |  |  |  |  |  |  |  |
| ORG-2 | Unit | R |  |  |  |  |  |  |  | **W** |  |
| ORG-3 | Orang | **R** |  |  |  |  |  |  |  |  |  |
| ORG-4 | Orang (rincian) | r |  |  |  |  |  |  |  | **W** |  |
| ORG-5 | Fakta tanpa SK | R |  |  |  |  |  |  |  | **R** |  |
| ORG-6 | Tugas persetujuan | r | **R** |  |  | **R** |  |  |  |  |  |
| ORG-7 | Perubahan organisasi | – |  |  |  |  |  |  |  | **R** |  |
| ORG-8 | Buat perubahan | – |  |  |  |  |  |  |  | **W** |  |
| ORG-9 | Perubahan (rincian) | – | **w** |  |  | **w** |  |  |  | **W** |  |
| ORG-10 | Tambah item perubahan | – |  |  |  |  |  |  |  | **W** |  |
| ORG-11 | Impor sejarah | – |  |  |  |  |  |  |  | **W** |  |
| ORG-12 | Jenis unit | – |  |  |  |  |  |  |  | **R** |  |
| ORG-13 | Tambah jenis unit | – |  |  |  |  |  |  |  | **W** |  |
| ORG-14 | Ubah jenis unit | – |  |  |  |  |  |  |  | **W** |  |

### Discrepancies

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| DQ-1 | Perlu dibereskan | – |  |  |  |  |  |  |  | **W** |  |
| DQ-2 | Masalah (rincian) | w |  |  |  |  |  |  |  | W |  |
| DQ-3 | Catat masalah | – |  |  |  |  |  |  |  | W |  |

### Register

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| REG-1 | Nomor naskah | **R** |  |  |  |  |  |  |  | **R** |  |
| REG-2 | Nomor (rincian) | r |  |  |  |  |  |  |  | **W** |  |
| REG-3 | Dokumen terkendali | **R** |  |  |  |  |  |  |  | **W** |  |
| REG-4 | Alokasikan nomor | – |  |  |  |  |  |  |  | **W** |  |
| REG-5 | Surat masuk | – |  |  |  |  |  |  |  | **W** |  |
| REG-6 | Kode register | – |  |  |  |  |  |  |  | **W** |  |
| REG-7 | Impor register | – |  |  |  |  |  |  |  | **W** |  |

### Decrees

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| DEC-1 | Keputusan | **r** |  | **r** |  |  |  |  |  | **R** |  |
| DEC-2 | Keputusan (rincian) | **r** | **w** | **w** |  |  |  |  |  | **W** |  |
| DEC-3 | Susun keputusan | – |  | **w** |  |  |  |  |  | **W** |  |
| DEC-4 | Draf keputusan | – |  | **w** |  |  |  |  |  | **W** |  |
| DEC-5 | Catat keputusan pihak luar | – |  |  |  |  |  |  |  | **W** |  |
| DEC-6 | Impor arsip keputusan | – |  |  |  |  |  |  |  | **W** |  |
| DEC-7 | Tautan arsip | – |  |  |  |  |  |  |  | **W** |  |
| DEC-8 | Pemeriksaan Tawqi | – |  |  |  |  |  |  |  | **W** |  |

### Activities and evidence

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| ACT-1 | Kegiatan | **R** |  | **R** | **R** |  |  |  |  | **R** |  |
| ACT-2 | Kegiatan (rincian) | **r** | **w** | **w** | **w** |  | **r** |  |  | **W** |  |
| ACT-3 | Daftarkan kegiatan | – |  | **w** | **w** |  |  |  |  | **W** |  |
| ACT-4 | Ubah kegiatan | – | **w** | **w** | **w** |  |  |  |  | **W** |  |
| ACT-5 | Susun naskah | – | **w** | **w** | **w** |  |  |  |  | **W** |  |
| ACT-6 | Naskah kegiatan | r | **w** | **w** | **w** |  |  |  |  | **W** |  |
| ACT-7 | Tindak lanjut | R | **R** |  | **R** |  | **R** |  |  |  |  |
| ACT-8 | Tindak lanjut (rincian) | R | **w** |  |  |  | **R** |  |  | W |  |
| ACT-9 | Laporan kegiatan | R |  |  | **R** | **R** | **R** |  |  |  |  |
| ACT-10 | Jenis kegiatan | – |  |  |  |  |  |  |  | **W** |  |

### Study programs

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| PRG-1 | Program studi | R |  |  | **R** | **R** | **R** |  |  | **R** |  |
| PRG-2 | Program studi (rincian) | R |  |  | **R** |  | **R** |  |  | **W** |  |
| PRG-3 | Catat usulan | – |  |  |  |  |  |  |  | **W** |  |
| PRG-4 | Akreditasi institusi | R |  |  |  | **R** | **R** |  |  | **W** |  |
| PRG-5 | Laporan program studi | R |  |  |  | **R** | **R** |  |  | **R** |  |

### Strategy and indicators

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| STR-1 | Visi dan misi | **R** |  |  |  |  |  |  |  |  |  |
| STR-2 | Rencana | R |  |  | **R** | **R** | **R** | **R** |  | W |  |
| STR-3 | Rencana (rincian) | R |  |  | **w** | **R** | w | **W** |  | W |  |
| STR-4 | Versi rencana | R |  |  | **w** | **w** | **w** | **W** |  | W |  |
| STR-5 | Jejak pernyataan | R |  |  | w |  | **w** | **W** |  | W |  |
| STR-6 | Jejak kegiatan | R |  |  |  |  | **R** | **R** |  |  |  |
| STR-7 | Indikator | R |  |  | **R** | **R** | **R** | **W** |  | W |  |
| STR-8 | Indikator (rincian) | R | **w** |  | **w** |  |  | **W** |  | W |  |
| STR-9 | Laporan capaian | R |  |  | **R** | **R** | **R** | **R** |  |  |  |
| STR-10 | Temuan rencana | R |  |  | w |  | **w** | **w** |  | w |  |

### Quality cycle

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| QUA-1 | Standar mutu | R |  |  | **R** |  | **W** |  | **R** | W |  |
| QUA-2 | Monev | R |  |  |  | **R** | **W** |  |  | W |  |
| QUA-3 | Audit mutu internal | R |  |  | **R** | **R** | **W** |  | **R** | W |  |
| QUA-4 | Rencana audit | R |  |  | **R** | **w** | **W** |  | **R** | W |  |
| QUA-5 | Audit unit | r |  |  | **w** |  | **W** |  | **w** | W |  |
| QUA-6 | Temuan audit | R |  |  | **R** |  | **R** |  | **R** | R |  |
| QUA-7 | Temuan audit (rincian) | r |  |  | **w** |  | **W** |  | **w** | W |  |
| QUA-8 | Survei kepuasan | R |  |  | **R** | **R** | **W** |  |  | W |  |
| QUA-9 | Rapat tinjauan manajemen | R |  |  |  | **R** | **W** |  |  | W |  |
| QUA-10 | RTM (rincian) | R |  |  | **R** | **R** | **W** |  |  | W |  |
| QUA-11 | Laporan siklus | R |  |  |  | **R** | **R** |  |  | R |  |

### Accreditation

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| ACR-1 | Pengajuan akreditasi | R |  |  | **R** | **R** | **R** |  |  | R |  |
| ACR-2 | Buka gelombang | – |  |  |  |  | **W** |  |  | W |  |
| ACR-3 | Gelombang | R |  |  |  | **R** | **W** |  |  | W |  |
| ACR-4 | Instrumen | R |  |  |  |  | **W** |  |  | W |  |
| ACR-5 | Instrumen (rincian) | R |  |  | **R** |  | **W** |  |  | W |  |
| ACR-6 | Pengajuan (rincian) | R |  |  | **R** | **R** | **W** |  |  | W |  |
| ACR-7 | Butir akreditasi | r |  |  | **w** |  | **W** |  |  | W |  |
| ACR-8 | Paket akreditasi | r |  |  |  |  | **W** |  |  | W |  |

### Obligations

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| OBL-1 | Kewajiban saya | r | **R** |  | **R** |  |  |  |  |  |  |
| OBL-2 | Jatuh tempo | R |  |  | **R** |  | **R** |  |  |  |  |
| OBL-3 | Kewajiban | R |  |  |  |  | **R** |  |  | **R** |  |
| OBL-4 | Kewajiban (rincian) | R |  |  |  |  | **W** |  |  | **W** |  |
| OBL-5 | Tambah kewajiban | – |  |  |  |  | **W** |  |  | **W** |  |
| OBL-6 | Jatuh tempo (rincian) | R | **w** | **w** | **w** |  | **W** |  |  | W |  |
| OBL-7 | Laporan kewajiban | R |  |  | **R** | **R** | **R** |  |  |  |  |
| OBL-8 | Kalender dan hari libur | **R** |  |  |  |  |  |  |  | **W** |  |

### Integration

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| INT-1 | Permintaan naskah | – |  |  |  |  |  |  |  | **W** |  |
| INT-2 | Permintaan (rincian) | – | **r** |  |  |  |  |  |  | **W** |  |

### System

| Id | Screen | E | N | C | H | K | Q | P | A | O | S |
|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| SYS-1 | Akses | – |  |  |  |  |  |  |  |  | **R** |
| SYS-2 | Akses orang | – |  |  |  |  |  |  |  |  | **W** |
| SYS-3 | Jejak audit | – |  |  |  |  |  |  |  |  | **R** |
| SYS-4 | Perekam kegiatan | – |  |  |  |  |  |  |  |  | **W** |
| SYS-5 | Aplikasi lain | – |  |  |  |  |  |  |  |  | **R** |
| SYS-6 | Aplikasi (rincian) | – |  |  |  |  |  |  |  |  | **W** |

## 3. Needed against shown

Menu entries each combination of roles sees today, against those it needs according to the bold cells, after the decisions in section 5:

| Person | Roles | Entries shown | Needed | Not needed | Screens needed in all |
|---|---|:-:|:-:|:-:|:-:|
| Lecturer or staff without a position | E | 36 | 10 | 26 | 13 |
| Administrative staff of a unit | E, C | 36 | 12 | 25 | 20 |
| Head of a unit or study program | E, N, C, H | 36 | 27 | 10 | 49 |
| Ketua | E, N, C, H, K | 36 | 30 | 6 | 55 |
| Head of quality assurance | E, N, C, H, Q | 36 | 35 | 2 | 64 |
| Auditor without a position | E, A | 36 | 13 | 23 | 19 |
| Secretariat | E, O | 51 | 32 | 19 | 51 |
| System administrator | E, S | 40 | 14 | 26 | 19 |

- Hiding entries by role helps those who come rarely most: a lecturer needs a quarter of what is shown.
- It helps heads and the quality assurance unit little. They need most of the menu, only not at the same time, so their problem is order and grouping, not access.
- The secretariat's unneeded entries are mainly the reserve rights on quality, strategy, and accreditation.

One needed entry is missing today: a recorder who may draft decrees (DEC-3) reaches *Susun keputusan* only through a button on the decree list. It counts as needed above, so for recorders *shown* minus *not needed* is one less than *needed*.

## 4. Defects found while drawing the matrix

| # | Screen | Found | Handling |
|---|---|---|---|
| 1 | ACT-6 | The preview of an internal document was open to every employee, while ACT-51 gives its text to the readers of evidence only | Fixed 12 Dec 2026, scenario TG-68 |
| 2 | STR-4 | A unit's yearly plan that waits for the parent head's approval appears in no to-do list and sends no notification; the approver learns of it only by opening the plan. HOM-10 does not list it either | Open. Add it to HOM-10 and the home page |
| 3 | STR-8 | An indicator whose value is due is not in the to-do list of the person in charge | Open, with 2 |
| 4 | ACR-8 | Every employee sees the titles and file names in an export package; AKR-40 says packages follow the readers of each cited record. The files themselves are protected | Decided (section 5, D5): titles count. Open until built |
| 5 | ACT-3, ACT-4, ACT-5, PRG-3, ACR-2, OBL-5 | The form opens for anyone who types its address, or follows the menu in the case of ACT-3, and is refused only on saving. No data is at risk, but the user fills in a form for nothing. ACT-3 says so on the page, the others do not | Open: refuse on opening |

## 5. Decisions of the product owner, 12 Dec 2026

| # | Subject | Decision | Consequence |
|---|---|---|---|
| D1 | Bold cells | Accepted as the starting values, to be refined while the application is used | The marks become the permissions of each role, the bold cells its menu; both are data a system administrator edits ([Module 13](../modules/13-user-interface/requirements.md)) |
| D2 | Ketua and Wakil Ketua | They use the application themselves, without a secretary | Approval pages are laid out for a phone first. No rule for acting through a secretary |
| D3 | The secretariat's reserve rights on quality, strategy, accreditation | Stay, and appear in its menu only while nobody exercises the function | Module 13 |
| D4 | Indicators, audit findings, monitoring results | Every employee gets a summary; the details close to people who are not involved | Changes reviewed requirements QC-71 and QC-72 (Module 13, UI-30 to UI-34) |
| D5 | Titles in an accreditation package | Only quality assurance, the head of the program, and the administrator | Changes AKR-40 |
| D6 | Interviews by assessors | Staff, lecturers, and students each get a page with the facts they may be asked about. Lecturers and students read it in SILINCAH, staff here | [Module 14](../modules/14-reference-data/requirements.md) |

Three cells changed with D1:

- **Ketua**: *Susun keputusan* and *Daftarkan kegiatan* leave the menu. The Ketua holds the recorder role through the position, so the recorder's menu entries are not added for K. The right stays, through the buttons on the lists.
- **Employee**: *Kegiatan* enters the menu and opens on the activities the person took part in; lecturers need that evidence for their workload reports.
- **Planning**: the quality entries (QUA-1, QUA-3, QUA-6, QUA-8) are not given to P, which is what the matrix already says. Someone who also heads a unit still sees them, from H, because that unit is audited.

## 6. Input for the next step

The menu and the mockups start from these points:

1. One list of what to do, replacing the five screens that share that question.
2. A short menu for everyone, then groups by kind of work, opened by the roles that need them.
3. Reports in one place.
4. Imports and reference lists under administration, away from daily work.
5. DEC-4 and STR-4 divided into steps.
6. The screens on which N and K decide (ORG-9, DEC-2, QUA-4, STR-4) laid out for a phone first.
7. The starting values of section 2, stored as data (D1).
