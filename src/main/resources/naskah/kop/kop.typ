// Generic letterhead (Module 4 design section 3, review R1). An installation replaces this
// directory with its own, from its installation repository; the entry points stay the same:
// `institusi`, the institution's name as printed in decrees, and `kop(isi)`, applied to the page.
#let institusi = "Institut Contoh"

#let kop(isi) = {
  set page(
    header: [
      #box(width: 2.4cm, height: 1.2cm, stroke: 0.6pt + luma(120),
        align(center + horizon, text(8pt, fill: luma(90))[LOGO]))
    ],
    footer: [
      #line(length: 100%, stroke: 0.8pt + luma(90))
      #set text(8pt, fill: luma(60))
      #institusi · Jalan Contoh Nomor 1, Kota Contoh 00000 · contoh.invalid
    ],
  )
  isi
}
