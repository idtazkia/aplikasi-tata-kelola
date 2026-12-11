// Invitation template (Module 5 design section 6). Data comes as JSON (`--input data=<file>`), the
// letterhead from `kop/`. Each signer's box reports its position as metadata `<ttd>`, in signer
// order; every box is large enough for Tawqi's QR code, drawn in whichever box is signed first.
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

#let tanda-tangan(penanda) = {
  v(1.2em)
  if penanda.len() == 1 {
    align(right, block(width: 7cm, {
      set align(left)
      [#d.tempat, #d.tanggal]
      v(0.4em)
      ttd(penanda.first())
    }))
  } else {
    [#d.tempat, #d.tanggal]
    v(0.4em)
    grid(columns: (1fr,) * calc.min(penanda.len(), 2), column-gutter: 1cm, row-gutter: 1.2em,
      ..penanda.map(ttd))
  }
}

#let kepala-naskah(jenis) = align(center)[
  #text(weight: "bold", upper(jenis)) \
  #if d.nomor != none [NOMOR #d.nomor]
]

#kepala-naskah("Undangan")
#v(0.8em)
Kepada Yth.
#list(..d.isi.kepada.map(x => [#x]))
#v(0.4em)
Dengan hormat, kami mengundang Bapak/Ibu untuk hadir pada kegiatan #d.kegiatan.judul, yang diselenggarakan pada:
#v(0.4em)
#grid(columns: (3.5cm, 0.4cm, 1fr), row-gutter: 0.5em,
  "Hari, tanggal", ":", d.kegiatan.tanggal,
  "Waktu", ":", d.isi.waktu,
  "Tempat", ":", d.kegiatan.tempat,
  "Acara", ":", d.isi.acara,
)
#v(0.4em)
Atas kehadiran Bapak/Ibu kami ucapkan terima kasih.
#tanda-tangan(d.penanda)
