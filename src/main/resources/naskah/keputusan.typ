// Decree template (Module 4 design section 3). Data comes as JSON (`--input data=<file>`), the
// letterhead from `kop/`. The signature box reports its position as metadata `<ttd>`, which the
// application reads with `typst eval` and sends to Tawqi as the signature placement.
#import "kop/kop.typ": kop, institusi

#let d = json(sys.inputs.data)
#let draf = sys.inputs.draf == "ya"
#let lebar-ttd = 160
#let tinggi-ttd = 70

#set page(
  paper: "a4",
  margin: (top: 3.2cm, bottom: 3cm, x: 2.5cm),
  background: if draf { rotate(-40deg, text(90pt, fill: luma(232), weight: "bold")[DRAF]) },
)
#set text(size: 11pt, lang: "id")
#set par(justify: true, leading: 0.6em)

#show: kop

#let huruf = "abcdefghijklmnopqrstuvwxyz"

#let daftar(judul, isi, penanda) = if isi.len() > 0 {
  grid(
    columns: (3.2cm, 0.4cm, 1fr),
    row-gutter: 0.5em,
    judul, ":",
    enum(numbering: penanda, tight: false, ..isi.map(x => [#x])),
  )
  v(0.6em)
}

#align(center)[
  #text(weight: "bold")[KEPUTUSAN #upper(d.jabatan) #upper(institusi)] \
  NOMOR #d.nomor \
  #v(0.4em)
  TENTANG \
  #upper(d.tentang)
  #v(0.4em)
  #upper(d.jabatan) #upper(institusi),
]
#v(0.8em)

#daftar("Menimbang", d.menimbang, "a.")
#daftar("Mengingat", d.mengingat, "1.")
#daftar("Memperhatikan", d.memperhatikan, "1.")

#align(center)[MEMUTUSKAN:]
#v(0.4em)
#grid(
  columns: (3.2cm, 0.4cm, 1fr),
  row-gutter: 0.8em,
  "Menetapkan", ":", [KEPUTUSAN #upper(d.jabatan) #upper(institusi) TENTANG #upper(d.tentang).],
  ..d.diktum.map(x => (x.label, ":", x.teks)).flatten(),
)
#v(1.2em)

#align(right, block(width: 7cm, breakable: false, {
  set align(left)
  [Ditetapkan di #d.tempat \
  pada tanggal #d.tanggal \
  #upper(d.sebutan),]
  v(0.2em)
  box(width: lebar-ttd * 1pt, height: tinggi-ttd * 1pt, context {
    let p = here().position()
    [#metadata((page: p.page, x: p.x / 1pt, y: p.y / 1pt, tinggi-halaman: page.height / 1pt,
                lebar: lebar-ttd, tinggi: tinggi-ttd))<ttd>]
  })
  v(0.2em)
  text(weight: "bold", d.penandatangan)
}))

#if d.tembusan.len() > 0 [
  #v(1em)
  #set text(size: 10pt)
  Tembusan:
  #enum(numbering: "1.", ..d.tembusan.map(x => [#x]))
]

#if d.lampiran.len() > 0 [
  #v(0.6em)
  #set text(size: 10pt)
  Lampiran:
  #enum(numbering: "1.", ..d.lampiran.map(x => [#x]))
]
