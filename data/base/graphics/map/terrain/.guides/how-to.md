# Terrain construction guides

These are technical templates, not new terrain artwork. The live game keeps its current art. Regenerate from the project root with `python .codex/tools/build_terrain_guides.py`. The generator and research stay under `.codex`; reusable templates belong here.

## Start here

- `overview.png`: tile coordinates, shared edges and vertical drawing space.
- `connection-proof.png`: adjacent templates placed at actual map offsets.
- `relief-connections.png`: all sixteen hill/mountain edge combinations.
- `river-connections.png`: all sixteen water-connection combinations.
- `forest-connections.png`: the corresponding clear corridors through forest.
- `coast-connections.png`: the 46 existing coast mask shapes, recoloured by function.
- `terrain-masks.png`: existing transition/clipping masks, shown as alpha coverage.
- `layout.json`: dimensions, ports, resource paths, and a record for each template.

Every individual guide has a normal-width 128 PNG and a 512-wide `.size512.png`. Contact sheets and overview images are documentation, not game resources. Guides do not automatically override live art.

## Geometry and seamless joins

The base tile is 128 x 64. Its diamond vertices are (64,0), (128,32), (64,64), (0,32). NE, SE, SW and NW are **shared edges**. N, E, S and W neighbours meet at corners only. NE joins SW; SE joins NW.

Connection ports, in base-tile coordinates: NE=(96,16), SE=(96,48), SW=(32,48), NW=(32,16). Opposite ports must coincide after translating to map coordinates. Continue water, texture and relief across this seam; do not end them at a sprite outline. Edge colours pair amber NE/SW and blue SE/NW. A relief port is four logical pixels above its ground edge in this initial template; this is a proposed art construction rule, not a game-enforced height.

A forest canvas is 128 x 84, drawn at (0,-20). A hill/mountain canvas is 128 x 96, drawn at (0,-32). Their ground diamonds sit at the bottom of their canvas. Extra canvas height is for canopies/summits, not a larger ground footprint. Multiply every coordinate by 2 or 4 for larger source formats. A shared ridge port height must agree even between hills and mountains.

The interior of a ground tile must stay fully opaque. Keep the outside transparent and preserve exact raster coverage. Only internal transition bands may fade. A soft outer diamond creates gaps. At runtime the engine clips generated terrain, water and masks to the exact scaled diamond.

## What each image family does

| Folder | Role | Connection meaning |
| --- | --- | --- |
| `flatlands/<type>` | Full opaque land foundation | Eight interchangeable centre variants per type; transitions are separate |
| `arctic` | Snow/ice land foundation | Eight stable centre variants; no forest pairing |
| `ocean` | Water foundation/animation source | One current painted water frame; shorelines are composed with coast masks |
| `terrain_masks` | Alpha-only clipping and neighbour blending | Centre clip, NE/SE/SW/NW blends, two special beach helpers |
| `beach_masks` | Compatibility shoreline masks | Direction-list compositor/reference; current main map uses a continuous neighbour field |
| `beach` | Painted sand, foam and rocks | Material sources for the continuous coast; obsolete fragment sprites removed |
| `river_masks` | Water corridors, mouths, minor/major joins | Four shared edge ports, two river magnitudes |
| `river` | Painted blue water and earthy banks | Cached river/mouth composition; editor thumbnails use the same art |
| `hills`, `mountains` | Relief above the ground | Four-bit edge mask plus deterministic world phase |
| `forest/<type>` | Trees above the ground | Four-digit style clears river corridors; not forest-neighbour connectivity |
| `../clouds` | Clouds above high seas | Above-tile overlay; outside the terrain directory |
| `../unexplored` | Continuous dark wood for terra incognita | One painted source and one technical edge-mask atlas; separate from fog of war |

The approximate drawing order is ground, terrain transitions, low tile items/water, relief, forest, then higher items/settlements/units. The actual item ordering also uses z-index. Land transitions compose NE, SW, NW, SE so later corners can include earlier blends.

## Flatland variation and small environmental details

Each of the eight flatlands has eight interchangeable choices: `center0.png` through `center7.png`. Keep three source widths: normal 128 x 64, `.size256.png` at 256 x 128, and `.size512.png` at 512 x 256. Numbered centre files are artwork variations; `.size*` files are resolutions of the same artwork, not extra variations. Existing resource keys still point to `center0.png`; FreeCol discovers the other numbered files automatically.

Preserve the established terrain colours, but give the surface visible low relief and material structure inspired by original Colonization: small interlocking grass ridges and sunlit tips, clumpy olive turf, dry straw ribs, low muddy moss hummocks and dark water recesses, broken sand ripples, and frost-heaved stony lichen. Light comes from the upper left. Structure must still read at normal 128-pixel map width. Avoid a flat colour plus random noise, large coloured blotches, deep terrain folds, continuous diagonal stripes and equally spaced motifs. Do not copy the original game's conspicuous repeating patterns. Every choice, including `center0`, now has this painted surface structure. Different source phases and slightly different scales reduce repetition while retaining the lighting direction.

Choices 0, 1 and 2 have no separate object accents. `center3` through `center7` also contain only one or two small painted natural accents: grass tufts, tiny flowers, flat stones, reeds or moss as appropriate. These are environmental details, not bonus-resource markers. Avoid busy scatter, paths, symbols, and large props. Surface relief should provide the main visual interest; isolated shrubs must not carry the design.

All variants must retain the approved alpha at each source size and an exactly identical outer colour rim shared with their current canonical tile. The common rim comes from a periodic painted source; interior variation fades into it, with details safely inside the diamond. Do not retain an old flat-texture rim when replacing a complete surface family. Keep ground opaque; do not soften the outer edge. The resource loader restores the exact diamond after resizing for **every** numbered centre image, including intermediate zoom levels.

Land choices use a mixed coordinate seed, so a tile keeps its choice while scrolling, zooming or revealing/removing forest. Forest ground aliases share their corresponding flatland resource. Water selection is unchanged. The transition renderer deliberately uses a single quiet source to keep its cache bounded: numbered variations are loaded before the canonical file, so its variation index zero is `center1`, which must stay free of detail objects. This avoids repeating detail accents in neighbouring transition bands.

