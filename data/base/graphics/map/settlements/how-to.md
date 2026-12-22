# Settlement construction guides

These are geometric construction drawings, not finished artwork. See `structure.md`
for the file contract and `styleguide.md` for the art direction. The style guide
takes precedence over the drawings; adapt construction envelopes to cultural
architecture while preserving tile limits and clearances. Normal play uses
the completed `generic_european` and `generic_native` production families.
Set `settlement.guides.enabled` to
`true` for a full construction-guide review.

## Files and folders

All explanation and layout metadata live here in the settlements root. The two
guide folders contain only PNGs. Each layer has a 128x96 `.png` and a
512x384 `.size9.png` version. Letter suffixes a/b/c mean small/medium/large
or defence levels 1/2/3; they are not automatic image variations.

### .guides_european

14 resolved layers; the mast is inherited from the generic production set:

- `buildings_a`
- `buildings_b`
- `buildings_c`
- `fort_a_back`
- `fort_a_front`
- `fort_b_back`
- `fort_b_front`
- `fort_c_back`
- `fort_c_front`
- `ground_a`
- `ground_b`
- `ground_c`
- `mission`
- `flagpole` (shared, not duplicated in the guide folder)

### .guides_native

9 layers / 18 PNGs:

- `buildings_a`
- `buildings_b`
- `buildings_c`
- `fort_a_back`
- `fort_a_front`
- `ground_a`
- `ground_b`
- `ground_c`
- `flagpole` (shared)

## Combined layout.json

Shared canvas dimensions, projection and footprint limits are stored once at the
top level. Family-specific data lives under `families.european` and
`families.native`; each includes its guide `directory`, `layers` and
`mission_source`. All previous masses, road routes, gate dimensions and marker
positions are preserved. Native mission graphics come from the European set.

## Layout


Every layer uses the same uncropped 128x96 canvas. The ground diamond is
(64,32), (128,64), (64,96), (0,64); map drawing offset is (0,-32).
Projection: x=64+u-v; y=64+(u+v)/2-z. Wall footprint: u,v=-24..24;
interior: -20..20; building floors: -18..18. Exact masses are in `layout.json`.

`ground_a`, `ground_b`, `ground_c` include the entire surface and the roads.
They have identical geometry in both guide families. Right-hand roads leave the
wall footprint, left-hand arms stop inside; large internal streets clear both
building layouts. No approach variants exist.

The approved mast is 48px high, from (100,64) to (100,16). Its 12x8 cloth
flies right. Flag and mast intentionally rise above the diamond; do not clip
them to the ground boundary. Both clear all six building silhouettes.

Native settlements use `.guides_european/mission` for the optional mission house.
European flag-status files are identical geometry placeholders, not approved designs.

Regenerate with `.codex/tools/prepare_settlement_guides.py` from the project root.
The full overview and actual TileViewer proof are under `.codex/reports/`.
The old production artwork has been removed. Normal mode uses `generic_european`
and `generic_native`; no old artwork is restored. The three generic European flag slots use the same
neutral owner-colour design until separate political designs are chosen.
The native flag uses that same approved mast and neutral owner-colour cloth.
Both families use the approved sparse three-level grounds; native mission houses
come from the European missionary's culture, falling back to `generic_european`.

Production export tools are `.codex/tools/prepare_generic_european.py`,
`.codex/tools/prepare_generic_native.py`, `.codex/tools/prepare_dutch_settlements.py`
and the cultural exporters `.codex/tools/prepare_spanish_settlements.py` and
`.codex/tools/prepare_french_settlements.py`.
Image-generation masters, prompts and
registration data stay under `.codex/art/`; only the two runtime resolutions
belong in the production directories. Native runtime proofs are
`.codex/reports/settlements-generic-native-renderer.png` and
`.codex/reports/settlements-generic-native-map.png`.

The Dutch culture overrides are in `dutch/`; their current guide-based masters
and prompts are under `.codex/art/settlements-dutch-guided/`. The `-guided`
working directory distinguishes this production set from the older, superseded
reference art. Dutch flags are fixed-colour source designs: regular orange-white-blue, royalist gold lion on red, independent black beaver on gold. The existing culture/status
selection chooses the files; it requires no separate royalist architecture set.

Spanish working art and prompts are under `.codex/art/settlements-spanish-guided`.
Spanish low flat roofs retain their natural height; culture-specific building
and wall silhouettes are not cut to the generic wireframe boxes. Only cultural
differences are exported; shared wood defences use the generic European fallback.
Spanish flags retain fixed colours: regular Cross of Burgundy, royalist quartered
Castile and Leon, independent Miranda's equal-band gold-blue-red tricolour.
Use `python .codex/tools/prepare_spanish_settlements.py --flags-only` to update
the two political flags while preserving the existing regular flag and architecture.

