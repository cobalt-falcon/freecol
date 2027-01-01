# FreeCol: Africa

Africa is an expansion for the local FreeCol ruleset, set approximately in 1492–1800. It includes a handcrafted 150 × 200 map, African nations, terrain, settlements, people, goods and resources. Generated maps are also supported.

## Activate

Keep this directory unpacked at `data/mods/africa` in the FreeCol installation. The deferred historical illustration fallbacks and existing role variants borrow files relative to the installed `data/base`, so retain that directory structure. Enable **Africa** under **Preferences → Mods**, then start a **new game** using the **FreeCol** ruleset, or enter the map editor with the mod active. To start a standard game, disable Africa and start from the main menu. For the handcrafted `Africa_150x200.fsm` map, install both Africa and [New Nations](../new-nations/README.md). The map requests both mods when selected, because it defines a Brandenburg starting area. Random maps can use Africa on its own. New saves and editor exports record the active mod versions.

Treat this as a replacement for the older Africa prototype. Prototype saves with obsolete nations, goods or resources were not migrated. Africa is intended to be used on its own with the local FreeCol rules. Additive mods that bring in more nations can change the roster. Classic was not qualified for release.

The Africa interface uses handwoven raffia for its panel surfaces, menus and buttons. Each texture shares the full colour and brightness distribution of the corresponding base wood tone. The mod applies the skin automatically through `skin.properties`.

## Nations

The eight existing European powers retain their types, gameplay and expeditionary forces. The separate New Nations mod adds Brandenburg, Courland and the Ottoman Empire as optional European powers. Select the handcrafted Africa map to use all eight authored starts, including Brandenburg.

Native IDs are relative to `model.nation.`. Each nation has a capital suggestion followed by a list of regional settlement names, a ruler or title, and its own color and native learning weights. The first entry in the settlement list is reserved for the capital by the engine. Cities use the existing large-settlement parameters; villages and camps inherit their ordinary templates.

| ID | Nation | Settlement model | First capital suggestion | Emphasis in skills |
| --- | --- | --- | --- | --- |
| `berber` | Berbers | City | Tlemcen | Farming, ore |
| `songhai` | Songhai | City | Gao | Gold, farming |
| `akan` | Akan | Village | Bono Manso | Gold, farming |
| `yoruba` | Yoruba | City | Old Oyo | Farming, cotton, weaving |
| `kongo` | Kongo | Village | Mbanza Kongo | Farming, lumber |
| `ethiopian` | Ethiopians | City | Gondar | Farming, hunting |
| `swahili` | Swahili | City | Kilwa Kisiwani | Fishing, farming |
| `mutapa` | Mutapa | Village | Zvongombe | Gold, farming |
| `khoikhoi` | Khoikhoi | Camp | Goringhaiqua | Hunting, farming, scouting |