Relief and details are baked into the PNGs offline: there is no additional drawing layer, animation or per-frame composition. Eight choices and three source sizes are retained. Current generation: `.codex/tools/build_flatland_relief.py`. Painted surfaces, exact prompts, palette reference, masters, checksums and previews: `.codex/art/flatland-relief/`. The earlier `.codex/art/flatland-variants/` holds the small accent source atlases; its original file manifest and unchanged-ground measurements describe that earlier revision, not the current relief surfaces. Do not run its old full-generation workflow to rebuild the new surfaces. The current generator imports only its accent extraction/placement helpers. The actual renderer check is `.codex/tools/FlatlandVariationCheck.java` with output-folder argument `flatland-relief`; also run `TerrainMaskCheck`, `TileSeamCheck`, `TerrainResolutionCheck`, and `TerrainResourceCheck` under `.codex/tools/art/` after changes.

## Arctic and ocean surface structure

Arctic follows the same material-relief direction as the flatlands: bright snow and pale ice, small broken white ridges and cool blue-grey recessed grooves, occasional restrained ice flecks. Avoid tall glacier shapes, giant cracks, grey slush and repeated long diagonal furrows. It has eight stable centre choices in `arctic/center0` through `center7`, each at widths 128, 256 and 512. Its existing average colour and approved diamond alpha are retained. The variants share exact colour rims; land-coordinate selection already handles arctic without extra runtime drawing.

Ocean uses rich royal/cobalt blue, short irregular wave crests, restrained brighter blue highlights and darker troughs. Avoid large repeated sine waves, marching rows, white sparkle dots and turquoise shallows in the open-water source. The current pack has a **single** `ocean/center0` frame in the same three widths. Preserve that frame count: the engine interprets numbered water images as time frames, not spatial choices; unrelated numbered water textures would make the whole sea jump between patterns and multiply generated coast/cache entries. The upgraded surface relief is painted into the existing frame, not newly animated. Lake, greatRiver and highSeas retain their existing shared ocean-source aliases. River overlay water is a separate image family, maintained in the river section below.

Use `.codex/tools/build_arctic_ocean_relief.py` to package these sources. Exact prompts, painted source art, masters, palette reference, manifests and real-renderer previews are in `.codex/art/arctic-ocean-relief/`. `PolarWaterTerrainCheck.java` checks arctic selection, zoom, water aliases, time/cache stability and renders actual polar/tundra coasts. The approved terrain and coast masks remain unchanged.

## Beaches: continuous ground, curved coast, readable light surf

Use original Colonization as the visual reference: the ground continues into rounded headlands and bays, then gives way to a narrow warm sand strip, cool wet sand and blue sea with light broken surf. Avoid diamond-shaped sandy ribbons, repeated sawtooth corners, a broad blurred halo, or a white outline on every pixel. The land/sand join can have a short feathered edge while the waterline stays crisp. Surf must be visibly light at normal map scale. Keep the existing painted sand, foam and occasional low rounded coastal rocks.

The current main-map renderer is `CoastalTerrainImageCreator`. It composes **both** land-side and water-side coastal tiles from their 3 x 3 land/water neighbourhood. A compact continuous field in isometric square coordinates rounds headlands and inlets and agrees at shared tile edges. A small world-aligned curve displacement has sixteen reusable phase combinations. The adjacent actual ground textures are blended into the coastal shape, rather than painting sand over a complete diamond or stopping the ground at a straight tile boundary. This also handles a shore shared by different land types. Unknown neighbours are treated as the current tile's type, so the shape cannot reveal unexplored terrain.

The field supplies ground, dry sand, wet sand, water and surf coverage inside one opaque tile. Painted foam forms a fuller but still broken light crest band, with occasional faint wash flecks just outside it. It must read clearly at normal size without becoming a solid white outline. Rock decoration is selected on four in sixteen coordinate choices, using the existing two transparent sprites at varied scales: a primary rock group and a smaller group of stones at least eighteen logical pixels away when the shore has room. Keep three quarters of coordinate choices clear. Placement is selected in fixed 128 x 64 logical coordinates and stays stable through scroll, zoom and time. All imagery is clipped to the exact diamond; the diamond is a storage boundary, not the visible coast shape.

`TileViewer` draws this composed base once. It skips old terrain-edge/beach overlays on coastal tiles, which would otherwise restore straight diagonal strips and cover the surf. Ordinary inland ground and its approved soft transition masks keep their existing drawing path. River mouths and higher tile items retain their existing passes. Keep forests and other raised items separate from coastal ground.

Sand and foam in `beach/` retain widths 128, 256 and 512. The two rock clusters retain widths 32, 64 and 128. No extra artwork, mask PNGs or water animation frames were needed for the continuous shoreline. `beach_masks`, special beach-helper masks and the older direction-list beach compositor remain for compatibility/reference; they no longer determine the current main-map shoreline shape. The 76 obsolete edge/corner/border fragment PNGs, their resource mappings and commented-out drawing branch have been removed. Do not edit the approved terrain masks to change coast geometry.

Generation runs only on image-cache misses. Cache keys include the neighbouring ground resources, water source, finite curve phase and rare rock choice; identical configurations share images. The existing bounded low-priority image cache handles generated coast images. Weak per-tile state detects neighbour terrain edits without rebuilding key strings on every draw. There is no per-frame pixel loop or extra drawing layer. More configurations can use more cache space, so check both first-use generation and warm reuse; do not describe an image-request timing as game FPS.

Runtime source artwork and exact earlier image-generation prompts are in `.codex/art/beach-relief/`; package it with `.codex/tools/build_beach_relief.py`. The current detail preview is `continuous-coast-details.png`, with larger `continuous-context.png`; `continuous-coast-preview.png` shows the preceding lighter decoration pass. `ContinuousCoastCheck.java` checks all 512 neighbourhoods, shared-edge continuity, real rendering at six zooms, visible surf, terrain-edit invalidation and warm-cache identity/timing. `TerrainMaskCheck` now uses the current coastal path in its actual rendered scenes. `CoastGroundCheck` and the direction-list portions of `BeachStyleCheck` describe the preceding compatibility path; passing those alone does not validate the current coast. Rebuild the JAR after renderer changes and restart to clear image caches.

