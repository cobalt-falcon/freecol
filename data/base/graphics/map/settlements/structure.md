# Settlement Graphics Structure

## Purpose and status

This document defines the **target directory structure and loading contract** for
settlement graphics. The visual requirements are in `styleguide.md`.

Root directory:

`C:\Games\freecol\1.3.0_src\data\base\graphics\map\settlements`

The guide migration is implemented: construction drawings live in `.guides_european`
and `.guides_native`, using the canonical names below. `generic_european` contains
the complete 14-layer production set; `generic_native` contains the complete
9-layer production set. Each culture falls back to its own generic family unless
an individual cultural resource overrides a layer. Guide mode can be enabled
explicitly for layout review.

`dutch` is the first completed cultural override set: all 16 European layers in
both resolutions. It supplies brick/gabled buildings, the three sparse clinker
ground variants, three matched enclosure pairs, a Dutch mission house and three
fixed-colour political flags. All standard European cultures have national flag overrides; unknown cultures retain generic fallback. Dutch royalist players use the same `dutch` architecture.

`danish` supplies a complete sixteen-layer cultural set / 32 PNGs: brick and
cream/ochre plaster houses with restrained half-timber, plain gables and warm
tiled roofs, sparse earth/cobble grounds, low timber palisade, simple brick wall
and heavier brick-and-earth artillery fort, plus a small Danish mission and
three fixed-colour provisional flags. Royalist architecture resolves through
`danish`; missing layers retain normal European-family fallback. Cultural fort
envelopes live under `cultures.danish`. All eight standard European cultures
now have cultural production artwork; shared family fallback remains supported.

`swedish` supplies a complete sixteen-layer cultural set / 32 PNGs: red/ochre
timber houses with pale trim and dark roofs, sparse earth/granite/board-accent
grounds, timber skans, cool-grey stone enclosure and granite-and-earth artillery
fort, plus a small red-timber mission and three fixed-colour provisional flags.
These are the gold Nordic cross, quartered crowns/lions with white diagonal waves, and a blue saltire with two blue stars on gold.
Royalist architecture resolves through `swedish`; missing layers retain normal
European-family fallback. Cultural fort envelopes live under `cultures.swedish`.

`portuguese` supplies a complete sixteen-layer cultural set / 32 PNGs: white
plaster merchant houses with terracotta roofs and small blue accents, sparse
earth/gravel/grey-cobble grounds, low timber palisade, pale plastered stone wall
and a Mazagan-inspired broad bastioned fortress, plus a small Portuguese mission
and three fixed-colour provisional flags. Royalist architecture resolves through
`portuguese`; missing layers retain normal European-family fallback. Cultural
fort envelopes live under `cultures.portuguese`.

`russian` supplies a complete sixteen-layer cultural set / 32 PNGs: log and pale
plaster/stone houses with green-grey steep roofs, sparse earth/gravel/fieldstone
grounds, rough log ostrog, pale fieldstone enclosure and heavier brick/stone/earth
fort, a small Russian mission and three fixed-colour flags. These are white-blue-
red regular, Saint George on red royalist, and white-blue-white/crosses independent.
Royalist architecture resolves through `russian`; missing layers retain normal
European-family fallback. Fort envelopes live under `cultures.russian`.

`english` supplies the complete sixteen-layer cultural set: timber/plaster and
increasingly brick-built houses, sparse earth/gravel/cobble grounds, rough log
palisade, low fieldstone redoubt, and a heavier bastioned stone-and-earth fort,
a plain English mission house and three fixed-colour flags. Regular uses Saint
George's Cross, royalist the quartered English lions and French fleurs-de-lis,
and independent the thirteen-star American flag. English royalist architecture
resolves through `english`; wider fort envelopes are under `cultures.english`.

`spanish` supplies Spanish plaster/terracotta buildings, sparse sandy grounds,
two matched plastered masonry defence pairs and a Spanish mission house. The
wooden defence inherits `generic_european`. Cultural folders store differences
only, so no duplicate generic wooden defence files are needed. All three flags
retain fixed colours: regular is the red Cross of Burgundy on white; royalist
is the quartered Castile and Leon banner; independent is Miranda's equal-band
gold-blue-red horizontal tricolour, without stars or a coat of arms. Spanish royalist
architecture resolves through `spanish`.