French work uses `.codex/art/settlements-french-guided` and production overrides
in `french/`. Steep slate roofs retain their natural shape and height; pale stone
defences use broad cultural safety envelopes rather than generic silhouette
masks. Wood defences use generic fallback. French flags are now all fixed-colour: regular gold fleurs-de-lis on white, royalist gold fleurs-de-lis on blue, independent green maple leaves on white.
These two authored flag designs retain their fixed colours. Export only the
flags with `python .codex/tools/prepare_french_settlements.py --flags-only`.
No duplicate shared assets are required in the cultural folder.

English work uses `.codex/art/settlements-english-guided` and production layers
in `english/`. Export with `.codex/tools/prepare_english_settlements.py`.
The complete cultural set has sixteen logical layers / 32 PNGs. Timber framing,
brick chimneys and larger brick houses retain their natural roof profiles.
The three period-inspired fort outlines use broad cultural safety envelopes;
do not crop them to the generic guide rings. All three flags have fixed designs
as specified in `styleguide.md`, using the approved common mast geometry.
Actual map-renderer checks: `.codex/tools/EnglishSettlementsCheck.java`.

Layer depth correction: draw ground, rear wall, buildings, mission, flag, then
front wall. The English wall exporter uses a corner-aware split polyline outside
the house reserves (recorded in layout.json), keeping rear curtain faces behind
roofs. Do not restore the former horizontal wall cut. Regression check:
`.codex/tools/SettlementLayerOrderCheck.java`.

Cross-family depth audit: generic European masonry and Dutch, Spanish and French
masonry/fortification pairs use `prepare_generic_european.front_wall_mask()`.
Existing approved layers can be repartitioned without redrawing or registration
changes using `.codex/tools/repartition_settlement_walls.py`; it verifies that
the flattened wall image remains identical in both resolutions. Native and the
already correct timber guide splits remain unchanged. The layer-order regression
now covers rear roof clearances in all six production families. Reports and
actual map-painter previews are under `.codex/reports/settlement-depth-*`.

Pole anchor correction: keep the mast 48 logical pixels long, but plant its base
at canvas (100,64), map (u=18,v=-18), and top (100,16). The former (100,74)
anchor was outside the wall, leaving a detached pole tail visible below it.
All production flag designs and construction-guide flags use the same corrected
anchor. The shared wall split now turns across y=62 so the near coping, not
only its lower facade, occludes the pole. Test actual production assets using
SettlementLayerOrderCheck, including outside-wall pixels at all eight zooms.

Russian work uses `.codex/art/settlements-russian-guided`; runtime files are in
`russian/`. Export with `.codex/tools/prepare_russian_settlements.py` and verify
with `RussianSettlementsCheck.java` plus `SettlementLayerOrderCheck.java`.
Architecture and fort silhouettes follow the Russian style direction before
wireframes; broad safety envelopes retain the common town interior. Fort layers
use the shared corner-aware depth mask; flags use the common inside-town mast
anchor. The full set has sixteen logical layers / 32 PNGs, not extra per-fort
or per-ground variants.

Portuguese work uses `.codex/art/settlements-portuguese-guided`; runtime files
are in `portuguese/`. Export with `prepare_portuguese_settlements.py` and verify
with `PortugueseSettlementsCheck.java` plus `SettlementLayerOrderCheck.java`.
The complete set has sixteen logical layers / 32 PNGs. Provisional Portuguese
flag designs are recorded in the styleguide. All use the corrected inside-town
mast and shared near-coping depth mask; no additional ground/defence variants.

Swedish work uses `.codex/art/settlements-swedish-guided`; runtime files are in
`swedish/`. Export with `prepare_swedish_settlements.py` and verify with
`SwedishSettlementsCheck.java` plus `SettlementLayerOrderCheck.java`. The complete
set has sixteen logical layers / 32 PNGs. Provisional flag designs are recorded
in the styleguide. All use the corrected inside-town mast and shared near-coping
depth mask; no additional ground/defence variants.

Danish work uses `.codex/art/settlements-danish-guided`; runtime files are in
`danish/`. Export with `prepare_danish_settlements.py` and verify with
`DanishSettlementsCheck.java` plus `SettlementLayerOrderCheck.java`. The complete
set has sixteen logical layers / 32 PNGs. Provisional flag designs are recorded
in the styleguide. All use the corrected inside-town mast and shared near-coping
depth mask; no additional ground/defence variants. Since all eight standard
European nations now have cultural art, generic-renderer fixtures use an explicit
generic visual identity rather than relying on any nation's missing overrides.


Aztec art uses `.codex/art/settlements-aztec-guided` and production overrides in
`aztec/`. The mandatory stepped pyramid grows from a modest sanctuary into a
paired-summit ceremonial mass. Its broad architectural silhouette takes priority
over individual rear wire boxes, while town fit, circulation, mission and mast
reserves remain required. Generic native surfaces and owner-colour flag are
shared through fallback. Actual renderer proofs are `settlements-aztec-renderer.png`
and `settlements-aztec-map.png` in `.codex/reports/`.


Inca work uses `.codex/art/settlements-inca-guided`, with production overrides
in `inca/`. Low stepped ceremonial platforms, fitted stone and golden thatch
follow the written culture direction before individual construction boxes.
Generic native ground and regular flag fallback avoid duplicate files.
Renderer and map proofs are `.codex/reports/settlements-inca-renderer.png`
and `.codex/reports/settlements-inca-map.png`.


