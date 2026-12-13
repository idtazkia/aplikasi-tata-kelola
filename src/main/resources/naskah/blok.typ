// Blocks of a document another application sends (Module 11 design section 2), shared by the
// templates `permintaan` and `lampiran`. An unknown kind stops the rendering.

// Single line breaks of the sender stay; a paragraph is one string.
#let teks-baris(s) = s.split("\n").map(x => [#x]).join(linebreak())

#let pola(penomoran) = if penomoran == "angka" { "1." } else if penomoran == "huruf" { "a." } else { none }

#let butir(isi, penomoran) = if penomoran == "tanpa" {
  stack(spacing: 0.7em, ..isi.map(teks-baris))
} else {
  enum(numbering: pola(penomoran), tight: false, ..isi.map(teks-baris))
}

#let rata = (kiri: left, tengah: center, kanan: right)

#let blok(b) = {
  if b.tipe == "paragraf" {
    par(teks-baris(b.teks))
  } else if b.tipe == "rincian" {
    grid(columns: (4.2cm, 0.4cm, 1fr), row-gutter: 0.6em,
      ..b.baris.map(x => (teks-baris(x.label), ":", teks-baris(x.nilai))).flatten())
  } else if b.tipe == "daftar" {
    butir(b.butir, b.penomoran)
  } else if b.tipe == "berlabel" {
    grid(columns: (3.2cm, 0.4cm, 1fr), b.label, ":", butir(b.butir, b.penomoran))
  } else if b.tipe == "tengah" {
    align(center, if b.tebal { strong(b.teks) } else { [#b.teks] })
  } else if b.tipe == "tabel" {
    // Justified text in a narrow column is stretched to its edges.
    set par(justify: false)
    table(
      columns: b.kolom.map(k => k.lebar * 1fr),
      align: b.kolom.map(k => rata.at(k.rata)),
      stroke: 0.5pt, inset: 5pt,
      table.header(..b.kolom.map(k => strong(k.judul))),
      ..b.baris.flatten().map(teks-baris),
    )
  } else {
    panic("blok tidak dikenal: " + b.tipe)
  }
  v(0.5em)
}