## Rivers: sharp blue channels and narrow natural banks

Follow original Colonization's clear blue river channels with narrow darker earthy/olive banks. Keep the surface richer than a flat fill: short irregular light-blue flow ribs and darker water troughs, fine damp-earth clumps, restrained olive root/moss flecks and small rounded bank pebbles. Avoid white gravel carpets, broad fuzzy outlines, tropical cyan, heavy foam, tall reeds or repeated large rocks. Keep the channel and bank readable on every ground colour. The actual river shapes still follow their connection masks and must join at the four shared ports.

The active water resource remains `image.tile.river.water`, mapped to `river/center0.png`. There are **21 existing time frames**, now consistently named `center0` through `center20`, each at source widths 128, 256 and 512. Numbered water images are animation frames, not spatial variants. FreeCol loads numbered alternatives in lexical order and the canonical file last; the offline generator assigns loop phases in that actual order. Only a small periodic texture shift supplies the existing subtle motion. Do not add animation frames or flash between unrelated source crops. The opaque ground texture under a river is still drawn by its normal terrain path.

`image.tile.river.pebbles` keeps its existing resource key but now supplies painted earthy bank material in the same three sizes. Replace its old bright noisy gravel look. `RiverSurfaceImageCreator` is the shared cache-time compositor for inland rivers and their mouths. Water coverage has a short sharp alpha ramp. The outer river bank uses a fixed one-logical-pixel neighbourhood of the mask, not a 25-percent enlargement of the whole tile, preserving branch geometry and shared-port alignment. Modest bank contact shadow and upper-left edge lighting give shallow relief. A normal dry bank is only a small strip; it must not become a conspicuous road alongside every river.

Small/large channels, all connection combinations and minor-to-major joins still use the existing `river_masks` PNGs. Mouths use the existing water and bank delta masks, with the same material/shading code so they agree with the inland channel. Keep these masks unchanged unless deliberately redesigning geometry; all four exits and mouths must then be checked together. Do not change forest corridor PNGs to compensate for a river that has been accidentally stretched.

Only cached river/delta image composition changes; there is no extra map drawing pass, new runtime detail sprite assembly or added animation frame. Static and animated rendering must agree at tick zero. When rendering an offscreen scene, follow TileViewer's actual condition: the animated base pass already draws transitions for animated river/delta tiles, so do not paint them again over the water in a later pass.

Current generation: `.codex/tools/build_river_relief.py`. Original reference study, exact built-in image-generation prompts, painted sources, projected masters, frame order, hashes and actual-renderer previews: `.codex/art/river-relief/`. `RiverReliefCheck.java` covers 2,250 actual river/mouth mask, mixed-width, frame and zoom requests, 72 joined-port examples, and both static/animated map paths. Also run `TerrainMaskCheck` for clipping and the base resource/path audit. The 81 old `riverN` sprites and eight directional delta fragments have been removed with their resource mappings. `RiverAnimationImageCreator.getRiverPreview` now composes and caches all editor thumbnails from the same painted water, bank and connection masks as the map, including mixed widths. `getRiverStyleKeys` enumerates the four ternary connection widths directly: 80 nonempty styles, or 15 major-only connection choices. No separate painted button pack is required. Check with `.codex/tools/MapMiscArtCheck.java`. Rebuild the JAR after compositor changes and restart to clear cached images.

## High-seas clouds

Terra incognita is a separate system; see the following section. High-seas clouds and the approved 20-percent dimming of explored but unseen terrain remain unchanged.

Cloud artwork lives in `graphics/map/clouds`, outside terrain. `image.abovetile.model.tile.highSeas` still points to `clouds0.png`; FreeCol discovers the other three numbered alternatives. These mark **explored high-seas tiles**, not fog over unexplored ground, and are not an animation. Ordinary ocean, lakes, arctic and flatlands do not acquire this overlay.

Use fine Colonization-inspired off-white and cool grey-blue pixel clusters in flattened wind-wisp shapes. Keep asymmetric gaps and unequal little streamers, not fuzzy noise, a heavy fog carpet, giant cartoon cumulus or opaque white tile-shaped patches. The regenerated artwork is a stylistic interpretation, not a copied original cloud sprite. Clouds must leave the sea and ship silhouettes readable because MapViewer draws them above units.

There are four 128 x 96 sprites, with 256 x 192 and 512 x 384 alternatives named `.size256` and `.size512`; old `.size9` aliases are replaced. Painted sources are fitted within generous transparent margins and opacity attenuated during packaging. The master alpha is at most 112/255; source downsampling can overshoot slightly, so tests cap loaded alpha at 128/255. Cloud shapes occupy less than half their canvas, with genuinely transparent gaps and boundaries. Do not remove transparency or draw a blue/checkered backdrop.

A stable mixed coordinate seed chooses the variant. A small fixed position offset, at most nine logical pixels horizontally and five vertically, breaks rigid rows without additional sprites or cached variants. It scales with map zoom and remains fixed through repaint and scrolling. Only this cloud resource family gets the placement offset; other above-tile resource families keep their existing placement. There is no new animation or map drawing pass.

Build using `.codex/tools/build_colonization_clouds.py`. Exact built-in image-generation prompts, painted sources, masters, manifests and preview: `.codex/art/clouds-colonization/`. `CloudsColonizationCheck.java` verifies 1,152 real resource/coordinate/zoom requests, all four variants, cache identity, offset diversity/stability, transparent margins, opacity and absence on other terrain. Its preview uses TileViewer sea graphics and the same centred above-unit placement as MapViewer, with actual caravel artwork underneath. Rebuild the JAR after selector/placement changes and restart to clear cached resources.

## Terra incognita: continuous dark wood (option F)

