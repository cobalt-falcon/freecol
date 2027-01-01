# Africa artwork manifest

## Interface panels

Five opaque 300 × 400 PNG swatches in `graphics/skin/backgrounds/` provide the woven raffia surfaces. `skin.properties` maps them to the lightest, medium, dark, darker and darkest panel backgrounds. Each swatch uses the full pixel palette of its matching FreeCol wood texture. The source prompt called for flat, evenly lit handwoven raffia with subtle stepped diamonds and diagonal bands, sized for text-heavy historical game panels. Built-in ImageGen produced the source texture.

The menu bar, menus and standard button backgrounds reuse those swatches. Four 50 × 50 PNGs in `graphics/skin/order-buttons/round/` apply the weave to the centres of the shared order and minimap plates. Each uses the existing plate's colour distribution, alpha and rim pixels for its normal, hover, pressed or disabled state.

Paths are relative to the mod, except `base/` references, which point into `data/base`. All transparent sprites keep the normal FreeCol anchors. Existing shared assets are unchanged.

## Negotiation pictures

The [base negotiation art guide](../../base/graphics/negotiation/_prompt.md) defines the composition and file naming. The general Africa layers are in `graphics/negotiation/`. FreeCol finds the people by filename and loads the landscape and sky assignments from `skin.properties`.

