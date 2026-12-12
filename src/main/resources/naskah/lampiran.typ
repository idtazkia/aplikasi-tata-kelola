// Attachment of a decree sent by another application (Module 11 design section 2): the letterhead
// and the blocks, without a signature box.
#import "kop/kop.typ": kop, institusi
#import "blok.typ": blok

#let d = json(sys.inputs.data)

#set page(paper: "a4", margin: (top: 3.2cm, bottom: 3cm, x: 2.5cm))
#set text(size: 11pt, lang: "id")
#set par(justify: true, leading: 0.6em)

#show: kop

#align(center)[
  #text(weight: "bold")[LAMPIRAN] \
  #text(weight: "bold", upper(d.judul))
]
#v(0.8em)

#for b in d.blok { blok(b) }
