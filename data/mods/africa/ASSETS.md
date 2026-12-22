# Africa artwork manifest

## Interface panels

Five opaque 300 × 400 PNG swatches in `graphics/skin/backgrounds/` provide the woven raffia surfaces. `skin.properties` maps them to the lightest, medium, dark, darker and darkest panel backgrounds. Each swatch uses the full pixel palette of its matching FreeCol wood texture. The source prompt called for flat, evenly lit handwoven raffia with subtle stepped diamonds and diagonal bands, sized for text-heavy historical game panels. Built-in ImageGen produced the source texture.

The menu bar, menus and standard button backgrounds reuse those swatches. Four 50 × 50 PNGs in `graphics/skin/order-buttons/round/` apply the weave to the centres of the shared order and minimap plates. Each uses the existing plate's colour distribution, alpha and rim pixels for its normal, hover, pressed or disabled state.

Paths are relative to the mod, except `base/` references, which point into `data/base`. All transparent sprites keep the normal FreeCol anchors. Existing shared assets are unchanged.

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

Foot sprites are 40 × 72, mounted sprites 72 × 96, with existing ground anchors. The four brave roles have five families. West also covers Akan, Yoruba and Kongo; Sahel covers Songhai; East covers Ethiopia and Swahili; Pastoral covers Mutapa and Khoikhoi. Auxiliary roles use the shared West family. Converted Native has six dedicated role sprites. Coat masks for the new sprites share their exact dimensions and use restrained garment coverage for national tinting.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.unit.model.unit.indianConvert` | `graphics/units/natives_colonial/indianConvert.png` | 40 × 72 | base/graphics/units/natives_colonial/indianConvert.png | Phase 2 |
| `image.unit.model.unit.indianConvert.scout` | `graphics/units/natives_colonial/indianConvert.scout.png` | 72 × 96 | base/graphics/units/scout/scout.png | Phase 2 |
| `image.unit.model.unit.indianConvert.pioneer` | `graphics/units/natives_colonial/indianConvert.pioneer.png` | 40 × 72 | base/graphics/units/pioneer/pioneer.png | Phase 2 |
| `image.unit.model.unit.indianConvert.soldier` | `graphics/units/natives_colonial/indianConvert.soldier.png` | 40 × 72 | base/graphics/units/natives_colonial/nativeSoldier.png | Phase 2 |
| `image.unit.model.unit.indianConvert.dragoon` | `graphics/units/natives_colonial/indianConvert.dragoon.png` | 72 × 96 | base/graphics/units/soldier/cavalry/dragoon.png | Phase 2 |
| `image.unit.model.unit.indianConvert.missionary` | `graphics/units/natives_colonial/indianConvert.missionary.png` | 40 × 72 | base/graphics/units/missionary/missionary.png | Phase 2 |
| `image.unit.model.unit.brave` | `graphics/units/natives_tribal/west/brave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.png | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave` | `graphics/units/natives_tribal/west/brave.mountedBrave.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave.png | Phase 2 |
| `image.unit.model.unit.brave.armedBrave` | `graphics/units/natives_tribal/west/brave.armedBrave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave.png | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon` | `graphics/units/natives_tribal/west/brave.nativeDragoon.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon.png | Phase 2 |
| `image.unit.model.unit.nativeAuxiliary` | `graphics/units/natives_tribal/west/brave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.scout` | `graphics/units/natives_tribal/west/brave.mountedBrave.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.soldier` | `graphics/units/natives_tribal/west/brave.armedBrave.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.dragoon` | `graphics/units/natives_tribal/west/brave.nativeDragoon.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon.png | Shared phase 2 art |
| `image.unit.model.unit.brave.coatmask` | `graphics/units/natives_tribal/west/brave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave-bandsmask.png | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.coatmask` | `graphics/units/natives_tribal/west/brave.armedBrave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave-bandsmask.png | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.coatmask` | `graphics/units/natives_tribal/west/brave.mountedBrave.coatmask.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave-bandsmask.png | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.coatmask` | `graphics/units/natives_tribal/west/brave.nativeDragoon.coatmask.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon-bandsmask.png | Phase 2 |
| `image.unit.model.unit.nativeAuxiliary.coatmask` | `graphics/units/natives_tribal/west/brave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.soldier.coatmask` | `graphics/units/natives_tribal/west/brave.armedBrave.coatmask.png` | 40 × 72 | base/graphics/units/natives_tribal/brave.armedBrave-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.scout.coatmask` | `graphics/units/natives_tribal/west/brave.mountedBrave.coatmask.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.mountedBrave-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.nativeAuxiliary.dragoon.coatmask` | `graphics/units/natives_tribal/west/brave.nativeDragoon.coatmask.png` | 72 × 96 | base/graphics/units/natives_tribal/brave.nativeDragoon-bandsmask.png | Shared phase 2 art |
| `image.unit.model.unit.indianConvert.dragoon.coatmask` | `graphics/units/natives_colonial/indianConvert.dragoon.coatmask.png` | 72 × 96 | base/graphics/units/soldier/cavalry/dragoon-coatmask.png | Phase 2 |
| `image.unit.model.unit.indianConvert.soldier.coatmask` | `graphics/units/natives_colonial/indianConvert.soldier.coatmask.png` | 40 × 72 | base/graphics/units/natives_colonial/nativeSoldier-coatmask.png | Phase 2 |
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
| `image.unit.model.unit.brave.mutapa` | `graphics/units/natives_tribal/pastoral/brave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.mutapa.coatmask` | `graphics/units/natives_tribal/pastoral/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.khoikhoi` | `graphics/units/natives_tribal/pastoral/brave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.khoikhoi.coatmask` | `graphics/units/natives_tribal/pastoral/brave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.berber` | `graphics/units/natives_tribal/berber/brave.armedBrave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.sahel` | `graphics/units/natives_tribal/sahel/brave.armedBrave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.east` | `graphics/units/natives_tribal/east/brave.armedBrave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.east.coatmask` | `graphics/units/natives_tribal/east/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.pastoral` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.png` | 40 × 72 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.armedBrave.songhai` | `graphics/units/natives_tribal/sahel/brave.armedBrave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.ethiopian` | `graphics/units/natives_tribal/east/brave.armedBrave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.swahili` | `graphics/units/natives_tribal/east/brave.armedBrave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.mutapa` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.mutapa.coatmask` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.khoikhoi` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.png` | 40 × 72 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.armedBrave.khoikhoi.coatmask` | `graphics/units/natives_tribal/pastoral/brave.armedBrave.coatmask.png` | 40 × 72 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.berber` | `graphics/units/natives_tribal/berber/brave.mountedBrave.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.sahel` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.east` | `graphics/units/natives_tribal/east/brave.mountedBrave.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.east.coatmask` | `graphics/units/natives_tribal/east/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.pastoral` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.mountedBrave.songhai` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.ethiopian` | `graphics/units/natives_tribal/east/brave.mountedBrave.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.swahili` | `graphics/units/natives_tribal/east/brave.mountedBrave.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.mutapa` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.mutapa.coatmask` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.khoikhoi` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.mountedBrave.khoikhoi.coatmask` | `graphics/units/natives_tribal/pastoral/brave.mountedBrave.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.berber` | `graphics/units/natives_tribal/berber/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.berber.coatmask` | `graphics/units/natives_tribal/berber/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.sahel` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.sahel.coatmask` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.east` | `graphics/units/natives_tribal/east/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.east.coatmask` | `graphics/units/natives_tribal/east/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.pastoral` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.pastoral.coatmask` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Phase 2 |
| `image.unit.model.unit.brave.nativeDragoon.songhai` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.songhai.coatmask` | `graphics/units/natives_tribal/sahel/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.ethiopian` | `graphics/units/natives_tribal/east/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.ethiopian.coatmask` | `graphics/units/natives_tribal/east/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.swahili` | `graphics/units/natives_tribal/east/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.swahili.coatmask` | `graphics/units/natives_tribal/east/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.mutapa` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.mutapa.coatmask` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.khoikhoi` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.png` | 72 × 96 | shared family reference | Shared phase 2 art |
| `image.unit.model.unit.brave.nativeDragoon.khoikhoi.coatmask` | `graphics/units/natives_tribal/pastoral/brave.nativeDragoon.coatmask.png` | 72 × 96 | matching sprite silhouette | Shared phase 2 art |

