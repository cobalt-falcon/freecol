# Portrait artwork

## Reference images

Use the [Brandenburg portrait](../../../mods/brandenburg/graphics/nation/monarch_europe/frederick_william.png) and the [Songhai portrait](../../../mods/africa/graphics/nation/monarch_native/songhai.png) as references for painting style, lighting and framing. If available, supply a separate historical portrait or photograph for likeness.

## Generation prompt

> Generate just one original borderless character portrait image for this customized historical FreeCol game. The attached picture is the exact reference for PAINTING STYLE, soft chiaroscuro, atmosphere and framing ONLY, never for face, clothing or body identity. Match its naturalistic, subtly textured old-master oil painting, the studio background specified below, sophisticated diffuse light, muted natural colors, fine but calm brushwork, restrained lived-in face anatomy, three-quarter bust posed for an historical portrait. The illustration fills the whole rectangle from edge to edge, background continues behind all corners. No decorative border, framing device, canvas edge, arch, oval, fake picture frame, labels, words or graphic overlays, no bright washed-out vignetting. {{FRAMING}} Eyes at about 32 percent from the top, safe untouched headroom, clear silhouette legible in a small game dialog. One person centered, variation in pose/background warmth to suit this person. SUBJECT: {{SUBJECT}}

Replace `{{FRAMING}}` with the applicable instruction.

- European monarchs. “Compose a 235 × 300 portrait, framed from bust to waist like the Brandenburg reference. Paint the background dark royal red with an oxblood midtone near #591523 and edges near #350b15.”
- Indigenous leaders. “Compose in a true square like the Africa reference, with a warm dark umber background.”
- Founding Fathers. “Use the existing portrait framing and aspect ratio. Paint the background deep navy blue with a midtone near #182b47 and dark edges near #0d1426.”
- Mercenary leaders. “Use the existing portrait framing and aspect ratio. Paint the background deep muted forest green with a midtone near #233e2e and dark edges near #101d15.”
- Pirate governor. “Use the existing 235 × 300 portrait framing. Paint the background neutral charcoal, near #202020 in the lit area and #0f0f0f at the edges. Keep the tricorn and coat readable against it.”

Replace `{{SUBJECT}}` with the corresponding direction below.

## Subject directions

| Asset | Sitter and visual direction |
| --- | --- |
| `william.png` | Willem. Use William the Silent as the visual interpretation of the game's Dutch ruler. Mature face, reddish-brown beard, dark velvet cap and doublet, plain white ruff and a restrained gold chain. |
| `elizabeth.png` | Elizabeth I in her mature reign. Auburn hair, pale lace ruff, pearls and dark Elizabethan court dress with restrained embroidery. |
| `louis.png` | Louis XIV in middle age. Dark curled court wig, royal blue mantle with gold fleurs-de-lis, cream lace cravat and a hint of polished armour. |
| `philip.png` | Philip II in late middle age. Pointed greying beard, sober black doublet, stiff white ruff and a small Golden Fleece insignia. |
| `manuel.png` | Manuel I around 1510. Short dark beard, plum Renaissance velvet, a dark flat cap and a small armillary-sphere pendant. |
| `frederik.png` | Frederick II around 1575. Angular reddish beard, dark cap, wine-red velvet, white ruff and a small Order of the Elephant pendant. |
| `charles.png` | Charles XI around 1685. Long dark periwig, clean-shaven face, blue officer's coat with brass buttons and a pale cravat. |
| `pierre.png` | Peter I around 1710. Dark curls, thin moustache, deep green officer's coat, muted burgundy facings and pale neckcloth. |
| `atahualpa.png` | Imagined likeness of Atahualpa. Andean woven tunic with geometric edging, red royal forehead fringe and discreet gold ear spools. |
| `moctezuma.png` | Imagined likeness of Moctezuma II. Low turquoise mosaic diadem, dark teal woven mantle and modest gold ornaments. |
| `geronimo.png` | Geronimo in late adulthood. Weathered face, greying hair, a simple headband, faded shirt and woven blanket. |
| `segoyewatha.png` | Segoyewatha, also known as Red Jacket. Deep-set eyes, patterned cloth headwrap, dark claret coat and round silver peace medal. |
| `taoyateduta.png` | Taoyateduta, also known as Little Crow. Dark hair and long braids, pale trade shirt, brown blanket with woven edging and a simple silver ornament. |
| `moytoy.png` | Imagined likeness of Moytoy of Tellico. Worn trade linen, a narrow cloth headwrap, woven mantle and a small shell gorget. |
| `tamanaco.png` | Imagined likeness of Tamanaco. Straight shoulder-length dark hair, a braided cotton headband, woven shoulder mantle and simple shell beads. |
| `guaira.png` | Imagined likeness of Guaira as used by the game. A narrow woven band, small feather accents, terracotta shoulder fabric and a shell necklace. |
| `pirate_governor.png` | Fictional governor of the Pirate Republic. Weathered captain, navy tricorn, charcoal coat, red sash and a folded maritime letter. |
| `cree.png` | Fictional representative of the Cree Council. Older woman with greying braids and a tanned-hide and fur-edged shoulder wrap with subdued quillwork. |
| `algonquin.png` | Fictional representative of the Algonquin Council. Mature diplomat with tied-back hair, a smoked-hide mantle, woven sash and small shell pendant. |
| `haida.png` | Fictional representative of the Haida Council. Older diplomat in a wide twined spruce-root rain hat and a cedar-fibre shoulder wrap. [Haida weaving reference](https://www.historymuseum.ca/teachers-zone/haida-arts-and-technologies/formline-design/exploring-a-traditional-woven-haida-hat/) |
| `maya.png` | Fictional representative of the Maya Council. Mature woman with braided hair, a cream cotton huipil with a red and indigo border, and modest jade ornaments. |

Export opaque RGB PNGs at **235 × 300 px** for European monarchs and the pirate governor, and **400 × 400 px** for Indigenous leaders. Export one **200 × 237 px** JPEG per Founding Father. Mercenary leaders use JPEGs at their existing individual dimensions. Scale proportionally and check the framing at the exported size.

Each European culture shares one ruler name and portrait with its royal
expeditionary profile. Keep the portrait declaration on the culture's
ordinary nation profile. Store European portraits and the pirate governor in
`monarch_europe`, Indigenous leader portraits in `monarch_native`, Founding
Fathers in `foundingFathers` and mercenary leaders in `mercenaries`.

The shared `mercenaries/placeholder.jpg` is an anonymous officer. Keep it
available for missing mercenary portraits. For additional portraits, use
the historical likeness of the named sitter alongside the painting-style
reference.

- Willem of Hessen-Hanau. [Portrait by Anton Wilhelm Tischbein, Museen Hanau](https://www.museen-hanau.de/sammlung/objekt-der-woche/048-erbprinz-wilhelm-ix-von-hessen-kassel)
- Frederick Charles Augustus of Waldeck. [Portrait by Johann Friedrich August Tischbein](https://commons.wikimedia.org/wiki/File:Friedrich_Karl_August_von_Waldeck.jpg)
- Charles-Daniel de Meuron. [Historical portrait](https://commons.wikimedia.org/wiki/File:Portrait_of_Charles-Daniel_de_Meuron.jpg)