`french` supplies pale stone/plaster buildings with steep dark slate roofs,
sparse earth-and-grey-stone grounds, two matched stone/earthwork defence pairs
and a French mission house. The wooden defence inherits the generic European family. All three cultural flag slots now have fixed-colour artwork.
Regular uses gold fleurs-de-lis on white, royalist gold fleurs-de-lis on blue, and independent three green maple leaves on white. French royalist architecture uses the parent `french`
directory. Cultural envelopes are recorded under `layout.json -> cultures.french`.

Dutch middle/high defences have cultural architectural revisions under
`layout.json -> cultures.dutch.defences`. Their working guides and broad safety
envelopes live under `.codex/art/settlements-dutch-guided/references`, keeping
the generic guide catalogues unchanged. The middle level has compact,
diagonally oriented Delft-inspired gate turrets; the highest level has four
angular bastions, two open gateways and wooden bridges over its narrow ditch.
Bridges and inner approach aprons belong to the fort pair, so they appear only
with that defence and require no extra ground or road variants.

The compositor now implements per-layer family fallback, matched fort pairs,
parent-culture handling for royalist players, political flag-slot selection and
mission-house selection from the European missionary's owner. Until a production
family exists, a missing layer uses that family's construction guide.

## Directory layout

```text
settlements/
  styleguide.md
  structure.md
  how-to.md
  layout.json
  .guides_european/
  .guides_native/
  generic_european/
  generic_native/

  dutch/
  english/
  french/
  spanish/
  portuguese/
  swedish/
  danish/
  russian/

  apache/
  sioux/
  tupi/
  arawak/
  cherokee/
  iroquois/
  inca/
  aztec/
```

European and native culture directories are direct children of the root. Do not
add an extra `european` or `native` directory level. Their family is determined
by the game's nation definition, not inferred from arbitrary directory names.

`.guides_european` and `.guides_native` contain construction drawings with exactly
the European and native PNG file catalogues below. A single `layout.json` and
`how-to.md` in the settlements root document both families. The leading dot is a naming convention, not a Windows Hidden
attribute. Ground drawings have identical geometry in both families; mission
houses are sourced from the European guides only. European flag-status guides
currently show the same construction drawing; no flag designs have been chosen.

Guide mode explicitly selects these sets for every culture. In normal mode,
legacy semantic resource aliases point to the appropriate production family.
The generic and cultural production directories in the tree are the target layout,
with both generic baselines now complete. No old artwork was restored.

The native baseline reuses the approved European `ground_a/b/c` and the shared
flag-free wooden mast. Native building groups and the single enclosure are
separately authored. Native cloth comes from the central flag library, while
the mast may have a cultural totem override. Mission houses continue to be
resolved exclusively through the European missionary's culture.

## File naming and resolutions

Use lowercase English names, underscores and `.png`. Sizes and defence levels
use letters: `a` = small / first level, `b` = medium / second level,
`c` = large / third level. Letter suffixes are not automatic image variations
in FreeCol; trailing digits are. Keep the existing `.size9` detailed-size suffix. Every authored layer has
two files, for example:

```text
buildings_a.png          128 x 96
buildings_a.size9.png    512 x 384
```

Both files use the complete transparent canvas, identical anchors and exactly the
same composition. Never crop an individual layer. `.size9` retains the project's
existing detailed-size naming convention; its dimensions are four times the
normal dimensions on each axis.

### European file catalogue

The following catalogue applies to `generic_european` and every European culture:

```text
fort_a_back.png                 fort_a_back.size9.png
fort_a_front.png                fort_a_front.size9.png
fort_b_back.png                 fort_b_back.size9.png
fort_b_front.png                fort_b_front.size9.png
fort_c_back.png                 fort_c_back.size9.png
fort_c_front.png                fort_c_front.size9.png

buildings_a.png                 buildings_a.size9.png
buildings_b.png                 buildings_b.size9.png
buildings_c.png                 buildings_c.size9.png

ground_a.png                     ground_a.size9.png
ground_b.png                     ground_b.size9.png
ground_c.png                     ground_c.size9.png

mission.png                    mission.size9.png

flagpole.png                   flagpole.size9.png
```

