// Academic calendar template (Module 7 design A2). Data comes as JSON (`--input data=<file>`), the
// letterhead from `kop/`. Each signer's box reports its position as metadata `<ttd>`, in signer
// order, large enough for Tawqi's QR code.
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

#let ttd(p) = block(breakable: false, width: 100%, {
  [#p.sebutan,]
  v(0.2em)
  box(width: lebar-ttd * 1pt, height: tinggi-ttd * 1pt, context {
    let q = here().position()
    [#metadata((page: q.page, x: q.x / 1pt, y: q.y / 1pt, tinggi-halaman: page.height / 1pt,
                lebar: lebar-ttd, tinggi: tinggi-ttd))<ttd>]
  })
  v(0.2em)
  text(weight: "bold", p.nama)
})

#align(center)[
  #text(weight: "bold")[KALENDER AKADEMIK] \
  #text(weight: "bold")[TAHUN AKADEMIK #d.isi.tahun_akademik]
]
#v(0.8em)

#for s in d.isi.semester [
  *Semester #s.nama*
  #table(columns: (1fr, 6cm), stroke: 0.5pt, inset: 6pt,
    table.header([*Kegiatan*], [*Tanggal*]),
    [Awal semester], s.mulai_semester,
    [Awal perkuliahan], s.mulai_kuliah,
    [Ujian tengah semester], s.uts,
    [Ujian akhir semester], s.uas,
    [Akhir semester], s.akhir_semester,
  )
  #v(0.6em)
]

#v(1.2em)
#align(right, block(width: 7cm, {
  set align(left)
  [#d.tempat, #d.tanggal]
  v(0.4em)
  for p in d.penanda { ttd(p) }
}))
