// Layout source. The body is regenerated from USER_MANUAL.md by tools/build_manual.py.
// SVG figures are shared with Markdown; no external Typst packages are required.
#set document(title: "PMCA LUT Camera Lite — User Manual", author: "PMCA LUT Camera Lite")
#set page(
  paper: "a4", margin: (x: 18mm, y: 18mm),
  header: align(right, text(size: 8pt, fill: rgb("526174"))[PMCA LUT Camera Lite · User manual]),
  footer: context align(center, text(size: 9pt)[#counter(page).display("1")]),
)
#set text(font: "Libertinus Serif", size: 10.5pt, lang: "en")
#set par(leading: .6em, spacing: .7em)
#set heading(numbering: none)
#set enum(indent: 1.2em, body-indent: .5em)
#set list(indent: 1em, body-indent: .5em)
#show heading.where(level: 1): it => {
  block(above: 18pt, below: 8pt, text(size: 20pt, fill: rgb("183f62"), weight: "bold", it.body))
}
#show <12-messages-troubleshooting-and-diagnostics>: it => {
  pagebreak(weak: true)
  it
}
#show heading.where(level: 2): set text(size: 13pt, fill: rgb("183f62"))
#show link: set text(fill: rgb("006c82"))
#show raw: set text(font: "DejaVu Sans Mono", size: 8pt)
#set table(inset: 5pt, stroke: .4pt + rgb("c5ced8"))
#show table.cell: set text(size: 9pt)
#show table.cell: set par(leading: .45em, spacing: .4em)
#show figure.where(kind: table): set block(breakable: true)
#show figure.caption: set text(size: 9pt, fill: rgb("526174"))

#align(center)[
  #v(26mm)
  #text(size: 30pt, weight: "bold", fill: rgb("183f62"))[PMCA LUT Camera Lite]
  #v(5mm)
  #text(size: 22pt)[Illustrated user manual]
  #v(7mm)
  Shooting · Screen symbols · Controls · LUTs · PC caching
  #v(12mm)
  #image("figures/capture-layout.svg", width: 75%)
  #v(5mm)
  #text(size: 9pt, fill: rgb("526174"))[Original vector schematics based on the app renderer.\
    Screen values are examples; numbered callouts are guide annotations.]
]
#pagebreak()
#outline(title: [Contents], depth: 1)
#pagebreak()
#include "../out/manual/body.typ"