This is **14 layers / 28 PNGs** for a complete European set.

### Native file catalogue

The following catalogue applies to `generic_native` and every native culture:

```text
fort_a_back.png                 fort_a_back.size9.png
fort_a_front.png                fort_a_front.size9.png

buildings_a.png                 buildings_a.size9.png
buildings_b.png                 buildings_b.size9.png
buildings_c.png                 buildings_c.size9.png

ground_a.png                     ground_a.size9.png
ground_b.png                     ground_b.size9.png
ground_c.png                     ground_c.size9.png

flagpole.png                   flagpole.size9.png
```

This is **9 layers / 18 PNGs** for a complete native set. Native folders contain
no mission house, higher fort levels or independent/royalist flag slots. This
supersedes the earlier proposal for three flag variants for every native culture.

## Meaning of each layer

| Layer | Responsibility |
| --- | --- |
| `fort_a_back/front` | European wooden defence or the culture's single native defence. |
| `fort_b_back/front` | European stone town wall. |
| `fort_c_back/front` | European fortification. |
| `buildings_a/b/c` | Small, medium and large building groups, without walls, flags or mission house. |
| `ground_a/b/c` | The **entire ground-and-road layer** for small, medium and large. Includes earth, paving, paths, streets and their outer transition. |
| `mission` | Optional mission house, supplied by the European missionary's culture. |
| `flagpole` | Flag-free mast, or a cultural totem. The cloth is generated from the central flag library. |

`ground_*` names the complete ground surface, including its roads. It is not an
extra layer above a separate ground image. There are exactly three sizes and no
defence-dependent road variants or approach layers.

The mast and cloth are separate. See the current shared flag contract below.

## Fallback rules

### Culture first, then the correct generic family

Resolve each requested layer independently:

```text
European: <culture>/<layer> -> generic_european/<layer>
Native:   <culture>/<layer> -> generic_native/<layer>
```

Examples:

```text
dutch/buildings_b.png -> generic_european/buildings_b.png
aztec/ground_c.png     -> generic_native/ground_c.png
```

The generic directories must contain complete production sets. A culture
directory may contain **only its overrides**: the catalogue lists supported
names, not a requirement to duplicate every generic file. A Dutch building
override can therefore coexist with generic roads and generic walls.

Do not fall back between native and European families, to another culture, to a
different size. The central flag library resolves cloth separately from architecture.

Treat the rear/front images of one fort level as a matched pair. Use the cultural
pair only when both halves are available; otherwise use the complete generic
pair. This avoids mismatched joins between independently drawn wall sets.

Every authored override should supply both resolutions. If a detailed image is
temporarily unavailable, scale the selected normal image; do not combine a
cultural normal image with a different generic detail image.

Missing required layers in a completed generic set are resource errors, not an
instruction to draw an invisible settlement. Report them during validation. An
unfinished family temporarily uses its construction guides. An intentionally absent
optional layer is selected by game state: no defence means no fort pair, and no
missionary means no mission layer. No `fort_0` or blank placeholder PNG is needed.

### Shared flag contract (2026-12-10)

Settlement folders contain no national or political cloth PNGs. Source designs
live in `graphics/nation/flags`, bound as `image.country.flag.<culture>`,
`<culture>REF`, `<culture>Indep` and `pirate`. `MiniFlagImages` shares their cached
relief-shaded miniatures between settlements, ships and debug previews.

Only `flagpole.png` / `flagpole.size9.png` may be overridden in a culture folder.
A carved `totem.png` can be bound to the same `image.settlement.<culture>.flagpole`
key. The Iroquois use this option. It never replaces or recolors the flag cloth.
Generic native and guide masts alias the generic European flag-free wooden mast.

The flag is painted after buildings/missions and before the mast and front wall.
Normal bounds are x=101, y=17, width=12, height=8. A cultural
`settlement.<culture>.flagPlacement` may move the hoist to attach to a wider totem;
the Iroquois use x=102. Never move the mast foot outside the enclosure.