Unknown territory uses the approved dark wood with natural knots and restrained lighter grain. It is ordinary wood, with no parchment, navigation lines, creatures or animation. Keep this visually separate from high-seas clouds and the approved 20-percent fog-of-war dimming on explored but currently unseen tiles.

`graphics/map/unexplored` now has only two runtime PNGs: `wood.png` (1024 x 683, 256-colour indexed PNG, approximately 638 KiB) and `edge-masks.png` (512 x 128, eight alpha masks in a four-column/two-row atlas). Resource keys are `image.map.unexplored.wood` and `image.mask.unexplored.edges`. The original two centres, sixteen coloured borders and their nine mappings were removed. The two old variants of each border had identical alpha, so only one geometry per direction is needed. Atlas order is N, NE, E, SE, S, SW, W, NW. Each cell is 128 x 64. White RGB is irrelevant; alpha preserves the existing reveal contours. Do not recolour this technical atlas or turn it into painted terrain.

`UnexploredMapBackground` fills damaged regions of the retained non-animation map buffer from one world-anchored wood source. Known terrain covers that background; animated water/river footprints remain transparent in the static buffer so their normal animated ground below stays visible. The exact outermost map tiles use cached masked fragments, preserving the pixel boundary against the off-map black background. Other tile previews and unbuffered rendering use the same masked-fragment fallback. There is no full-world bitmap and no new per-frame wood composition. Ordinary panning reuses the existing retained buffers.

At normal scale the texture repeats over 1536 x 1024 logical pixels: twelve tile widths and thirty-two half-height row strides. The period scales with the actual snapped tile dimensions, keeping grain and knots attached to the same world positions while panning and zooming. `UnexploredImageCreator` draws whole source periods with fixed integer destination rectangles and nearest sampling; scaled `TexturePaint` was rejected because partial clipped repaints could sample it differently. No large upscaled texture is retained at high zoom. Reveal-edge fragments share source phases and an 8 MiB LRU bound per image library; cached masks/fragments reset on zoom and cache/resource generation changes.

The texture is derived from the approved F artwork, with the edges prepared for repetition. Exact built-in image-edit prompt, painted master, removed-file hashes, mask layout, production preview and implementation report are under `.codex/art/terra-incognita-wood-runtime/` and `.codex/reports/2026-12-04-unexplored-wood.md`. Package the painted wood with `python .codex/tools/package_unexplored_wood.py`; the alpha atlas is the canonical geometry source and needs no regeneration. Do not rerun the old concept-only ImageLibrary overrides as production code.

Check with `.codex/tools/UnexploredWoodCheck.java` (retained/full frame parity, seven zooms, reveal/hide, animated water/rivers, no inner cracks, map corners, cache bounds and invalidation), `BaseGraphicsResourceCheck`, and the existing water/coast pixel comparison. `UnexploredMapBenchmark.java` measures the real renderer without opening a game window; its timings are not display FPS. The shipping background approach reduced first-use work relative to a separately tested version that constructs masked wood tiles, while warm scrolling was broadly similar.

## Terrain resource bonuses

The twelve map-resource sprites are in `graphics/map/terrain_bonus`, outside the terrain subfolders. They are the resource bonuses, not terrain foundations or goods/inventory icons. Keep the existing `image.tileitem.model.resource.*` keys and all resource rules, quantities, yields and depletion behaviour unchanged.

Use the original Colonization resource silhouettes with the approved refined pixel finish: small strongly recognisable subjects, upper-left lighting, high map perspective, warm highlights/cool recesses and rich natural colours. Use natural resource forms rather than carts, crates, badges or generic UI symbols. Ground patches must be minimal and irregular; avoid square bases, thick black outlines, large fuzzy shadows and photorealistic/3D objects. A tiny tight contact shadow is allowed. Make the silhouette legible on its actual terrain, not just against a neutral preview background.

| Resource basename | Visual subject |
| --- | --- |
| `game` | Brown stag, modest antlers and slim legs |
| `minerals` | Mixed ochre/gold, copper-brown and grey mineral cluster |
| `ore` | Dark slate/charcoal iron outcrop with rusty seams |
| `silver` | Cool grey rock with a bright silver-white vein |
| `lumber` | Two warm bark-covered logs with pale cut ends |
| `furs` | Brown beaver with a clear broad paddle tail |
| `tobacco` | Broad dark/medium green tobacco leaves with visible ribs |
| `sugar` | Segmented yellow-green canes and narrow darker leaves |
| `cotton` | Three asymmetric white bolls, brown stem and green leaves |
| `oasis` | One palm, compact blue pool and a few small reeds |
| `grain` | Golden maize ears and green husks, not wheat |
| `fish` | Two silver-grey fish with a few small blue ripple arcs |

All twelve use a shared **64 x 48** transparent canvas, with normal `name.png`, 128 x 96 `.size128.png` and 256 x 192 `.size256.png`. These are three source resolutions, not random artwork variations or animation frames. Scale each subject to its own slot rather than stretching every icon to the full canvas. The nominal ground baseline is y=42 with small padding for shadow/edge antialiasing. Keep animals, leaves and palm fronds intact. Existing arbitrary `.size2` and `.size9` alternatives are replaced with actual-width names. Map drawing still uses the existing centred resource layer above forests and relief; no extra layer or runtime composition is added.

Use `.codex/tools/build_terrain_bonus_colonization.py`. Per-subject size slots, source alpha extraction and production packaging are recorded there. Painted sources, twelve exact built-in image-generation prompts, projected masters, manifests and actual TileViewer examples are in `.codex/art/terrain-bonus-colonization/`. `terrain-resources-preview.png` shows all twelve at normal scale and 2x on suitable grounds, including forests and relief. `TerrainBonusArtCheck.java` covers actual resource/model/UI loading, three source sizes, six map scales, cache identity, small/grayscale icons, source margins and absence of opaque backgrounds. At tiny downsampled sizes the padding can legitimately contribute a partly transparent first-row pixel; do not mistake that sampling effect for source-art clipping. The map/rule hash check and resource audit must pass after regeneration. These are external image resources, so artwork-only changes require a game restart, not a Java rebuild.

