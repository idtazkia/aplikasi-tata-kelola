# Pages: structure and names

Decided 14 Dec 2026, after the first real data was loaded. Requirements UI-40 to UI-48 in `docs/modules/13-user-interface/requirements.md`; the theme is ADR-0008. `src/main/resources/templates/strategi/` is the worked example.

## What a page is

A page is one of these, and only one.

| Kind | Shows | Does not show |
|---|---|---|
| List | One kind of record, filters in one row, 25 rows a page, newest or most urgent first | A form that adds or changes something |
| Record | The facts, the parts (as tabs when there are several), links to the procedures the person may carry out | Forms, except a single button |
| Procedure | One task: what it does, the fields, the button, Batal | Other tasks |
| Report | Figures for a period, filters in one row | Forms |

- A list that would mix kinds of record (decrees issued here, decrees received from outside, drafts) has a tab for each kind, with its count.
- A procedure has its own page even when it has one field, unless it has none: then it is a button on the record (`Ajukan`, `Lepas`), with a question first (`x-data="konfirmasi"`) when it cannot be undone.
- A form asks for what the task needs. Fields that only one choice needs appear with that choice (`data-bila`).
- A decision of an official (`Setujui`, `Kembalikan`) stands after everything it is about, in `section.keputusan` (UI-15), not beside the title.
- Nobody types an internal id. Records are chosen from a list by number or name.

## How a procedure is built

The procedure lives at the address of its list or record, with `?aksi=<name>`. The handler that shows the record declares it; `PemeriksaTindakan` answers 404 to an unknown one and 403 when the model attribute `bila` is not true. The template is the record's name with the procedure after it.

```java
@GetMapping("/strategi/indikator/{kode}")
@Tindakan(value = "lapor", bila = "pelapor")     // strategi/indikator-detail-lapor.html
String detailIndikator(...) { ...; return "strategi/indikator-detail"; }
```

The record links to it under the same condition: `<a th:if="${pelapor}" class="tombol" th:href="@{/strategi/indikator/{kode}(kode=${i.kode()},aksi='lapor')}">`. The `POST` handlers stay as they are: on success they redirect to the record; a refusal (`galat`) returns to the form with what was typed, without any code in the handler.

## Lists

`Halaman.ambil(db, sql, params, Kelas.class, hal)` runs a query with a count and a limit; `Halaman.dari(list, hal)` pages a list computed in Java. Filter in SQL, not after paging. The handler takes `@RequestParam(required = false) Integer hal`. The template iterates `daftar.isi()` and ends with `<nav th:replace="~{layout/bagian :: halaman(${daftar})}"></nav>`. Links to another page or tab keep the filters. Thymeleaf allows no bean call in an `href`, so the element around it computes the address: `<li th:with="alamat=${@tautan.dengan('kelompok', 'luar')}"><a th:href="${alamat}">`.

`th:if` and `th:replace` on one element: the condition is not applied. Put the condition on an element around it.

## Names

A theme styles these names and the elements inside them. Changing one changes every installation's theme. `KontrakTemaTest` checks that `app.css` has them all.

| Name | What it is |
|---|---|
| `.kepala-situs` `.merek` `.aplikasi` `.institusi` `.cari` `.pengguna` | Header: the application's and the institution's name, the search, the signed-in person |
| `.menu` | Main menu; the current entry has `aria-current` |
| `.kaki` | Footer |
| `.judul` | Title of a page (`h1`, one line of explanation), with `.tindakan` beside it |
| `.tindakan` | Buttons and links that start a procedure |
| `.remah` | Link back to what this page belongs to |
| `.tab` | Kinds of a list or parts of a record; `.jumlah` is the count |
| `.saringan` | Filters in one row: `.isian` around each label and field, `.lebar` for the text field |
| `.halaman` | Pages of a list |
| `.lembar` | A procedure: one column, at most 48rem |
| `.berdampingan` | Short fields side by side |
| `.petunjuk` | Help under a field |
| `.pilih` `.daftar` `.terpilih` | Several chosen from a list: a fieldset, the checkboxes in a box that scrolls, the names chosen |
| `.aksi` | Buttons that end a form |
| `.tombol` `.tombol.sekunder` `.tombol.bahaya` `button.tautan` `button.tautan.hapus` | Main button, other button, button that destroys, button that looks like a link, the same for removing |
| `.berdokumen` `.dokumen` | A record beside its document |
| `.periksa` with `td.kurang` `td.terpenuhi` `td.bebas` | Rows checked against conditions |
| `.bagan` `.kotak` `.tumpuk` | Org chart, the box of a position, positions in a column under their superior |
| `.hitungan` | A count in a table, linked to the records it counts |
| `.status` | State of one record; not repeated on every row of a list |
| `.nomor` `td.tanggal` `.angka` | Register numbers and codes, dates, figures |
| `.keterangan` | Secondary text |
| `.masuk` `.pembuka` `.pintu` | Sign-in page: the decorative half and the half with the button |

## Language

Indonesian as staff write it, not English sentences in Indonesian words.

- No "Anda". "file", not "berkas"; "template", not "templat"; "hingga", not "sampai" in ranges; "menggunakan", not "memakai"; "surel" becomes "email".
- "terbuka" and "tertutup" are not states of work: "belum selesai", "selesai", "belum dinilai".
- A heading or button names the thing or the act in two to four words. A button and the page it opens have the same name, and the message afterwards repeats the verb.
- An empty list says what is empty and, for whoever can fill it, how.
- No code names, ids, or English terms where Indonesian staff use an Indonesian one.
