// Letter, memo, note, circular or statement: requested by another application (Module 11 design section
// 2) or written here (Module 15 L1). Data comes as JSON
// (`--input data=<file>`), the letterhead from `kop/`. The writer's texts are strings, so nothing in
// them is read as markup. The signer's box reports its position as metadata `<ttd>`.
#import "kop/kop.typ": kop, institusi
#import "tanda.typ": ttd
#import "blok.typ": blok

#let d = json(sys.inputs.data)
#let draf = sys.inputs.draf == "ya"

#set page(
  paper: "a4",
  margin: (top: 3.2cm, bottom: 3cm, x: 2.5cm),
  background: if draf { rotate(-40deg, text(90pt, fill: luma(232), weight: "bold")[DRAF]) },
)
#set text(size: 11pt, lang: "id")
#set par(justify: true, leading: 0.6em)

#show: kop

#let baris-kepala(..isi) = grid(columns: (2.6cm, 0.4cm, 1fr), row-gutter: 0.5em, ..isi)

#if d.bentuk == "keterangan" {
  align(center)[
    #text(weight: "bold", upper(d.judul)) \
    NOMOR #d.nomor
  ]
} else if d.bentuk == "surat" {
  baris-kepala(
    "Nomor", ":", d.nomor,
    ..if d.jumlah-lampiran > 0 { ("Lampiran", ":", [#d.jumlah-lampiran berkas]) },
    "Perihal", ":", strong(d.perihal),
  )
  v(0.8em)
  [Kepada Yth. \ ]
  for k in d.kepada { [#k \ ] }
} else {
  align(center, text(weight: "bold", d.kepala))
  v(0.4em)
  baris-kepala(
    "Kepada", ":", d.kepada.join(", "),
    "Dari", ":", d.penanda.sebutan,
    "Nomor", ":", d.nomor,
    "Tanggal", ":", d.tanggal,
    "Perihal", ":", strong(d.perihal),
  )
  line(length: 100%, stroke: 0.5pt)
}
#v(0.8em)

#for b in d.blok { blok(b) }

#v(1.2em)
#align(right, block(width: 7cm, {
  set align(left)
  [#d.tempat, #d.tanggal]
  v(0.4em)
  ttd(d.penanda)
}))

#if d.tembusan.len() > 0 [
  #v(1em)
  #set text(size: 10pt)
  Tembusan:
  #enum(numbering: "1.", ..d.tembusan.map(x => [#x]))
]

#for (i, l) in d.lampiran.enumerate() {
  pagebreak()
  text(weight: "bold")[Lampiran#if d.lampiran.len() > 1 [ #(i + 1)]: #l.judul]
  linebreak()
  [Nomor #d.nomor]
  v(0.8em)
  for b in l.blok { blok(b) }
}