## Native ruler and first contact portraits

400 × 400 opaque painterly portraits used both by the native ruler accessor and first contact. The generic historical first-contact illustration remains deferred.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.flavor.event.meeting.berber` | `graphics/nation/monarch_native/berber.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.berber` | `graphics/nation/monarch_native/berber.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.songhai` | `graphics/nation/monarch_native/songhai.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.songhai` | `graphics/nation/monarch_native/songhai.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.akan` | `graphics/nation/monarch_native/akan.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.akan` | `graphics/nation/monarch_native/akan.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.kongo` | `graphics/nation/monarch_native/kongo.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.kongo` | `graphics/nation/monarch_native/kongo.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.ethiopian` | `graphics/nation/monarch_native/ethiopian.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.ethiopian` | `graphics/nation/monarch_native/ethiopian.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.swahili` | `graphics/nation/monarch_native/swahili.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.swahili` | `graphics/nation/monarch_native/swahili.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.mutapa` | `graphics/nation/monarch_native/mutapa.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.mutapa` | `graphics/nation/monarch_native/mutapa.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.khoikhoi` | `graphics/nation/monarch_native/khoikhoi.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.khoikhoi` | `graphics/nation/monarch_native/khoikhoi.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |
| `image.flavor.event.meeting.yoruba` | `graphics/nation/monarch_native/yoruba.png` | 400 × 400 | shared family reference | Shared phase 2 art |
| `image.flavor.monarch.model.nation.yoruba` | `graphics/nation/monarch_native/yoruba.png` | 400 × 400 | base/graphics/art/events/meet_natives.png | Phase 2 |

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

