// The signature block every signed document ends with: position, the box Tawqi signs in, and under it
// the signer's name and NIP, as Tawqi holds them. Tawqi draws the box only; the rest is printed here.
// The box reports its position as metadata `<ttd>`, which the application reads with `typst eval` and
// sends as the signature placement. It is large enough for Tawqi's QR code.
#let lebar-ttd = 160
#let tinggi-ttd = 70

#let ttd(p) = block(breakable: false, width: 100%, {
  set par(justify: false)
  [#p.sebutan,]
  v(0.2em)
  box(width: lebar-ttd * 1pt, height: tinggi-ttd * 1pt, context {
    let q = here().position()
    [#metadata((page: q.page, x: q.x / 1pt, y: q.y / 1pt, tinggi-halaman: page.height / 1pt,
                lebar: lebar-ttd, tinggi: tinggi-ttd))<ttd>]
  })
  v(0.2em)
  underline(text(weight: "bold", p.nama))
  linebreak()
  [NIP #p.nip]
})