## Forest naming and ground pairing

Each forest has one fixed ground type. Folder names and PNG basenames combine the ground name with the forest name; game resource IDs stay unchanged.

| Ground | Forest folder and basename |
| --- | --- |
| Prairie | `forest/prairie_broadleaf/prairie_broadleaf` |
| Plains | `forest/plains_mixed/plains_mixed` |
| Grassland | `forest/grassland_conifer/grassland_conifer` |
| Savannah | `forest/savannah_tropical/savannah_tropical` |
| Marsh | `forest/marsh_wetland/marsh_wetland` |
| Swamp | `forest/swamp_rain/swamp_rain` |
| Desert | `forest/desert_scrub/desert_scrub` |
| Tundra | `forest/tundra_boreal/tundra_boreal` |

Append `.png` for the plain forest, the existing four-digit river-style code for water corridors, or `-n/-e/-s/-w` for corner fillers. For example, `prairie_broadleaf0101.png` and `plains_mixed-e.png`. The high-resolution suffix remains `.size9.png` for now; it still means 512 pixels wide. This reorganisation changes no image dimensions or artwork. Arctic has no forest and now lives separately at `terrain/arctic`, outside `flatlands`.

### Composition variation for the eight completed sets

Ordinary forest tiles now have **12 pre-rendered compositions**, A-L, in each completed set. River-bearing tiles retain three compositions A-C for each of the fifteen connection shapes. Four corner fillers complete the set: **61 logical images / 134 PNGs**. Ordinary woodland uses 128, 256 and 512 pixel source widths; rivers/corners retain two widths. This adds thirty PNGs per forest family rather than multiplying every river shape by twelve.

The original A-C PNGs and all their river/corner images are retained byte-identical. Additional ordinary layouts use different groupings around small clearings and subtly varied crown widths (93-107 percent), preserving the painted light direction and palette. No mirroring or recolouring is used. Offline selection keeps mean canopy coverage near the approved density, including the open desert scrub and the thinned wet-ground sets.

On the main map, a stable coordinate hash chooses one of three layouts within four spatial groups: `hashModulo3 * 4 + (x & 1) + 2 * (y & 1)`. This prevents identical compositions along shared NE/SE/SW/NW edges and E/W corner contacts. N/S corner-only neighbours may still share a layout. River tiles use `hashModulo3`. The `.phase_l` key opts an ordinary forest into the expanded set; older or incomplete forest resources retain the previous fallback. Canonical graphical overrides retain their own artwork through the existing same-directory safeguard.

The 256-wide ordinary source reduces first-use zoom work compared with resizing the 512-wide source for small zoom steps. The saved source count is independent of the twelve layout choices.

Only image selection changes during play. All grouping, clearance, width variation and density matching happen offline; the normal image cache reuses zoomed sprites. Runtime drawing still uses one forest sprite per tile. The new distribution is not an increase in source-resolution count. Cross-set preview and validation: `.codex/tools/ForestVariationPreview.java`, `.codex/art/forest-variation-expansion/game-preview.png`. Source coverage, retained hashes and added bytes are recorded in `.codex/reports/forest-variation-expansion.json`.

### Built mixed forest: `plains_mixed`

This set now uses imagegen-painted individual hardwood and conifer sprites assembled offline into complete forest overlays. It follows the approved forest concept: grouped pixel-art foliage, upper-left lighting, readable trunks, muted warm highlights and irregular forest margins. There is no painted ground layer; the existing plains tile shows through the transparent gaps.

The set has **twelve ordinary pre-rendered compositions**, with 16-17 full-size trees in each plain forest tile. The canonical image is composition A; `_phase_b` through `_phase_l` are ordinary alternatives. River layouts retain only A-C. These letters describe compositions, not the eight world-aligned relief phases. `TileViewer` selects the composition deterministically from the tile coordinates through `ImageLibrary.getScaledForestImageForTile`. Nothing is randomly changed during redraw or zoom, and no trees are assembled during gameplay. Requested-size images use the existing image cache.

The first three compositions have all fifteen river corridor shapes. River-style digits retain their existing NE, SE, SW, NW meaning. The broad river mask plus a small bank defines the clearance; smaller rivers fit inside it. Whole trees are placed or omitted, with smaller trees where appropriate along banks; no river mask slices through a crown. All four forest corner fillers have been replaced in the same style. As elsewhere, the unconnected editor river style 0000 deliberately uses 0100.

There are 61 logical images: 12 ordinary layouts, 3 x 15 river layouts and 4 corner fillers. Ordinary forest images use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336, yielding 134 runtime PNGs. High-resolution files retain the existing `.size9` suffix. The additional ordinary compositions are explicit `.phase_b` through `.phase_l` resource keys, avoiding accidental numeric-variant discovery. Forest sets without these optional keys continue using their existing image. A mod replacing a canonical image in another folder does not inherit the base set's compositions.

Artwork source and manifest: `.codex/art/forest-plains-mixed` and `.codex/art/forest-concepts/plains-mixed-tree-atlas.png`. Rebuild with `python .codex/tools/build_plains_mixed.py`. Actual renderer checks and previews: `.codex/tools/MixedForestCheck.java`, `.codex/art/forest-plains-mixed/game-preview.png`. The original concept sheet remains an art-direction reference; the game preview is rendered from the installed sprites.

### Built conifer forest: `grassland_conifer`

This set follows the approved conifer concept: full evergreen pines, firs and spruces, tiered pointed silhouettes, deep green shaded branches, muted lit tips and visible brown trunks. The illustration style and upper-left lighting match `plains_mixed`; tree shapes and the cooler evergreen palette make it distinct. The grassland ground remains visible through transparent gaps.

It uses the same twelve ordinary / three river composition keys and coordinate selection as the mixed set. Normal tiles contain 20-21 trees, including younger conifers. All fifteen river-corridor shapes are present for each of the three river compositions; whole smaller trees can fit beside a bank without slicing foliage. Four smaller conifer corner fillers complete the set. There are 61 logical images: ordinary layouts use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336. This totals 134 PNGs. High-resolution files keep `.size9` naming.