See the [Brandenburg mod artwork](../brandenburg/README.md). The heraldic charge, monarch portrait and Europe backdrop now belong to that mod.

## Deferred historical illustrations

These five hooks still use the Phase 1 fallbacks pending the historical illustration phase. Culture-specific portraits supply native first contact in this phase.

| Resource key | File | Canvas | Style or technical reference | Status |
| --- | --- | --- | --- | --- |
| `image.flavor.event.firstLanding` | `base/graphics/art/events/first_landing.png` | 800 × 600 | base/graphics/art/events/first_landing.png | Deferred illustration |
| `image.flavor.event.discoverPacific` | `base/graphics/art/events/discovery_pacific.png` | 800 × 600 | base/graphics/art/events/discovery_pacific.png | Deferred illustration |
| `image.flavor.event.meeting.natives` | `base/graphics/art/events/meet_natives.png` | 800 × 600 | base/graphics/art/events/meet_natives.png | Deferred illustration |
| `image.flavor.event.raidIndian` | `base/graphics/art/events/attack_indian.png` | 800 × 600 | base/graphics/art/events/attack_indian.png | Deferred illustration |
| `image.flavor.event.raidColonists` | `base/graphics/art/events/attack_colonists.png` | 800 × 600 | base/graphics/art/events/attack_colonists.png | Deferred illustration |

## Mod preview

[Mod splash](previews/splash.jpg), 1040 × 580.

## Generation prompt set

The built-in image generation tool was used with a reference sheet of current local terrain, settlements, units, goods and a monarch portrait. The generation briefs were:

- Goods and resources. A transparent 4 × 3 atlas of raw nuggets, tusks, pepper sack, salt, folded hides, finished leatherwork, gold outcrop, elephant, pepper plant, salt crust, hunting antelope and a small antelope herd. Sunny upper-left lighting and silhouettes readable at 32 pixels.
- Settlements. Two transparent 4 × 3 atlas prompts, four cultures per atlas and one detached building per cell. Rows depict two distinct dwellings and a communal landmark. The first atlas covers Berber, Songhai, Akan/Yoruba and Kongo; the second covers Ethiopian, Swahili, Mutapa and Khoikhoi architecture. Strict elevated 2:1 view, upper-left lighting and transparent edges; no baked streets, ground, enclosing walls, flags or people. Assembly uses the approved native floor slots and checks every mission silhouette. A separate generated Hunting Grounds sprite shows a single pale hide on a timber rack at 64 × 48.
- Terrain. A 2 × 2 overhead sheet of Saharan sand, dry Sahel grasses, wooded-savanna grass without tree crowns and muted Mediterranean scrub. A separate transparent 4 × 2 miombo/acacia tree atlas supplies river-compatible overlays.
- Sprites. Historical painterly 3/4-view atlases with visible feet. West African, Berber, Sahelian, East African and southern pastoral families each have foot, armed foot, mounted and mounted armed roles. A separate 3 × 2 Converted Native atlas shows civilian, scout, pioneer, soldier, dragoon and missionary. Gold Miner, Hunter and Leatherworker follow European civilian workwear references.
- Portraits. Ten original historical-style painted portraits in two rows, using restrained period dress and dark warm backgrounds for the nine rulers and Frederick William.
- Emden. A new warm 17th-century harbor derived from the camera geometry of the Dutch scene, with low brick waterfront buildings, teal open water over the left two thirds and an empty stone quay in the right third.