The historical names are scenario suggestions, including regional names for dispersed communities. Locations and playable arrival dates are design choices. References include the [Prussian Palaces and Gardens Foundation’s Brandenburg expedition record](https://www.spsg.de/en/research-collections/research/colonial-contexts-in-the-prussian-palaces-and-gardens-foundation-berlin-brandenburg-spsg/otto-friedrich-graf-von-der-groeben/) and UNESCO’s records of [Djenné](https://whc.unesco.org/en/list/116), [Kilwa](https://whc.unesco.org/en/list/144), [Lamu](https://whc.unesco.org/en/list/1055) and [Great Zimbabwe](https://whc.unesco.org/en/list/364).

## Economy

| Goods ID suffix | Resource ID suffix | Resource bonus | Initial units in Europe | Initial sell/buy | Spread |
| --- | --- | ---: | ---: | ---: | ---: |
| `gold` | `gold` | +1 gold, finite 60–250 | 5000 | 18 / 19 | 1 |
| `ivory` | `elephants` | +2 ivory | 1500 | 10 / 12 | 2 |
| `spices` | `pepper` | +2 spices | 1500 | 7 / 9 | 2 |
| `salt` | `salt` | +2 salt | 3000 | 3 / 4 | 1 |

All four are farmed-category, storable raw exports in the engine. The local purchase price ceiling is 19. Gold has a deeper starting market than standard silver (500 units), and its opening price is fixed at 18 / 19. Native settlements gather all four from the tiles they own (`native-gathered="true"`): on a tile where a free colonist would find 1 ivory they do too, without a worker, with the same reductions as their other raw goods. The center tile of a European colony does not give them. Natives ask at least half the opening European price for them; apart from that native valuation uses the existing general trade rules. There is no XML mechanism for a separate, regional demand table for salt. AI can classify these goods as other farmed raw goods.

Silver goods, deposits and the miner are deleted in Africa. Related tile yields, brave consumption, road/river and disaster modifiers, and city skill references were removed. The generic Minerals deposit still provides ore. The separate Expert Gold Miner doubles gold output and has the usual mining-expert recruit, education, experience and native-learning paths. Ivory, Spices and Salt use ordinary workers. ColonyPlan tests on colonies with appropriate resources planned and assigned regular Free Colonists to all three exports. A competing-crops fixture favored higher-value cotton/hides over salt, as expected from the AI’s market ranking. Expert lookup returns no specialist for these goods. The specialist-dependent native training, experience and education paths therefore have no new profession to grant; this does not block production, and no new recruitment or training entries were needed. The Colonizopedia keeps the normal goods and terrain presentation without an invented expert. Gold does not interact with treasure transport.

Hides and Leather Goods retain the internal `furs` and `coats` IDs. The Expert Hunter and Master Leatherworker are the original units. The Leatherworker’s House, Tannery and Leather Workshop are the existing three buildings with their usual costs, ratios, capacities and upgrades. Sugar → Rum, Tobacco → Cigars and Cotton → Cloth still work normally. The base Founding Fathers and their effects remain, including their American biographies.

## Terrain and resources

These are worker yields on the four new terrain types, before experts, improvements or bonuses. Work and movement are the XML base values in engine units.

| Tile suffix | Move / work | Settlement centre Grain | Worked outputs | Possible resources (relative weights) |
| --- | --- | ---: | --- | --- |
| `sandDesert` | 6 / 5 | 0 | Salt 1 | Salt 60, Oasis 40 |
| `drySavannah` | 3 / 3 | 1 | Grain 2, Hides 3, Cotton 2, Salt 1 | Game 45, Salt 25, Hunting Grounds 20, Cotton 10 |
| `woodedSavannah` | 3 / 4 | 1 | Grain 3, Hides 2, Lumber 3, Ivory 1 | Game 35, Lumber 30, Elephants 25, Hunting Grounds 10 |
| `mediterraneanScrub` | 3 / 3 | 2 | Grain 3, Hides 1, Cotton 1, Tobacco 1, Lumber 1 | Grain 55, Game 30, Cotton 15 |

Wooded Savannah is forest. The pioneer clears it to Savannah, with a lumber yield of 15. New terrains use the existing road, plow and river rules where valid for their terrain class. Other African overrides include Gold 1 on Mountains, Salt 1 on Desert, Ivory 1 on Savannah and in tropical and rain forests, and Spices 2/1 in Tropical Forest/Rain Forest. Mountains can generate finite gold deposits but are still non-settleable. Their 12:88 gold/minerals split applies when a resource is selected there. Mountain base gold production applies to all mountains because XML tile production has no geographic scope. African hides production sits primarily on Savannah, Plains, Dry Savannah and Wooded Savannah, with residual production in Scrub Forest. The former northern-forest hides yields and associated Fur placement were reduced or removed.

For the Africa map, use existing Grassland, Plains, Savannah, Desert, Scrub Forest, Tropical Forest, Rain Forest, Swamp, Marsh, Hills, Mountains, Ocean and Lake as needed, with standard rivers and the four new tile IDs prefixed by `model.tile.`. The four new resource IDs are prefixed by `model.resource.`, alongside `fish`, `grain`, `game`, `lumber`, `ore`, `minerals`, `cotton`, `sugar`, `tobacco`, `oasis` and `furs` (Hunting Grounds). Place gold deposits selectively in West Africa, the Sahel and Mutapa; elephants in central, eastern and southern savannas and forest; peppers in humid West Africa and along the East African coast; and salt in the Sahara, Sahel and dry coastal regions. Use normal savanna resources for hides, Sahel and suitable farmland for cotton, tropical coasts and islands for sugar, suitable agricultural land for tobacco, tropical forests for timber, and hills and mountains for ore and minerals.

## Africa 150 × 200 map

- With Africa active, select **Africa (150 × 200)** in the new-game map list or open `maps/Africa_150x200.fsm` in the map editor. Import settlements, resource bonuses, region names and starting positions for the authored setup. Keep rumour import enabled for the authored map without rumours.
- Eight European powers have authored starts, including Brandenburg. Russia is available as an optional ninth power and receives a generated start. The nine African nations have 142 settlements, including nine capitals. There are 19 small, 107 medium and 16 large settlements, with populations and territories sized by the current FreeCol rules.
- Historical generated starts use the active nation profiles: Spain northwest (+28°), Portugal Cape Verde/Senegal (+15°), France Senegal/Guinea (+10°), England Sierra Leone (+8°), Netherlands Cape of Good Hope (−34°), Denmark Gold Coast (+5°), Sweden Ivory Coast (+5°), Brandenburg Gold Coast (+5°, with the New Nations mod), and Russia East Africa (−6°). Russia is an intentionally fictional east-side start. Classic generator positioning respects coast but ignores latitude, and Random ignores both. Exact positions belong to the map. In the nation files north is negative (`preferredLatitude = -28` is 28° N).
- Give the discoverable Indian Ocean parent region `nameKey="model.region.pacific"`, type Ocean and `discoverable="true"`, with the normal discovery score of 100 if desired. Set `model.region.northPacific` and `model.region.southPacific` as non-discoverable ocean children of that parent if using subdivisions. Assign the destination sea tiles to that region or its children. The existing regional discovery handler displays the panel on entry, from either direction. A Russian start within the discoverable region may trigger on its first qualifying move, so keep its entry area outside it if discovery should happen later. The generator assigns the Pacific key by its usual ocean geography until a hand-authored map supplies the actual regions. Text therefore says “You have reached the Indian Ocean!” and does not promise that the unit rounded the Cape.
- The raid illustrations are hooks for the existing raids on European and native settlements. They also appear for non-destructive raids. There is no separate destruction-only art hook in this scope.

## Files and verification

`mod.xml` advertises the mod and `specification.xml` applies top-level deletions. The `rules/` folders hold the targeted nation, production, improvement, unit and disaster overrides. The files in `strings/` supply English and Dutch text through the active-mod localization layer. `resources.properties`, `heraldry/` and `graphics/` cover the graphics and borrowed artwork. [ASSETS.md](ASSETS.md) lists the installed artwork, dimensions, variants, renderer previews and remaining event fallbacks. No Java files or base layers are part of the change.

Before the split, a generated FreeCol game was started with all nine European and nine African nations. The server harness checked capitals, settlement graphics, entry locations, Brandenburg's monarch and expeditionary force, all mod image resources, resource bonuses through tile production, European buy/sell and cargo, the absence of serialized silver references, and the Wooded Savannah clearing target. It round-tripped a save and a temporary map editor file with the mod dependency, all four terrain IDs and a Salt Deposit. The harness also checked production at all three leather building levels and ran three server turn updates. In an isolated price comparison with four 100-unit supply additions, gold’s buy price changed from 19 to 18 and standard silver’s from 18 to 11. A fresh unmodded FreeCol game also started with the original roster and silver market, and Furs terminology was restored. The North America, specification, market, Classic tile production and map generator test suites passed. Historical event illustrations remain deferred.

Phase 2 was checked in a generated game and in native-size contact sheets produced by the actual terrain, resource, goods, settlement, unit and heraldry renderers. All 237 mod image declarations decoded. The renderer fixtures covered coastlines, Wooded Savannah river styles and clearing, all nine native cultures, six Converted Native roles, nine ruler/first-contact portrait pairs and Brandenburg's sovereign harbor key. The art hashes of four shared keys returned to their original values when Africa was disabled. The AI assignment fixture measured ordinary-worker tile yields of 3 ivory, 4 spices and 3 salt with bonuses and confirmed positive colony production for each after assignment. This was an automated renderer and colony-planner test, without a manual pass through all trade, cargo and diplomacy windows.