Tupi work uses `.codex/art/settlements-tupi-guided`, with production overrides
in `tupi/`. Elongated rounded palm-thatch roofs and a larger communal maloca
follow the written culture direction before rectangular guide silhouettes.
Sparse grounds and the owner-colour flag use generic-native fallback.
Actual renderer and map proofs are `.codex/reports/settlements-tupi-renderer.png`
and `.codex/reports/settlements-tupi-map.png`.

Tupi large-group registration uses seven detached generated masses from its
asset sheet. Their explicit `large_masses_uv` floors are recorded under
`cultures.tupi` in layout.json. Keep natural aspect ratios and depth order;
all floors remain inside +/-18 and all nine European mission silhouettes have
zero opaque overlap with the large Tupi buildings. Do not restore whole-group
stretching, which displaced rear huts outside the enclosure.


Arawak work uses `.codex/art/settlements-arawak-guided`, with production overrides
in `arawak/`. Separate generated asset sheets provide two/four/seven buildings;
individual natural-aspect placement avoids overflowing walls or mission spaces.
Broad low bohio/caney palm roofs and light open wood construction follow the
written culture direction before guide silhouettes. Exact floor masses are in
`cultures.arawak.masses_uv`. Sparse grounds and the owner-colour flag use family
fallback. Renderer and busy-map proofs are under `.codex/reports/settlements-arawak-*.png`.


Cherokee work uses `.codex/art/settlements-cherokee-guided`, with production
overrides in `cherokee/`. Separate generated sheets supply two/four/seven
building masses. Individual natural-aspect placement preserves town fit and
mission clearance. Warm earth-and-timber walls, broad thatch and the communal
council house follow the written culture direction before wire silhouettes.
Exact floors are in `cultures.cherokee.masses_uv`; grounds and owner-colour
flag use family fallback. Renderer and busy-map proofs are under
`.codex/reports/settlements-cherokee-*.png`.


Iroquois work uses `.codex/art/settlements-iroquois-guided`, with production layers
in `iroquois/`. Detached generated sheets supply bark-covered longhouse masses;
individual natural-aspect placement preserves town fit and mission clearances.
The cultural `image.settlement.iroquois.flagpole` selects the flag-free sculptural
`totem.png` layer. Cloth comes from the shared miniature cache. Preserve
the common inside-town anchor and near-wall occlusion. Grounds use family fallback.
Runtime renderer/map/marker proofs are `.codex/reports/settlements-iroquois-*.png`.
Generic-native renderer fixtures now explicitly request generic visual identity,
so adding an Iroquois override does not change baseline proofs.


The pronounced Iroquois totem uses `pronounced-totem-prompt.json` and the selected
`masters/pennant_regular.png`. Keep the carved head up to 6px, narrow foot, 48px
height and inside-town anchor. The central flag attaches at x=102, y=17, with
the carving composited in front of the hoist. The old marker exporter is historical;
do not use it to recreate combined flag PNGs. Verify fixed wood, central cloth
and wall depth after changing the flag-free totem layer.


Apache work uses `.codex/art/settlements-apache-guided`, with production overrides
in `apache/`. Detached generated sheets supply two/four/seven low brush-and-timber
shelters. Natural-aspect individual placement preserves town fit and mission
clearance; the large gathering shelter stays modest to retain the open character.
Exact floors are in `cultures.apache.masses_uv`. Grounds and owner-colour flag
use family fallback. Runtime renderer and map proofs are under
`.codex/reports/settlements-apache-*.png`.


Sioux work uses `.codex/art/settlements-sioux-guided`, with production layers
in `sioux/`. Detached generated sheets supply two/four/seven conical hide tipis.
Natural-aspect individual placement preserves town fit and mission clearance.
The pronounced carved totem reuses the corrected Iroquois attachment method:
magenta cloth in its shared position, hoist overlapping the wood, carving in front.
Keep both authored resolutions, owner-colour tinting and all eight zooms connected.
Exact floors are in `cultures.sioux.masses_uv`; grounds use family fallback.
Runtime renderer/map/marker proofs are `.codex/reports/settlements-sioux-*.png`.
All eight standard native sets are now present; baseline checks use explicit
synthetic fallback cultures and generic visual identity.


## Updating national settlement flags

Edit the source PNG in `graphics/nation/flags`, then reload resources from the
Debug menu, restart, or load the mod defining its `image.country.flag.*` key.
The shared `MiniFlagImages` cache regenerates relief-only miniatures for both
colonies and ships. Do not run the retired per-settlement flag export workflow.
There are no national flag PNGs in settlement or ship folders anymore.

A cultural totem replaces only `image.settlement.<culture>.flagpole`. Keep its
flag separate, inherited from the central library. See `styleguide.md` section 6
and the shared flag contract in `structure.md` for placement and status keys.

Inspect results via Debug > Display panels > Test screens > Flags > Miniature
flags. The source-file view includes all central raster designs.
