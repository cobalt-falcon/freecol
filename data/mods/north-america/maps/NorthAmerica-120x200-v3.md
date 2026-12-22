# North America 120x200, v3

Requires **North America 1.0.0** (`north-america`) enabled via **Mods** in the
main menu. Works with both Classic and FreeCol rules. Select **Load an existing
map**, choose **North America (120x200, v3)**, and enable the import of bonuses,
rumours and settlements. Choose **Historical** starting positions to use each
European nation's designated arrival area. Disabling those imports intentionally
uses the corresponding generation settings instead.

The mod adds Cree, Algonquin, Haida and Maya. It preserves all existing nations,
goods, units, terrain and game options. Inca and Tupi have no settlements on this
map. New nations use existing generic native art and native heraldry in their
national colours; there is no new graphics pack.

## Map and settlements

24,000 tiles, 182 regions, 1,345 resources, 124 lost city rumours and 113 fixed
native settlements. Eight European arrival zones each contain 18 water tiles.
The 26 land tiles at the 13 designated river crossings stay unoccupied and unowned.

| Nation | Small | Medium | Large |
| --- | ---: | ---: | ---: |
| Aztec | 0 | 12 | 2 |
| Maya | 0 | 9 | 2 |
| Arawak | 9 | 2 | 0 |
| Cherokee | 0 | 10 | 2 |
| Iroquois | 0 | 9 | 2 |
| Sioux | 10 | 2 | 0 |
| Apache | 9 | 2 | 0 |
| Cree | 13 | 2 | 0 |
| Algonquin | 0 | 8 | 2 |
| Haida | 0 | 4 | 2 |

Each nation retains its original capital. Sizes follow the current nation
settlement patterns. Small settlements have territory radius 1; medium and large
settlements radius 2. Initial population is within the current size bounds
(3–5, 5–8, 8–12), totalling 753 braves instead of the old 810. Native trade goods
are initialized by the normal map importer when creating a game.

The supplied economic terrain, region names, rivers, improvements, resources,
rumours, sea access and starting areas are preserved. Ownership and population
were migrated using the game's own three-size implementation; reserved crossings
were then left free. No global rule or specification file needs manual patching.

## Scope and verification

Based on the supplied `FreeCol_NorthAmerica_v3.zip`, including its adjusted V2
terrain. Settlement placement is a gameplay abstraction inspired by 1492; names
and tribal groupings are not a precise reconstruction of one historical moment.

Verified ZIP/XML integrity, object references, retained geography and starting
areas, three settlement sizes, population bounds, territory radii and capitals.
Tested real server startup with all eight European nations in their historical
arrival zones, native economy and AI turns, settlement artwork, map-editor
save/reload, and game save/reload with the versioned mod dependency.
