# 6. Mockup

Accepted by the product owner on 13 Dec 2026, with the eleventh role, the groups, the single to-do list, and the search field.

Open [`mockup/index.html`](mockup/index.html) in a browser; it needs no server. The dark bar on top belongs to the mockup: it chooses whose screen is shown and switches to the width of a phone. All names and figures are invented.

Drawn: home, menu per role, roles and permissions, review of a decree, summary for every employee, reference data, interview material. Every other menu entry opens a placeholder.

## What to look at

| As | Page | Question |
|---|---|---|
| Lecturer | Beranda, Ringkasan kinerja | Is the menu short enough, and is something missing? |
| Head of a study program | Beranda | Is it clear what has to be done first? |
| Head of a study program, phone width | Telaah, from the to-do list | Can the decree be judged on this page alone? |
| Head of quality assurance | Bahan wawancara | Do the three groups get the right facts? |
| System administrator | Peran dan izin | Change a cell, then look at the menu as that role |

## What it proposes

1. **One to-do list.** *Tugas persetujuan* and *Kewajiban saya* are filters on the home page and leave the menu. *Pemberitahuan* moves to the top bar.
2. **Seven groups by kind of work**: Cari, Pekerjaan unit, Mutu dan akreditasi, Laporan, Sekretariat, Pengaturan, Pemuatan data awal. The last one disappears when the data is loaded, by taking its entries out of the menu. Entries a role does not have leave no empty group.
3. **One search field** in the top bar for people, decrees, numbers, and activities. Requirement UI-16.
4. **A role for the Wakil Ketua.** The ten roles give a Wakil Ketua no more than a recorder has, although they watch the units in their field and read audits (UI-30). The mockup adds an eleventh role with what the Ketua and a head of unit read. It is held through the position.

## Menu entries per person

From the starting values, with the three new pages (*Ringkasan kinerja*, *Bahan wawancara*, *Data rujukan*) and *Peran dan izin*. *Bahan wawancara* shows only while material is published, so it is one fewer for most of the year.

| Person | Today | Mockup |
|---|:-:|:-:|
| Lecturer | 36 | 11 |
| Administrative staff of a unit | 36 | 14 |
| Head of a study program | 36 | 27 |
| Ketua | 36 | 31 |
| Wakil Ketua | 36 | 32 |
| Head of quality assurance | 36 | 35 |
| Holder of the planning function | 36 | 19 |
| Auditor | 36 | 14 |
| Secretariat | 51 | 33 |
| System administrator | 40 | 16 |

For heads the number hardly falls, as the matrix predicted. What changes for them is that a group stays closed until it is needed, and that their work comes to them in one list.
