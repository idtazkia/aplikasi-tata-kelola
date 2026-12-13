// The strip above each attachment page of a decree or a letter (Module 4 design section 3): one small page per
// attachment page, as wide as that page, which the application joins to its upper edge. A text
// wider than the page is scaled down, so a strip never takes a second page. It carries the draft mark
// too, since an attachment page is taken as it is.
#import "kop/kop.typ": institusi

#let d = json(sys.inputs.data)
#let draf = sys.inputs.draf == "ya"

#set text(size: 8pt, lang: "id")

#for (i, h) in d.halaman.enumerate() {
  page(
    width: h.lebar * 1pt, height: d.tinggi * 1pt, margin: (x: 12pt, y: 0pt), fill: white,
    align(horizon, layout(ruang => {
      let isi = box[#if draf [*DRAF* ]Lampiran#if h.urutan != none [ #h.urutan] #d.naskah #institusi Nomor #d.nomor tanggal #d.tanggal, halaman #h.nomor dari #h.jumlah]
      let lebar = measure(isi).width
      let skala = if lebar > ruang.width { ruang.width / lebar } else { 1 }
      scale(skala * 100%, origin: left + horizon, reflow: true, isi)
    })),
  )
}
