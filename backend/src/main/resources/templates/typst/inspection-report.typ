#let data = json("data.json")

#set page(
  paper: "us-letter",
  margin: (x: 0.75in, y: 0.75in),
  header: context {
    if counter(page).get().first() > 1 [
      #text(size: 9pt, fill: gray)[#data.inspection.address]
      #h(1fr)
      #text(size: 9pt, fill: gray)[
        Page #counter(page).display() of #counter(page).final().first()
      ]
    ]
  },
)

#let photo-block(photos) = {
  for photo in photos {
    if photo.file != none {
      block(breakable: false, inset: 6pt, stroke: 0.5pt + gray, radius: 4pt)[
        #image("assets/" + photo.file, width: 70%)
        #if photo.caption != none [
          #text(size: 9pt, style: "italic")[#photo.caption]
        ]
      ]
      v(8pt)
    }
  }
}

#let defect-card(defect) = block(breakable: false, inset: 10pt, stroke: 0.75pt + black, radius: 4pt)[
  #text(weight: "bold")[#defect.severity.replace("_", " "): #defect.title]
  #if defect.location != none [ (#defect.location)]
  #v(4pt)
  #defect.description
  #v(4pt)
  #text(size: 10pt, weight: "bold")[Recommendation:]
  #defect.recommendation
  #photo-block(defect.photos)
]

#align(center)[
  #if data.company.logo_file != none [
    #image("assets/" + data.company.logo_file, height: 0.9in)
    #v(12pt)
  ]
  #text(22pt, weight: "bold")[#data.company.name]
  #v(18pt)
  #if data.inspection.cover_file != none [
    #image("assets/" + data.inspection.cover_file, width: 80%)
    #v(12pt)
  ]
  #text(18pt, weight: "bold")[#data.inspection.address]
  #v(8pt)
  #text(12pt)[Client: #data.inspection.client_name]
  #text(12pt)[Inspection date: #data.inspection.inspection_date]
  #text(12pt)[Inspector: #data.inspection.inspector_name]
  #if data.inspection.inspector_license != none [
    #text(12pt)[License: #data.inspection.inspector_license]
  ]
]

#pagebreak()

= Scope and Disclaimer
#data.company.disclaimer

#pagebreak()

= Executive Summary
#text(style: "italic")[
  Significant deficiencies (Safety Hazard and Major) identified during this inspection.
]

#v(12pt)
#if data.executive_summary.len() == 0 [
  #text[No Safety Hazard or Major deficiencies were recorded.]
] else [
  #for defect in data.executive_summary [
    #if defect.section_title != none [
      #text(size: 10pt, fill: gray)[#defect.section_title / #defect.item_title]
      #v(4pt)
    ]
    #defect-card(defect)
    #v(10pt)
  ]
]

#pagebreak()

#for section in data.sections [
  = #section.title
  #for item in section.items [
    #text(weight: "bold")[#item.title]
    #text(size: 10pt, fill: gray)[ (#item.status.replace("_", " "))]
    #if item.not_inspected_reason != none [
      #text(size: 10pt)[ — #item.not_inspected_reason]
    ]
    #v(6pt)
    #if item.photos.len() > 0 [
      #photo-block(item.photos)
    ]
    #for defect in item.defects [
      #defect-card(defect)
      #v(8pt)
    ]
    #v(12pt)
  ]
  #pagebreak()
]