The central library is rebuilt asynchronously when the effective resources change
on game/mod load or explicit reload. A no-op prepare retains the cache. Add a mod
flag by registering another `image.country.flag.*` resource; no miniature PNG is
needed. Old per-culture pennant exports and tint flags have been removed.

### Mission houses follow the missionary

Resolve the mission house using the **European culture of the missionary's
owner**, not the culture of the native settlement or of the observing player.

Example: a French mission inside an Aztec town requests:

```text
Buildings: aztec/buildings_<size> -> generic_native/buildings_<size>
Mission:   french/mission        -> generic_european/mission
Town flag: image.country.flag.aztec -> shared miniature cache
```

If the missionary's European culture is unavailable, use
`generic_european/mission`. If there is no missionary, omit the layer. Missionary
independence or royalist status does not introduce another mission-house file.

Do not create a European-by-native mission sprite matrix. Host-specific mission
accents described in earlier art proposals are outside this file structure;
the mission building is determined solely by the missionary's European culture.

## Composition and game-state selection

Render the selected layers in this order:

```text
ground_<size>
fort_<level>_back       if a defence exists
buildings_<size>
mission                if a missionary exists; European source
cached_flag             central design selected by owner/status
flagpole                cultural mast/totem -> generic family mast
fort_<level>_front      if a defence exists
```

Building size and defence level are independent. A small colony can have a high
fort level; the largest city must fit within the lowest wall. Native settlements
have only defence level 1, which remains optional when no defence is selected.

Map existing European defence states to file levels a/b/c, and the native enclosure
to file level a. Map existing small/medium/large appearance selection to file sizes a/b/c;
the directory migration does not itself change population thresholds.

## Resources, mods and migration checks

Folder names alone do not make FreeCol discover or select artwork. Update the
resource mappings and compositor to implement this contract. Keep semantic
resource keys separate from file paths so a mod can replace one cultural layer
without copying a whole set. Existing mod-resource precedence still applies.

During migration:

1. Completed: split the guide set into `.guides_european` and `.guides_native`,
   update its filenames, mappings, exporter and compositor, and remove deleted-art references.
2. Both generic baselines completed: production assets are in `generic_european`
   and `generic_native`. Cultural overrides remain separate future drawing work.
3. Completed: family fallback, matched fort-pair selection and parent-culture
   handling for royalist players.
4. Completed: select mission graphics from the missionary's owner and flags from
   the settlement owner's culture and status.
5. Update the export tools and checks to the new names, including both sizes.
6. Validate partial cultural overrides, missing-detail handling, guide mode,
   mission ownership, flag transitions and every size/defence combination.
7. Regenerate the complete visual overview and the actual map-renderer proof.

Do not duplicate generic files merely to fill a culture directory. A complete
generic European and native baseline requires **50 PNGs combined**; cultural
sets add only the artwork that differs.


### Aztec production overrides

`aztec/` supplies the three building groups and one matched masonry defence
pair, each in both resolutions: ten PNGs. Grounds and the owner-colour regular
flag intentionally resolve through `generic_native`; no duplicate copies are
needed. Mission houses are supplied by the European missionary. Export with
`.codex/tools/prepare_aztec_settlements.py`; validate with
`AztecSettlementsCheck.java` and the shared layer-order regression.


### Inca production overrides

`inca/` supplies the three building groups and one matched fitted-stone defence
pair in both resolutions: ten PNGs. Grounds and the owner-colour regular flag
resolve through `generic_native`; missions use the European missionary's culture.
The broad central ceremonial platform and thatched halls preserve natural
architectural proportions, circulation and marker clearances. Export with
`.codex/tools/prepare_inca_settlements.py` and verify using
`IncaSettlementsCheck.java` plus the shared layer-order regression.


### Tupi production overrides

`tupi/` supplies the three rounded-thatch building groups and one matched timber
and woven-infill enclosure pair, each in both resolutions: ten PNGs. Grounds
and the owner-colour regular flag use `generic_native` fallback; mission houses
come from the European missionary's culture. Export with
`.codex/tools/prepare_tupi_settlements.py` and verify using
`TupiSettlementsCheck.java` plus the shared layer-order regression.