| Layer | Files | ImageGen brief |
| --- | --- | --- |
| Terrain, 1280 × 336 | `terrain/sandDesert.png`, `terrain/drySavannah.png`, `terrain/woodedSavannah.png`, `terrain/mediterraneanScrub.png` | Sahara dunes, open dry Sahel with reddish soil and sparse grass, leafy savannah woodland, and rocky Maghrebi scrub. Keep the sky transparent and the centre quiet. |
| Sky, 1280 × 336 | `sky/dry.png`, `sky/humid.png`, `sky/temperate.png` | Warm clear Sahel haze, sunlit humid coastal clouds, and a bright coastal sky with light clouds. |
| Letters, 1280 × 336 | `picture_background.png` | A quiet African coast with distant headlands and sunlit coastal grass. |
| People, 640 × 320 | `people/native_background.png`, `people/native_armed_background.png`, `people/native_foreground.png` | The existing meeting sprites establish framing and paint texture, and the African first-contact illustration establishes the costume palette. Draw a compact civilian group, two small clusters of guards holding bows, spears or shields, and a single unarmed elder in a cream mantle with a blue cloth wrap. |
| Cape scouts, 640 × 320 | `people/scout_17_*.png`, `people/scout_18_*.png` | Late seventeenth-century Cape expedition guides with practical felt hats, travel ledgers, a packhorse and supplies. Eighteenth-century trekboer parties with plain riding and work clothes, leather tack, an ox wagon and horseback travel. Paint full figures in small, subdued groups and use stronger detail on separate leaders. Reserve blue cloth for the national-colour mask. [Early Cape expeditions](https://sahistory.org.za/people/simon-van-der-stel), [eighteenth-century trekboers](https://sahistory.org.za/classroom/grade-7/colonisation-cape-17th-and-18th-centuries). |

The civilian and guard scenes share the same leader. These are the general layers for all nine African nations. The three matching grayscale `_mask` files limit national colour to selected cloth. Built-in ImageGen produced the artwork.

The Cape scout layers have two background groups per century, two seventeenth-century leaders and three eighteenth-century leaders. Each layer has its own grayscale mask. FreeCol loads these variants by filename while the Africa mod is active.

### Nation layers

The [nation layers](graphics/nation/negotiation_people) use `native_NATION_background` for the unarmed residents, `native_armed_NATION_background` for the guards and `native_NATION_foreground` for their shared leader. The suffix follows the first-contact picture, including `berbers` and `ethiopians`. Each 640 × 320 PNG has its own grayscale `_mask`. The general Africa layers serve as fallback.

Built-in ImageGen used each mod `meet_the_X` picture for the leader and the associated `brave` and `brave.nativeWarrior` units for the groups. The prompts place the residents in small gatherings and the guards in clusters, with separate, right-facing leaders and selected blue cloth for the national-colour mask.

| Nation | Group references | Leader details |
|---|---|---|
| Akan | Layered ochre wraps, woven checks and a worked vessel | Gold jewellery and yellow-green checked wrap |
| Berbers | Indigo outer robes, wrapped trousers and light turbans | Ivory turban and indigo mantle |
| Ethiopians | Pale wraps with narrow coloured borders | White wrap, gold embroidery and blue mantle |
| Khoikhoi | Hide wraps, baskets and simple earthenware | Mottled hide shoulder cloak and bead necklaces |
| Kongo | Ochre and rust geometric wraps and woven goods | Woven cap, pale fringe and black-and-ochre pattern |
| Mutapa | Indigo wraps with ivory edging and dark pottery | Indigo-and-ivory mantle, gold band and red beads |
| Songhai | Striped robes in gold, ochre and cream | White turban and blue robe with pale embroidery |
| Swahili | Light cotton layers with coloured edges and folded textiles | Patterned turban and green robe |
| Yoruba | Indigo-and-cream patterned wraps and pottery | Beaded crown, coral necklaces and indigo robe |

### Capital portraits

Each capital uses `native_NATION_chief.png` and its matching `native_NATION_chief_mask.png` from the nation folder. Built-in ImageGen used the matching `monarch_native` portrait for the face and costume. The negotiation foreground established brushwork, right-facing placement, transparent background and the 640 × 320 framing.

| Nation | Referenced capital sitter and costume |
|---|---|
| Akan | Council elder in a gold-and-umber geometric wrap |
| Berbers | Amghar with a grey beard, ivory turban and pale robe |
| Ethiopians | Negus in a red-and-gold mantle over a dark embroidered tunic |
| Khoikhoi | Council headman with a narrow headband and a tawny hide cloak |
| Kongo | Manikongo in dark claret velvet with a gold cross |
| Mutapa | Mwene Mutapa in an ivory geometric mantle with a plain arm band |
| Songhai | Askia Muhammad with a cream turban, embroidered navy mantle and staff |
| Swahili | Sultan in a cream turban and a dark coat with gold embroidery |
| Yoruba | Alaafin in a folded cap and a pale embroidered court robe |

## Terrain

The tile footprint reuses the 128 × 64 isometric ground alpha. Each family has three automatically discovered `center0.png` to `center2.png` variants beside the mapped centre. Existing coastlines, transitions, roads and river layers compose with the ground.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.tile.model.tile.sandDesert.center` | `graphics/map/terrain/sandDesert/center0.png` | 128 × 64 | base/graphics/map/terrain/flatlands/desert/center0.png | Phase 2 |
| `image.tile.model.tile.drySavannah.center` | `graphics/map/terrain/drySavannah/center0.png` | 128 × 64 | base/graphics/map/terrain/flatlands/plains/center0.png | Phase 2 |
| `image.tile.model.tile.woodedSavannah.center` | `graphics/map/terrain/woodedSavannah/center0.png` | 128 × 64 | base/graphics/map/terrain/flatlands/savannah/center0.png | Phase 2 |
| `image.tile.model.tile.mediterraneanScrub.center` | `graphics/map/terrain/mediterraneanScrub/center0.png` | 128 × 64 | base/graphics/map/terrain/flatlands/prairie/center0.png | Phase 2 |

## Wooded Savannah overlays

128 × 84 transparent overlays. Twelve stable compositions are available without a river. The fifteen four-bit river styles each have three compositions. The bit order is NE, SE, SW, NW. Trees are cutouts from original generated miombo/acacia art, assembled in layouts with an open river corridor.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.tileforest.model.tile.woodedSavannah` | `graphics/map/terrain/woodedSavannah/trees.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_b` | `graphics/map/terrain/woodedSavannah/trees.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_c` | `graphics/map/terrain/woodedSavannah/trees.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_d` | `graphics/map/terrain/woodedSavannah/trees.phase_d.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_d.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_e` | `graphics/map/terrain/woodedSavannah/trees.phase_e.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_e.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_f` | `graphics/map/terrain/woodedSavannah/trees.phase_f.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_f.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_g` | `graphics/map/terrain/woodedSavannah/trees.phase_g.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_g.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_h` | `graphics/map/terrain/woodedSavannah/trees.phase_h.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_h.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_i` | `graphics/map/terrain/woodedSavannah/trees.phase_i.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_i.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_j` | `graphics/map/terrain/woodedSavannah/trees.phase_j.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_j.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_k` | `graphics/map/terrain/woodedSavannah/trees.phase_k.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_k.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.phase_l` | `graphics/map/terrain/woodedSavannah/trees.phase_l.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical_phase_l.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0001` | `graphics/map/terrain/woodedSavannah/trees.s0001.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0001.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0001.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0001.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0001_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0001.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0001.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0001_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0010` | `graphics/map/terrain/woodedSavannah/trees.s0010.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0010.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0010.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0010.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0010_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0010.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0010.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0010_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0011` | `graphics/map/terrain/woodedSavannah/trees.s0011.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0011.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0011.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0011.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0011_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0011.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0011.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0011_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0100` | `graphics/map/terrain/woodedSavannah/trees.s0100.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0100.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0100.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0100.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0100_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0100.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0100.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0100_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0101` | `graphics/map/terrain/woodedSavannah/trees.s0101.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0101.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0101.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0101.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0101_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0101.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0101.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0101_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0110` | `graphics/map/terrain/woodedSavannah/trees.s0110.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0110.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0110.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0110.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0110_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0110.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0110.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0110_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0111` | `graphics/map/terrain/woodedSavannah/trees.s0111.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0111.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0111.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s0111.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0111_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s0111.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s0111.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical0111_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1000` | `graphics/map/terrain/woodedSavannah/trees.s1000.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1000.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1000.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1000.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1000_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1000.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1000.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1000_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1001` | `graphics/map/terrain/woodedSavannah/trees.s1001.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1001.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1001.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1001.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1001_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1001.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1001.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1001_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1010` | `graphics/map/terrain/woodedSavannah/trees.s1010.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1010.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1010.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1010.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1010_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1010.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1010.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1010_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1011` | `graphics/map/terrain/woodedSavannah/trees.s1011.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1011.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1011.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1011.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1011_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1011.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1011.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1011_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1100` | `graphics/map/terrain/woodedSavannah/trees.s1100.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1100.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1100.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1100.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1100_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1100.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1100.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1100_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1101` | `graphics/map/terrain/woodedSavannah/trees.s1101.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1101.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1101.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1101.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1101_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1101.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1101.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1101_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1110` | `graphics/map/terrain/woodedSavannah/trees.s1110.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1110.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1110.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1110.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1110_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1110.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1110.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1110_phase_c.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1111` | `graphics/map/terrain/woodedSavannah/trees.s1111.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1111.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1111.phase_b` | `graphics/map/terrain/woodedSavannah/trees.s1111.phase_b.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1111_phase_b.png | Phase 2 |
| `image.tileforest.model.tile.woodedSavannah.s1111.phase_c` | `graphics/map/terrain/woodedSavannah/trees.s1111.phase_c.png` | 128 × 84 | base/graphics/map/terrain/forest/savannah_tropical/savannah_tropical1111_phase_c.png | Phase 2 |

## Map resources

RGBA icons at 64 × 48 with an isolated ground footprint. Stored goods use different silhouettes. Game uses a herd of antelope. Hunting Grounds uses a tan hide drying on a timber rack, making the two resources distinguishable by silhouette. Both retain their rules.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.tileitem.model.resource.gold` | `graphics/map/terrain_bonus/gold.png` | 64 × 48 | graphics/goods/gold.png | Phase 2 |
| `image.tileitem.model.resource.elephants` | `graphics/map/terrain_bonus/elephants.png` | 64 × 48 | graphics/goods/ivory.png | Phase 2 |
| `image.tileitem.model.resource.pepper` | `graphics/map/terrain_bonus/pepper.png` | 64 × 48 | base/graphics/map/terrain_bonus/tobacco.png | Phase 2 |
| `image.tileitem.model.resource.salt` | `graphics/map/terrain_bonus/salt.png` | 64 × 48 | base/graphics/map/terrain_bonus/minerals.png | Phase 2 |
| `image.tileitem.model.resource.furs` | `graphics/map/terrain_bonus/huntingGrounds.png` | 64 × 48 | base/graphics/map/terrain_bonus/furs.png | Phase 2 |
| `image.tileitem.model.resource.game` | `graphics/map/terrain_bonus/game.png` | 64 × 48 | shared family reference | Phase 2 |

## Goods

RGBA, 32 × 32, centred with transparent padding. Hides and Leather Goods retain the compatibility IDs `furs` and `coats`.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.icon.model.goods.gold` | `graphics/goods/gold.png` | 32 × 32 | graphics/goods/gold.png | Phase 2 |
| `image.icon.model.goods.ivory` | `graphics/goods/ivory.png` | 32 × 32 | graphics/goods/ivory.png | Phase 2 |
| `image.icon.model.goods.spices` | `graphics/goods/spices.png` | 32 × 32 | base/graphics/goods/tobacco.png | Phase 2 |
| `image.icon.model.goods.salt` | `graphics/goods/salt.png` | 32 × 32 | base/graphics/goods/sugar.png | Phase 2 |
| `image.icon.model.goods.furs` | `graphics/goods/hides.png` | 32 × 32 | base/graphics/goods/furs.png | Phase 2 |
| `image.icon.model.goods.coats` | `graphics/goods/leatherGoods.png` | 32 × 32 | base/graphics/goods/coats.png | Phase 2 |

## Native settlements

Buildings follow the native construction contract in the base settlement [layout](../../base/graphics/map/settlements/layout.json) and [style guide](../../base/graphics/map/settlements/styleguide.md). The [Africa floor registration](graphics/map/settlements/layout.json) uses the proven Arawak slot arrangement with a narrowed communal building reserve at B/C to leave room for the tall African roof silhouettes. Small, medium and large layers place **2, 4 and 7 buildings** independently. Each 128 × 96 PNG has a matching 512 × 384 `.size9.png`; both use the same positions and depth order. Yoruba shares Akan's architectural vocabulary with its own registration. The approved native ground and street layers, paired walls, flag-free mast and runtime flag are composed separately. The European missionary owner's mission house remains a separate layer and its footprint is clear at every size. The renderer selects A/B/C by visible settlement size, including for capitals.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.settlement.berber.buildings.a` | `graphics/map/settlements/berber/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_a.png | Phase 2 |
| `image.settlement.berber.buildings.b` | `graphics/map/settlements/berber/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_b.png | Phase 2 |
| `image.settlement.berber.buildings.c` | `graphics/map/settlements/berber/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_c.png | Phase 2 |
| `image.settlement.songhai.buildings.a` | `graphics/map/settlements/songhai/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/aztec/buildings_a.png | Phase 2 |
| `image.settlement.songhai.buildings.b` | `graphics/map/settlements/songhai/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/aztec/buildings_b.png | Phase 2 |
| `image.settlement.songhai.buildings.c` | `graphics/map/settlements/songhai/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/aztec/buildings_c.png | Phase 2 |
| `image.settlement.akan.buildings.a` | `graphics/map/settlements/akan/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/arawak/buildings_a.png | Phase 2 |
| `image.settlement.yoruba.buildings.a` | `graphics/map/settlements/yoruba/buildings_a.png` | 128 × 96 | shared West African family | Phase 2 |
| `image.settlement.akan.buildings.b` | `graphics/map/settlements/akan/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/arawak/buildings_b.png | Phase 2 |
| `image.settlement.yoruba.buildings.b` | `graphics/map/settlements/yoruba/buildings_b.png` | 128 × 96 | shared family reference | Phase 2 |
| `image.settlement.akan.buildings.c` | `graphics/map/settlements/akan/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/arawak/buildings_c.png | Phase 2 |
| `image.settlement.yoruba.buildings.c` | `graphics/map/settlements/yoruba/buildings_c.png` | 128 × 96 | shared West African family | Phase 2 |
| `image.settlement.kongo.buildings.a` | `graphics/map/settlements/kongo/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/generic_native/buildings_a.png | Phase 2 |
| `image.settlement.kongo.buildings.b` | `graphics/map/settlements/kongo/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/generic_native/buildings_b.png | Phase 2 |
| `image.settlement.kongo.buildings.c` | `graphics/map/settlements/kongo/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/generic_native/buildings_c.png | Phase 2 |
| `image.settlement.ethiopian.buildings.a` | `graphics/map/settlements/ethiopian/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_a.png | Phase 2 |
| `image.settlement.ethiopian.buildings.b` | `graphics/map/settlements/ethiopian/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_b.png | Phase 2 |
| `image.settlement.ethiopian.buildings.c` | `graphics/map/settlements/ethiopian/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_c.png | Phase 2 |
| `image.settlement.swahili.buildings.a` | `graphics/map/settlements/swahili/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/aztec/buildings_a.png | Phase 2 |
| `image.settlement.swahili.buildings.b` | `graphics/map/settlements/swahili/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/aztec/buildings_b.png | Phase 2 |
| `image.settlement.swahili.buildings.c` | `graphics/map/settlements/swahili/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/aztec/buildings_c.png | Phase 2 |
| `image.settlement.mutapa.buildings.a` | `graphics/map/settlements/mutapa/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_a.png | Phase 2 |
| `image.settlement.mutapa.buildings.b` | `graphics/map/settlements/mutapa/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_b.png | Phase 2 |
| `image.settlement.mutapa.buildings.c` | `graphics/map/settlements/mutapa/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/inca/buildings_c.png | Phase 2 |
| `image.settlement.khoikhoi.buildings.a` | `graphics/map/settlements/khoikhoi/buildings_a.png` | 128 × 96 | base/graphics/map/settlements/apache/buildings_a.png | Phase 2 |
| `image.settlement.khoikhoi.buildings.b` | `graphics/map/settlements/khoikhoi/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/apache/buildings_b.png | Phase 2 |
| `image.settlement.khoikhoi.buildings.c` | `graphics/map/settlements/khoikhoi/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/apache/buildings_c.png | Phase 2 |
| `image.tileitem.model.settlement.africaCity` | `graphics/map/settlements/songhai/buildings_b.png` | 128 × 96 | base/graphics/map/settlements/generic_native/buildings_b.png | Shared phase 2 art |
| `image.tileitem.model.settlement.africaCity.mission` | `graphics/map/settlements/songhai/buildings_b.png` | 128 × 96 | shared family reference | Shared phase 2 art |
| `image.tileitem.model.settlement.africaCity.capital` | `graphics/map/settlements/songhai/buildings_c.png` | 128 × 96 | base/graphics/map/settlements/generic_native/buildings_c.png | Shared phase 2 art |
| `image.tileitem.model.settlement.africaCity.capital.mission` | `graphics/map/settlements/songhai/buildings_c.png` | 128 × 96 | shared family reference | Shared phase 2 art |

## Native units and Converted Native

West covers Akan, Yoruba and Kongo. Sahel covers Songhai, and East covers Ethiopia and Swahili. Berber, Khoikhoi and Mutapa have their own artwork for all five roles. The generic Pastoral family supplies a separate fallback set. Auxiliary roles use the shared West family. Converted Native has six dedicated role sprites.

Each family has an unarmed `brave.png` and a matched `brave.nativeWarrior.png` carrying a bow and quiver. The painted figures follow the American unit camera, body scale and shading. Regional clothes and textiles distinguish the five families. The 40 × 72 sprites and 160 × 288 detail versions use the shared foot baseline. Each pose has its own `.coatmask.png` and `.coatmask.size9.png`, limited to the small woven waist sash. Musket infantry use 40 × 72 and 160 × 288 sprites. Mounted bow and musket variants use 72 × 96 and 288 × 384 sprites. Each keeps the identity and clothing of its resident, with a similarly framed chestnut horse across the mounted roles. Their separate masks tint the exposed waist sash.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.unit.model.unit.indianConvert` | `graphics/units/natives_colonial/nativeConvert.png` | 40 × 72 | base/graphics/units/natives_colonial/nativeConvert.png | Phase 2 |
| `image.unit.model.unit.indianConvert.scout` | `graphics/units/natives_colonial/nativeConvert.scout.png` | 72 × 96 | base/graphics/units/scout/scout.png | Phase 2 |
| `image.unit.model.unit.indianConvert.pioneer` | `graphics/units/natives_colonial/nativeConvert.pioneer.png` | 40 × 72 | base/graphics/units/pioneer/pioneer.png | Phase 2 |
| `image.unit.model.unit.indianConvert.soldier` | `graphics/units/natives_colonial/nativeConvert.soldier.png` | 40 × 72 | base/graphics/units/natives_colonial/nativeSoldier.png | Phase 2 |
| `image.unit.model.unit.indianConvert.dragoon` | `graphics/units/natives_colonial/nativeConvert.dragoon.png` | 72 × 96 | base/graphics/units/soldier/cavalry/dragoon.png | Phase 2 |
| `image.unit.model.unit.indianConvert.missionary` | `graphics/units/natives_colonial/nativeConvert.missionary.png` | 40 × 72 | base/graphics/units/missionary/missionary.png | Phase 2 |
| `image.unit.model.unit.brave` | `graphics/units/natives_tribal/west/brave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.png | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave` | `graphics/units/natives_tribal/west/brave.mountedBrave.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave.png | Phase 2 |
| `image.unit.model.unit.brave.armedBrave` | `graphics/units/natives_tribal/west/brave.armedBrave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave.png | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon` | `graphics/units/natives_tribal/west/brave.nativeDragoon.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon.png | Phase 2 |
| `image.unit.model.unit.nativeAuxiliary` | `graphics/units/natives_tribal/west/brave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.scout` | `graphics/units/natives_tribal/west/brave.mountedBrave.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.soldier` | `graphics/units/natives_tribal/west/brave.armedBrave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.dragoon` | `graphics/units/natives_tribal/west/brave.nativeDragoon.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon.png | Shared phase 2 art |
| `image.unit.model.unit.brave.coatmask` | `graphics/units/natives_tribal/west/brave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave-bandsmask.png | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.coatmask` | `graphics/units/natives_tribal/west/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | base/graphics/units/natives_tribal/brave.armedBrave-bandsmask.png | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.coatmask` | `graphics/units/natives_tribal/west/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | base/graphics/units/natives_tribal/brave.mountedBrave-bandsmask.png | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.coatmask` | `graphics/units/natives_tribal/west/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | base/graphics/units/natives_tribal/brave.nativeDragoon-bandsmask.png | Updated Africa art |
| `image.unit.model.unit.nativeAuxiliary.coatmask` | `graphics/units/natives_tribal/west/brave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.soldier.coatmask` | `graphics/units/natives_tribal/west/brave.armedBrave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.scout.coatmask` | `graphics/units/natives_tribal/west/brave.mountedBrave.coatmask.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.dragoon.coatmask` | `graphics/units/natives_tribal/west/brave.nativeDragoon.coatmask.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.indianConvert.dragoon.coatmask` | `graphics/units/natives_colonial/nativeConvert.dragoon.coatmask.png` | 72 × 96 | base/graphics/units/soldier/cavalry/dragoon-coatmask.png | Phase 2 |
| `image.unit.model.unit.indianConvert.soldier.coatmask` | `graphics/units/natives_colonial/nativeConvert.soldier.coatmask.png` | 40 × 72 | base/graphics/units/natives_colonial/nativeSoldier-coatmask.png | Phase 2 |
| `image.unit.model.unit.brave.berber` | `graphics/units/natives_tribal/berber/brave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.sahel` | `graphics/units/natives_tribal/sahel/brave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.east` | `graphics/units/natives_tribal/east/brave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.east.coatmask` | `graphics/units/natives_tribal/east/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.pastoral` | `graphics/units/natives_tribal/pastoral/brave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.songhai` | `graphics/units/natives_tribal/sahel/brave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.ethiopian` | `graphics/units/natives_tribal/east/brave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.swahili` | `graphics/units/natives_tribal/east/brave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.mutapa` | `graphics/units/natives_tribal/mutapa/brave.png` | 40 × 72 / 160 × 288 | dedicated painted resident | Dedicated pair |
| `image.unit.model.unit.brave.nativeWarrior.mutapa` | `graphics/units/natives_tribal/mutapa/brave.nativeWarrior.png` | 40 × 72 / 160 × 288 | dedicated painted archer | Dedicated pair |
| `image.unit.model.unit.brave.mutapa.coatmask` | `graphics/units/natives_tribal/mutapa/brave.coatmask.png` | 40 × 72 / 160 × 288 | tintable waist sash | Dedicated pair |
| `image.unit.model.unit.brave.nativeWarrior.mutapa.coatmask` | `graphics/units/natives_tribal/mutapa/brave.nativeWarrior.coatmask.png` | 40 × 72 / 160 × 288 | tintable waist sash | Dedicated pair |
| `image.unit.model.unit.brave.khoikhoi` | `graphics/units/natives_tribal/khoikhoi/brave.png` | 40 × 72 / 160 × 288 | dedicated painted resident | Dedicated pair |
| `image.unit.model.unit.brave.nativeWarrior.khoikhoi` | `graphics/units/natives_tribal/khoikhoi/brave.nativeWarrior.png` | 40 × 72 / 160 × 288 | dedicated painted archer | Dedicated pair |
| `image.unit.model.unit.brave.khoikhoi.coatmask` | `graphics/units/natives_tribal/khoikhoi/brave.coatmask.png` | 40 × 72 / 160 × 288 | tintable waist sash | Dedicated pair |
| `image.unit.model.unit.brave.nativeWarrior.khoikhoi.coatmask` | `graphics/units/natives_tribal/khoikhoi/brave.nativeWarrior.coatmask.png` | 40 × 72 / 160 × 288 | tintable waist sash | Dedicated pair |
| `image.unit.model.unit.brave.armedBrave.berber` | `graphics/units/natives_tribal/berber/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.sahel` | `graphics/units/natives_tribal/sahel/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.east` | `graphics/units/natives_tribal/east/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.east.coatmask` | `graphics/units/natives_tribal/east/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.pastoral` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.songhai` | `graphics/units/natives_tribal/sahel/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.ethiopian` | `graphics/units/natives_tribal/east/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.swahili` | `graphics/units/natives_tribal/east/brave.armedBrave.png` | 40 × 72 / 160 × 288 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.mutapa` | `graphics/units/natives_tribal/mutapa/brave.armedBrave.png` | 40 × 72 / 160 × 288 | dedicated painted variant | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.mutapa.coatmask` | `graphics/units/natives_tribal/mutapa/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.khoikhoi` | `graphics/units/natives_tribal/khoikhoi/brave.armedBrave.png` | 40 × 72 / 160 × 288 | dedicated painted variant | Updated Africa art |
| `image.unit.model.unit.brave.armedBrave.khoikhoi.coatmask` | `graphics/units/natives_tribal/khoikhoi/brave.armedBrave.coatmask.png` | 40 × 72 / 160 × 288 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.berber` | `graphics/units/natives_tribal/berber/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.sahel` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.east` | `graphics/units/natives_tribal/east/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.east.coatmask` | `graphics/units/natives_tribal/east/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.pastoral` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.songhai` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.ethiopian` | `graphics/units/natives_tribal/east/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.swahili` | `graphics/units/natives_tribal/east/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.mutapa` | `graphics/units/natives_tribal/mutapa/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | dedicated painted variant | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.mutapa.coatmask` | `graphics/units/natives_tribal/mutapa/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.khoikhoi` | `graphics/units/natives_tribal/khoikhoi/brave.mountedBrave.png` | 72 × 96 / 288 × 384 | dedicated painted variant | Updated Africa art |
| `image.unit.model.unit.brave.mountedBrave.khoikhoi.coatmask` | `graphics/units/natives_tribal/khoikhoi/brave.mountedBrave.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.berber` | `graphics/units/natives_tribal/berber/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.sahel` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.east` | `graphics/units/natives_tribal/east/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.east.coatmask` | `graphics/units/natives_tribal/east/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.pastoral` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.songhai` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.ethiopian` | `graphics/units/natives_tribal/east/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.swahili` | `graphics/units/natives_tribal/east/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | shared family reference | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.mutapa` | `graphics/units/natives_tribal/mutapa/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | dedicated painted variant | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.mutapa.coatmask` | `graphics/units/natives_tribal/mutapa/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.khoikhoi` | `graphics/units/natives_tribal/khoikhoi/brave.nativeDragoon.png` | 72 × 96 / 288 × 384 | dedicated painted variant | Updated Africa art |
| `image.unit.model.unit.brave.nativeDragoon.khoikhoi.coatmask` | `graphics/units/natives_tribal/khoikhoi/brave.nativeDragoon.coatmask.png` | 72 × 96 / 288 × 384 | matching sprite silhouette | Updated Africa art |

## Native ruler and first contact portraits

400 × 400 opaque painterly portraits used both by the native ruler accessor and first contact. The generic historical first-contact illustration remains deferred.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.flavor.monarch.model.nation.berber` | `graphics/nation/monarch_native/berber.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.songhai` | `graphics/nation/monarch_native/songhai.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.akan` | `graphics/nation/monarch_native/akan.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.kongo` | `graphics/nation/monarch_native/kongo.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.ethiopian` | `graphics/nation/monarch_native/ethiopian.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.swahili` | `graphics/nation/monarch_native/swahili.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.mutapa` | `graphics/nation/monarch_native/mutapa.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.khoikhoi` | `graphics/nation/monarch_native/khoikhoi.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |
| `image.flavor.monarch.model.nation.yoruba` | `graphics/nation/monarch_native/yoruba.png` | 400 × 400 | base/graphics/art/events/meet_the_iroquois.png | Phase 2 |

## Economic specialists

New civilian sprites use 40 × 72 RGBA. The Gold Miner continues to reuse generic European military, scout, pioneer and missionary role art.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.unit.model.unit.expertGoldMiner` | `graphics/units/gatherer/expertGoldMiner.png` | 40 × 72 | base/graphics/units/gatherer/expertSilverMiner.png | Phase 2 |
| `image.unit.model.unit.expertGoldMiner.scout` | `base/graphics/units/scout/scout.png` | 72 × 96 | base/graphics/units/scout/scout.png | Standard role art |
| `image.unit.model.unit.expertGoldMiner.pioneer` | `base/graphics/units/pioneer/pioneer.png` | 40 × 72 | base/graphics/units/pioneer/pioneer.png | Standard role art |
| `image.unit.model.unit.expertGoldMiner.soldier` | `base/graphics/units/soldier/soldier.png` | 40 × 72 | base/graphics/units/soldier/soldier.png | Standard role art |
| `image.unit.model.unit.expertGoldMiner.dragoon` | `base/graphics/units/soldier/cavalry/dragoon.png` | 72 × 96 | base/graphics/units/soldier/cavalry/dragoon.png | Standard role art |
| `image.unit.model.unit.expertGoldMiner.missionary` | `base/graphics/units/missionary/missionary.png` | 40 × 72 | base/graphics/units/missionary/missionary.png | Standard role art |
| `image.unit.model.unit.expertGoldMiner.soldier.coatmask` | `base/graphics/units/soldier/soldier-coatmask.png` | 40 × 72 | base/graphics/units/soldier/soldier-coatmask.png | Standard role art |
| `image.unit.model.unit.expertGoldMiner.dragoon.coatmask` | `base/graphics/units/soldier/cavalry/dragoon-coatmask.png` | 72 × 96 | base/graphics/units/soldier/cavalry/dragoon-coatmask.png | Standard role art |
| `image.unit.model.unit.expertFurTrapper` | `graphics/units/gatherer/expertFurTrapper.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.masterFurTrader` | `graphics/units/artisan/masterFurTrader.png` | 40 × 72 | shared family reference | Phase 2 |

## Brandenburg

See the [New Nations mod artwork](../new-nations/README.md). The heraldic charge, monarch portrait and Europe backdrop now belong to that mod.

## Deferred historical illustrations

These two hooks still use the Phase 1 fallbacks pending the historical illustration phase. First contact shows `graphics/art/events/meet_the_<name>.png` of this mod when it exists (for example `meet_the_berbers.png`), otherwise the general `meet_the_natives.png`, of which the mod has its own version. The mod has its own El Dorado picture, `graphics/art/events/el_dorado.png` (800 × 600); the game does not show that event yet. `graphics/art/events/explore_rumor.png` (800 × 600) is its own picture for the first explored rumour. `graphics/art/events/first_settlement.png` is its own picture for `firstSettlement`. `graphics/art/events/raid_colonists.png` is its own picture for `raidColonists`. `graphics/art/events/raid_natives.png` is its own picture for `raidNatives`. `graphics/art/events/entering_native_village.png` is its own picture for `enteringNativeVillage`. `graphics/art/events/first_european_contact.png` is its own picture for `firstEuropeanContact`. `graphics/art/events/attack_colonists.png` is its own picture for `attackColonists`. `graphics/art/events/attack_natives.png` is its own picture for `attackNatives`.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.flavor.event.firstLanding` | `base/graphics/art/events/first_landing.png` | 800 × 600 | base/graphics/art/events/first_landing.png | Deferred illustration |
| `image.flavor.event.discoverPacific` | `base/graphics/art/events/discovery_pacific.png` | 800 × 600 | base/graphics/art/events/discovery_pacific.png | Deferred illustration |

## Mod preview

[Mod splash](previews/splash.jpg), 1040 × 580.

## Generation prompt set

The built-in image generation tool was used with a reference sheet of current local terrain, settlements, units, goods and a monarch portrait. The generation briefs were:

- Goods and resources. A transparent 4 × 3 atlas of raw nuggets, tusks, pepper sack, salt, folded hides, finished leatherwork, gold outcrop, elephant, pepper plant, salt crust, hunting antelope and a small antelope herd. Sunny upper-left lighting and silhouettes readable at 32 pixels.
- Settlements. Two transparent 4 × 3 atlas prompts, four cultures per atlas and one detached building per cell. Rows depict two distinct dwellings and a communal landmark. The first atlas covers Berber, Songhai, Akan/Yoruba and Kongo; the second covers Ethiopian, Swahili, Mutapa and Khoikhoi architecture. Strict elevated 2:1 view, upper-left lighting and transparent edges; no baked streets, ground, enclosing walls, flags or people. Assembly uses the approved native floor slots and checks every mission silhouette. A separate generated Hunting Grounds sprite shows a single pale hide on a timber rack at 64 × 48.
- Terrain. A 2 × 2 overhead sheet of Saharan sand, dry Sahel grasses, wooded-savanna grass without tree crowns and muted Mediterranean scrub. A separate transparent 4 × 2 miombo/acacia tree atlas supplies river-compatible overlays.
- Sprites. Historical painterly 3/4-view atlases with visible feet. West African, Berber, Sahelian, East African and southern pastoral families each have foot, armed foot, mounted and mounted armed roles. A separate 3 × 2 Converted Native atlas shows civilian, scout, pioneer, soldier, dragoon and missionary. Gold Miner, Hunter and Leatherworker follow European civilian workwear references.
- Africa residents and traditional archers. Built-in ImageGen used the existing regional sprites for wardrobe and identity and the American brave sprites for the painted miniature finish, slightly elevated three-quarter camera and scale. Give each resident empty, relaxed hands and a slim brick-red sash. Edit that resident into its paired archer while preserving its face, wardrobe and silhouette. Add one visibly curved wooden bow held diagonally at rest, a fine bowstring and a quiver with visible arrows. Full-length figures on transparent backgrounds with both feet visible.
- Khoikhoi and Mutapa paired sprites. A tawny-grey sheepskin kaross and plain hide wrap distinguish the Khoikhoi. An indigo cotton waist wrap with cream borders and an ivory woven shoulder cloth distinguish Mutapa. Use the existing Africa sprites for painterly detail and staging. Keep the resident's hands empty. Edit each resident into a matched traditional archer holding a diagonally angled wooden bow with a quiver, preserving face and clothing. See the [Khoikhoi dress reference](https://open.uct.ac.za/server/api/core/bitstreams/f5b56af6-1cb5-4231-b8a7-cab0f0cc866b/content#page=12) and the [Zimbabwean plateau weaving reference](https://link.springer.com/article/10.1007/s10814-019-09133-w).
- Africa equipment variants. Built-in ImageGen used the corresponding African resident for face and textiles, and the American equipment sprite for pose, camera and miniature finish. Paint a readable flintlock held diagonally for the musket roles. Keep the mounted roles on a chestnut horse with plain tack, distinguishing the bow and quiver from the musket. Keep the entire figure and equipment on transparency. Register the exposed sash separately for owner tint.
- Portraits. Ten original historical-style painted portraits in two rows, using restrained period dress and dark warm backgrounds for the nine rulers and Frederick William.
- Emden. A new warm 17th-century harbor derived from the camera geometry of the Dutch scene, with low brick waterfront buildings, teal open water over the left two thirds and an empty stone quay in the right third.