The shared offline compositor is `.codex/tools/build_plains_mixed.py`; the conifer entry point `.codex/tools/build_grassland_conifer.py` supplies its atlas, species layout and composition roots. It does not rebuild or overwrite the mixed set. Sources, manifest and actual-renderer previews are under `.codex/art/forest-grassland-conifer`. The exact imagegen prompt is stored there as `prompt.md`. `ConiferForestCheck.java` checks all styles and scales, and renders forest edges, rivers, a repeated field, and a transition to `plains_mixed` using the existing terrain masks.

### Built broadleaf forest: `prairie_broadleaf`

This set follows the approved prairie broadleaf concept: broad irregular layered crowns, branching brown trunks, medium green foliage, deep green shaded undersides and restrained yellow-green lit tips. It contains only deciduous trees, so the round canopy silhouettes distinguish it from both the pointed conifer set and the mixed set. Small gaps reveal the existing prairie ground without introducing a separate painted ground patch.

The set uses the same twelve ordinary / three river pre-rendered compositions and cached selection as the completed mixed and conifer sets. Normal sprites contain 15-16 trees. The first three compositions include all fifteen river corridor shapes; whole smaller trees can fit beside a bank without slicing foliage. Four smaller broadleaf corner fillers complete the set. There are 61 logical images: ordinary layouts use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336. This totals 134 PNGs. High-resolution files keep `.size9` naming.

Build using `.codex/tools/build_prairie_broadleaf.py`, which reuses the shared offline compositor with a broadleaf-only atlas and its own deterministic root placement. Artwork, exact prompt, manifest and actual TileViewer previews are under `.codex/art/forest-prairie-broadleaf`. `BroadleafForestCheck.java` checks river shapes/magnitudes, six scales, stable composition selection, cache reuse, unchanged fallback and mod overrides, and renders forest edges, river banks, repeated woodland and the transition to `plains_mixed`.

### Built tropical forest: `savannah_tropical`

This set follows the approved tropical woodland concept: a balanced mixture of spreading tropical hardwood crowns and clearly recognisable palms with curved/arching fronds, brown branching or curved trunks, warm green lit tips and deep green shaded foliage. Upper-left lighting and grouped-pixel detail match the completed temperate sets. Individual crowns and visible trunk gaps distinguish this woodland from the future denser rainforest. The existing ochre savannah remains visible through transparent gaps.

It uses twelve ordinary layouts, three layouts for each of the fifteen river corridor shapes, and four tropical corner fillers. Normal sprites contain 15-17 trees, with varied taller palms and younger/smaller trees. Whole-tree placement and smaller bank-side trees keep crowns intact and rivers clear. There are 61 logical images: ordinary layouts use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336. This totals 134 PNGs. High-resolution files retain `.size9` naming.

Build using `.codex/tools/build_savannah_tropical.py`, which reuses the shared offline compositor with tropical source art and deterministic placement. Source atlas, exact imagegen prompt, manifest and actual TileViewer previews: `.codex/art/forest-savannah-tropical`. `TropicalForestCheck.java` covers composition selection, all corridor shapes and magnitudes, six scales, cache identity, old-forest and mod fallback, then renders forest edges, river banks, a repeated field and a transition to `plains_mixed`. It uses the existing composition-aware game code; no additional runtime draw pass or tree assembly is needed.

### Built wetland forest: `marsh_wetland`

This set follows the approved drasland woodland concept: spreading alder-like and multi-stem trees, recognisable drooping willow crowns, brown/grey-brown branching trunks, deep olive-green shadows and warm sage/yellow-green lit foliage. Upper-left lighting and grouped-pixel detail match the completed forest family. Trees keep their own foliage colours; the blue-green marsh ground remains visible through transparent gaps.

It uses twelve ordinary layouts, three layouts for each of the fifteen river corridor shapes, and four wetland corner fillers. Normal sprites contain 12-13 trees and two small reed/sedge clumps, leaving more open drasland between the stands. Reeds stay 6-8 logical pixels high and accent the margins; they do not form a painted ground carpet or replace substantial tree cover. Whole-tree placement and smaller bank-side trees keep crowns intact and rivers clear. Small plants are never enlarged by the river-clearance fallback. There are 61 logical images: ordinary layouts use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336. This totals 134 PNGs. High-resolution files retain `.size9` naming.

Build using `.codex/tools/build_marsh_wetland.py`, reusing the shared offline compositor with wetland source art, deterministic tree roots and small reed positions, and wetland-specific corner fillers. Atlas, exact imagegen prompt, manifest and actual TileViewer previews: `.codex/art/forest-marsh-wetland`. `WetlandForestCheck.java` covers composition selection, all corridor shapes and magnitudes, six scales, cache identity, old-forest and mod fallback, then renders edges, river banks, a repeated field and a transition to `plains_mixed`. It uses the existing composition-aware game code, with no additional runtime draw pass or tree assembly.

### Built rainforest: `swamp_rain`

This set follows the approved humid rainforest concept: broad layered tropical hardwood crowns, a few taller emergent/buttressed trees, occasional restrained lianas and relatively few palms. Deep green shadows and fresh green illuminated leaf groups retain readability against the dark swamp ground. Upper-left lighting and grouped-pixel detail match the completed forest family. Greater canopy density and height layering distinguish it from the more open `savannah_tropical` woodland.

It uses twelve ordinary layouts, three layouts for each of the fifteen river corridor shapes, and four rainforest corner fillers. Normal sprites contain 14-16 trees, leaving more openings while retaining the fullest canopy of the wet-ground sets. Whole-tree placement and smaller bank-side trees keep crowns intact and rivers clear. There are 61 logical images: ordinary layouts use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336. This totals 134 PNGs. High-resolution files retain `.size9` naming.

