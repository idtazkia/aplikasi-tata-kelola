// Memo that declares the values of a sheet of reference data (Module 14 design E3). Data comes as JSON
// (`--input data=<file>`), the letterhead from `kop/`. The signer's box reports its position as
// metadata `<ttd>`.
#import "kop/kop.typ": kop, institusi
#import "tanda.typ": ttd

#let d = json(sys.inputs.data)
#let draf = sys.inputs.draf == "ya"

#set page(
  paper: "a4",
  margin: (top: 3.2cm, bottom: 3cm, x: 2.5cm),
  background: if draf { rotate(-40deg, text(90pt, fill: luma(232), weight: "bold")[DRAF]) },
)
#set text(size: 11pt, lang: "id")
#set par(justify: true, leading: 0.6em)
#show table: set par(justify: false)

#show: kop

#align(center)[
  #text(weight: "bold")[MEMO] \
  #if d.nomor != none [NOMOR #d.nomor]
]
#v(0.8em)
#grid(columns: (3.2cm, 0.4cm, 1fr), row-gutter: 0.6em,
  "Unit", ":", d.isi.unit,
  "Perihal", ":", [Data rujukan #d.isi.topik],
  "Per tanggal", ":", d.isi.per_tanggal,
)
#v(0.8em)
Data #d.isi.topik pada #d.isi.unit per tanggal #d.isi.per_tanggal dinyatakan sebagai berikut.
#v(0.4em)
#table(columns: (1cm, 2fr, 1.3fr, 2fr), stroke: 0.5pt, inset: 6pt,
  table.header([*No.*], [*Uraian*], [*Nilai*], [*Keterangan*]),
  ..d.isi.baris.enumerate().map(((i, b)) => ([#(i + 1)], [#b.label],
    [#b.nilai#if b.satuan != none [ #b.satuan]], [#b.keterangan])).flatten(),
)
#v(0.6em)
Data ini digunakan sebagai rujukan dalam audit mutu internal dan akreditasi.
#v(1.2em)
#align(right, block(width: 7cm, {
  set align(left)
  [#d.tempat, #d.tanggal]
  v(0.4em)
  for p in d.penanda { ttd(p) }
}))