### Arawak production overrides

`arawak/` supplies the three individually registered broad-thatch building groups
and one matched open timber/woven enclosure pair in both resolutions: ten PNGs.
Grounds and regular owner-colour flag resolve through `generic_native`; missions
follow the European missionary's culture. Register the two/four/seven generated
building masses using `cultures.arawak.masses_uv` in layout.json. Export with
`.codex/tools/prepare_arawak_settlements.py` and verify using
`ArawakSettlementsCheck.java` plus the shared layer-order regression.


### Cherokee production overrides

`cherokee/` supplies the three individually registered earth-and-timber building
groups and one matched low timber/earth enclosure pair in both resolutions:
ten PNGs. Grounds and regular owner-colour flag use `generic_native` fallback;
missions follow the European missionary's culture. Register the two/four/seven
masses using `cultures.cherokee.masses_uv` in layout.json. Export with
`.codex/tools/prepare_cherokee_settlements.py` and verify using
`CherokeeSettlementsCheck.java` plus the shared layer-order regression.


### Iroquois production overrides

`iroquois/` supplies the three bark-longhouse building groups, one matched low
palisade pair and the carved owner-colour marker in both resolutions: twelve
PNGs. Only grounds resolve through `generic_native`; missions follow the European
missionary's culture. Register two/four/seven generated masses using
`cultures.iroquois.masses_uv` in layout.json. `totem.png` contains the sculptural
carved pole only. The flag is generated separately from the Iroquois central
source. Verify with `MiniFlagsCheck.java` and the map-selection regression.


Iroquois marker refinement: the mask-like head is now up to 6px wide, with a
narrow 2-3px shaft and the same base/top anchors. The cloth hoist overlaps the wood at its shared horizontal placement;
the wood is composited in front so the cloth stays physically attached. Update
only `totem.png` and `totem.size9.png`; do not recreate combined flag layers.


### Apache production overrides

`apache/` supplies the three individually registered low brush-shelter groups
and one matched light brush/timber enclosure pair in both resolutions: ten PNGs.
Grounds and regular owner-colour flag use `generic_native` fallback; missions
follow the European missionary's culture. Place the two/four/seven masses using
`cultures.apache.masses_uv` in layout.json, preserving an open composition.
Export with `.codex/tools/prepare_apache_settlements.py` and verify using
`ApacheSettlementsCheck.java` plus the shared layer-order regression.


### Sioux production overrides and completed native coverage

`sioux/` supplies the three individually registered tipi groups, one matched
light timber/earth enclosure pair and the carved totem/pennant in both
resolutions: twelve PNGs. Only grounds use `generic_native` fallback; mission
houses follow the European missionary's culture. The totem cloth hoist overlaps
the carving at the shared position, with wood in front, preserving owner-colour
tinting and a physical attachment at every zoom. Use `cultures.sioux.masses_uv`
for the two/four/seven tipi floors. Export with
`.codex/tools/prepare_sioux_settlements.py`; validate with
`SiouxSettlementsCheck.java` and the shared layer-order regression.

All eight standard native cultures now have production artwork, alongside all
eight European cultures. Complete generic families remain the fallback for mods
and missing overrides. Generic-native renderer fixtures use explicit generic
visual identity rather than relying on a standard culture lacking artwork.

## Current European flag source mapping

This section supersedes earlier provisional flag descriptions in this document.
`graphics/nation/flags/<country>.png` supplies regular,
`<country>_european.png` supplies royalist/intervention, and
`<country>_independent.png` supplies rebel/independent flags. Country basenames
are `netherlands`, `england`, `france`, `spain`, `portugal`, `russia`, `sweden`,
and `denmark`, mapped to their existing cultural settlement directories.
The 24 designs are reduced and relief-shaded by the shared runtime cache, without
geometric displacement. There are no per-settlement flag canvases or tint switches.
Native cultures use separate plain-color source flags until designs are supplied.
Alternatives in the source flag folder are not selected automatically.
Current visual designs are listed in `styleguide.md` and source paths in
`layout.json -> cultures.<culture>.flag_sources`.