Build using `.codex/tools/build_swamp_rain.py`, reusing the shared offline compositor with rainforest art, taller/dense deterministic root placement and the established corner geometry. Source atlas, exact imagegen prompt, manifest and actual TileViewer previews: `.codex/art/forest-swamp-rain`. `RainForestCheck.java` covers composition selection, all corridor shapes and magnitudes, six scales, cache identity, old-forest and mod fallback, then renders edges, river banks, a repeated field and a transition to `plains_mixed`. It uses the existing composition-aware game code, with no additional runtime draw pass or tree assembly. Ground texture and terrain masks are unchanged.

### Built scrub woodland: `desert_scrub`

This set follows the approved dry scrub woodland concept: low irregular acacia-like umbrella crowns, dense thorn-tree/shrub foliage, short gnarled grey-brown trunks and muted olive/sage greens. Grouped-pixel detail, shaded leaf masses and upper-left lighting maintain the family style. It is substantially woody cover, with visible sandy glades, rather than grass tufts or scattered decorative dots. No cacti, palms or painted sand layer are added.

It uses twelve ordinary layouts, three layouts for each of the fifteen river corridor shapes, and four lower scrub-specific corner fillers. Normal sprites contain eight or nine compact woody plants with broad sandy gaps, with mature trees 16-20 logical pixels high and smaller thickets below that. Whole-tree placement and smaller bank-side trees keep silhouettes intact and rivers clear. There are 61 logical images: ordinary layouts use 128 x 84, 256 x 168 and 512 x 336; river/corner images retain 128 x 84 and 512 x 336. This totals 134 PNGs. High-resolution files retain `.size9` naming.

Build using `.codex/tools/build_desert_scrub.py`, reusing the shared offline compositor with scrub source art, low deterministic plant placement and smaller corner accents. Source atlas, exact imagegen prompt, manifest and actual TileViewer previews: `.codex/art/forest-desert-scrub`. `ScrubForestCheck.java` covers composition selection, all corridor shapes and magnitudes, six scales, cache identity, old-forest and mod fallback, then renders edges, river banks, a repeated field and a transition to `plains_mixed`. It uses the existing composition-aware game code; the desert ground and terrain masks are unchanged.

### Built boreal woodland: `tundra_boreal`

This completes the eight forest families. The set follows the approved northern woodland concept: slender irregular spruces and pines with dark cool green foliage, mixed with pale-trunked birches and restrained sage/yellow-green leaves. Branch tiers, airy birch crowns, visible trunks and the cool tundra ground distinguish it from the fuller warm-ground conifer set. Upper-left lighting and grouped-pixel detail match the rest of the family. No snow, painted ground cover or colour-tinting to the terrain is added.

It has twelve ordinary compositions, three compositions for each of the fifteen river corridor shapes, and four boreal corner fillers. Ordinary sprites contain 19-20 trees, with different mature/young heights and small glades. The shared expanded-layout rules prevent identical compositions across shared edges and E/W corner contacts. Whole-tree placement preserves silhouettes beside clear rivers. The 61 logical images use 128 x 84, 256 x 168 and 512 x 336 for ordinary woodland, while river/corner images retain 128 x 84 and 512 x 336, totalling 134 PNGs. High-resolution files retain `.size9` naming; the middle ordinary source is `.size256`.

Build using `.codex/tools/build_tundra_boreal.py`, reusing the shared offline compositor with northern source art, deterministic species/height placement and mixed conifer/birch corner accents. Source atlas, exact imagegen prompt, manifest and actual TileViewer previews: `.codex/art/forest-tundra-boreal`. `BorealForestCheck.java` covers composition selection, all corridor shapes and magnitudes, six scales, cache identity, canonical type-only UI artwork and graphical mod overrides. It renders river banks, woodland edges, a repeated field and a transition to `plains_mixed`. The existing game code already supports the new resource keys; no additional runtime draw pass or tree assembly is needed. The other seven forest sets, ground textures and terrain masks are unchanged.

## Terrain transition masks

The existing masks in `../terrain_masks` are the approved terrain transitions. Moving this documentation does not change any artwork. Resource IDs such as `image.mask` and `image.mask.ne` remain unchanged; `data/base/resources.properties` supplies their current paths.

These masks soften **colour boundaries** inside the isometric grid. They do not change tile coordinates, hit areas, movement rules, or the outline of forest/relief sprites. Only alpha matters: 0 hides the source, 255 shows it, intermediate values blend. The engine multiplies source alpha by mask alpha (`DST_IN`); a mask cannot fill an already transparent source pixel.

| Files in `terrain_masks` | Purpose |
| --- | --- |
| `mask-center.png` | Opaque diamond clip for composed coast, river and delta images; transparent outside the tile |
| `mask-center-ne/sw/nw/se*.png` | Blend the corresponding neighbour's ground into the current tile |
| `mask-special-beach_ne/sw.png` | Include beach fragments in NW/SE transition corners; these do not replace `beach_masks` |

### Paired boundaries and corners

NE is the upper-right edge and pairs with SW, the lower-left edge. NW is the upper-left edge and pairs with SE, the lower-right edge. Paired masks derive from the same physical seam. Their weights complement each other at that seam; a displacement above 50 percent on one side requires a correspondingly lower weight on the opposite side. Compare them after their map translation, not by adding two complete PNGs at the same origin.

The approved transition bands use a smooth, broad blend, subtle contour displacement and varying width. Both effects taper near endpoints so different variants obey the same multi-way corner constraints. **Never soften the outer edge of `mask-center`**: all ground pixels inside the diamond must remain covered. Soft internal blend boundaries and beach-helper contours are allowed.

### Matching variants

Each side has four variants: the calm base `mask-center-ne.png` and organic `mask-center-ne2.png`, `ne3.png`, `ne4.png`, with equivalent sets for the other sides. Keep NE/SW counts equal and NW/SE counts equal. The engine uses a stable seed for the shared neighbour relationship so opposite sides select the matching variant.

Numbered variants are listed **before** the unnumbered base in `ImageResource`. With four variants, indices 0, 1, 2 refer to suffixes 2, 3, 4; index 3 is the calm unnumbered image. When variations are enabled, indices 0-2 are used; otherwise the last/base image is selected. This numeric suffix convention is distinct from `.size256` and `.size512`, which select source resolutions.

### Rendering and quality settings

