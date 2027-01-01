# North America

Adds four native nations: Cree, Algonquin, Haida and Maya. Enable this mod from
the main menu before creating a game with North America 120x200 v3.
The eight base native nations, terrain, economy, units and game options remain
unchanged. The map contains ten nations; Inca and Tupi have no settlements there.

Uses existing native settlement artwork and native heraldry over each nation's
colour. Maya inherit the existing Aztec settlement rules. This is a gameplay
roster, not a reconstruction of unified states or boundaries in 1492.

Settlement patterns: Cree moreSmaller; Algonquin, Haida and Maya fewerLarger.
All sizes, growth, territory, AI and diplomacy use the normal game mechanisms.

## Negotiation artwork

The [nation layers](graphics/nation/negotiation_people) follow the [base artwork guide](../../base/graphics/negotiation/_prompt.md).
Cree, Algonquin, Haida and Maya each have an unarmed resident group, an armed guard group and a leader shared by both.
The eight base nations use their existing nation layers. Each new 640 × 320 cutout has a matching grayscale `_mask` for selected cloth.

Built-in ImageGen used the mod's `meet_the_X` scenes for leader likenesses and its `brave` and `brave.armedBrave` sprites for group clothing and silhouettes. The prompts place whole figures in small groups on the left and a separate, right-facing leader on the right.

| Nation | Group references | Leader details |
|---|---|---|
| Cree | Long belted coats with light edging and fur-lined hoods | Rounded fur cap, broad fur collar and embroidered winter coat |
| Algonquin | Wrapped russet tunics, dark leggings and woven baskets | Long hair, fur mantle and floral embroidery |
| Haida | Woven rain hats, tan wraps and dark patterned borders | Conical hat, fringed blanket and its original formline pattern |
| Maya | Ochre wrap tunics, woven panels and sandals | Green feather crest, jade ornaments and spotted mantle |

### Capital portraits

The four council representatives appear at their capitals as `native_NATION_chief.png`, with a matching `_chief_mask.png` in the same nation folder. The eight base nations inherit their existing capital portraits. Built-in ImageGen used the corresponding `monarch_native` portrait for the face and costume and the negotiation foreground for pose, brushwork, transparency and framing.

- Cree. The older council representative with greying braids and a fur-edged wrap.
- Algonquin. The council representative with tied-back hair, a smoked-hide mantle and a shell pendant.
- Haida. The council representative in a twined rain hat and a cedar-fibre wrap.
- Maya. The woman representing the council, with braided hair, a cream huipil and jade ornaments.
