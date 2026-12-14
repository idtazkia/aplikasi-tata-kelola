# Module 16: Discrepancies — design

Package `masalah`, one table.

**Finding.** `bersama/SumberMasalah` is implemented by a class `Masalah…` in each module that reads its own tables, as `SumberTugas` is for the home page. The kinds are an enum with their name, how they are put right, and whether they may be closed.

**Key.** A problem has no row of its own. Its key names the same problem on every visit, e.g. `tanpa_sk:<change set>`, `nomor_ganda:<number>`. `penanganan_masalah` holds what was decided, under that key, with the title and explanation of that moment so that it stays readable when the problem is gone. A problem written down by hand exists only as a row.

| State | When |
|---|---|
| Open | Found today, and not closed |
| Closed | `ditutup_pada` is set |
| Gone | Has a row, not closed, not found today; its page says the data has changed |

A key that is found again keeps its earlier handling: a closed duplicate number stays closed.

**Pages.** `/masalah` (`KELOLA_MASALAH`), `/masalah/catat`, `/masalah/rinci?kunci=` with the procedures `tugaskan`, `tutup`, `buka`. The detail page is open to every employee at the address level; `LayananMasalah.rinci` answers only the administrator and the person responsible, anyone else gets 404. `/masalah/{id}` serves notifications, which name a record by id.

**Cost.** About twelve queries plus one per position, on the page itself and on the home page of an administrator. The menu shows no count, because it is drawn on every page.

**Two decisions at once.** Giving and closing take an advisory lock on the key and read the problem again inside it, so the second one is refused when the first closed it.