`TileViewer` draws ground transitions in NE, SW, NW, SE order. With nice corners enabled, `BaseTileTransitionImageCreator` includes earlier NE/SW blends and relevant neighbour beach corners when constructing NW/SE. Four independently blurred edges are insufficient at a junction of different terrain types.

The lowest graphics-quality setting skips land transitions. Normal quality uses nice corners; high quality additionally uses organic variants. The calm base variant also has a soft blend. Saves and debug mode do not determine the mask selection.

The three source dimensions are 128 x 64, 256 x 128 and 512 x 256. At intermediate zoom levels, blend alpha is smoothly resized then clipped to the exact scaled tile. The centre mask recreates that exact pixel diamond. Opaque ground and the legacy beach source are also fitted to it, including the low-resolution path. Correct mask coverage alone cannot repair missing source pixels.

### Regeneration and checks

The current masks need no regeneration. For a deliberate future change, run from the project root:

```powershell
python .codex/tools/art/build_terrain_masks.py
java -Xmx2G -cp "jar/*" .codex/tools/art/TerrainMaskCheck.java after
```

The generator overwrites active masks directly. Its contour reference and prompt live under `.codex/art/terrain-masks`, and its source under `.codex/tools/art`. It derives broad, smoothed contours without adding random grain or large blotches; raster coverage, complementary weights, corner constraints and zoom dimensions are deterministic.

Check four-terrain junctions, repeated boundaries, coasts/islands, rivers/deltas, variants on/off, and several zoom and quality settings. `TerrainMaskCheck` renders through the actual `ImageLibrary` and transition code without opening a game window. Rendered examples and results are stored as `.codex/reports/terrain-masks-*`.

## Connection masks are not resolutions

For relief, bit 0=NE, bit 1=SE, bit 2=SW, bit 3=NW. `m00` is isolated; `m15` connects all four edges. Both hills and mountains count as connected relief. The current system has one isolated image plus fifteen masks times eight world phases: **121 logical images per relief type**. The phase formula is `floorMod(x,2) + 2*floorMod(y,4)`. It preserves world alignment; do not collapse phases merely to reduce resolution files. The guide shows one shared construction shape per mask, not eight separately illustrated phases.

Forest river-style digits are ordered NE, SE, SW, NW, with any nonzero magnitude mapped to 1. No river selects the plain forest image; the editor's river style 0000 deliberately falls back to 0100. Each forest type has the plain image, fifteen corridor shapes, and four corner fillers (`-n/-e/-s/-w`). Those corner fillers are not extra edge bits.

River resource suffixes list connected directions alphabetically, not in bit order. River widths 1 and 2 share ports. Coast suffixes list **land neighbours**, also alphabetically; omit a corner already covered by an adjoining edge. Use `layout.json` and the sheets rather than guessing from the filename.

## Source resolutions and speed

Active flatlands, ocean, relief and terrain masks now retain three source widths: **128, 256, 512**. The normal PNG is 128 wide; `.size256` and `.size512` explicitly state pixel width. Completed forest sets use three ordinary source widths (128, 256, 512), while rivers/corners retain 128 and 512. The historical `.size9` means the 512-wide image, not nine pixels; the new ordinary middle source is explicitly `.size256`. Other image families retain their existing formats. Logical connection shapes are preserved.

FreeCol selects a suitable source, resizes for a requested zoom and caches that result. Panning reuses the result. Three source resolutions do not imply three draws per frame. Sources and decoded alternatives are lazy-loaded; the current loader retains the base and at most one decoded alternative per resource.

Local comparative measurements across 271 terrain resources found that three formats avoided the expensive first intermediate zoom seen with only two formats, while reducing file/header work compared with sixteen. These are aggregate image-loading timings, not in-game FPS or full startup timings. Reports and CSVs: `.codex/reports/terrain-size-benchmark.csv`, `terrain-first-zoom-benchmark.csv`, `terrain-three-source-sizes.json`.

## End checks

Check all four ports and mixed hills/mountains, corner-only neighbours, map edges, river widths and deltas, forests with and without rivers, coast islands, four-way terrain boundaries, multiple zoom levels, and quality/variation settings. Verify base coverage with no gaps or outside spill. Do not copy guide labels, wireframes, or debug colours into final art.

## Relief filenames

Runtime images in `hills` and `mountains` use the same readable, alphabetically sorted direction suffixes as river/coast resources:

- `hills.png` / `mountains.png`: isolated relief, without connected neighbours.
- `hills_ne_phase_b.png`: NE connection, world-alignment phase B.
- `mountains_ne_sw_phase_a.png`: NE and SW connections, phase A.
- `mountains_ne_sw_phase_a.size256.png`: the same logical image at 256 pixels wide.

Directions are `ne`, `nw`, `se`, `sw`; only connected shared edges are listed. For each of the fifteen nonempty connection shapes, eight phases preserve world alignment. Letters avoid FreeCol's numeric filename suffix convention for randomly selected variations. Phase letters are positional, not random artwork choices:

| Phase | x modulo 2 | y modulo 4 |
| --- | ---: | ---: |
| a | 0 | 0 |
| b | 1 | 0 |
| c | 0 | 1 |
| d | 1 | 1 |
| e | 0 | 2 |
| f | 1 | 2 |
| g | 0 | 3 |
| h | 1 | 3 |

Internal `image.tileoverlay...connected.m<mask>.p<phase>` resource IDs remain stable. They are lookup keys; the resource file maps them to these descriptive filenames. There are 121 logical images and three source sizes per relief family. No random variants or extra rendering passes have been introduced.


### Calm sea and shared water palette (2026-12-03)

The ocean is deliberately quiet and subordinate to land: faint broken ripples, no dense bright streaks. Keep one static ocean source frame. Rivers and sea use the shared blue [43, 69, 137]; river flow may have slightly stronger detail. The offline source calibration is defined in `.codex/art/water-icons-refinement/water-palette.json`, consumed by both water builders. Do not separately brighten or shift the river hue. Preserve existing coast, river and delta masks, source dimensions, and cached rendering.
