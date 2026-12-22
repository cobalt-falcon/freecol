# Settlement Art Style Guide

## 1. Visual style

Create refined, colourful pixel art in the spirit of **Colonization (1994)**.
Use clear silhouettes, rich material colours and deliberate pixel clusters.
Settlements must remain recognisable among forests, rivers, resource icons and
other busy map elements at normal playing scale.

Follow the map's **2:1 isometric axes and elevated viewpoint**. Roofs, walls,
streets and courtyards must belong to the same projection. Show generous roof
surfaces and restrained facade heights; avoid the almost frontal buildings of
the previous settlement artwork.

Light comes from the upper left. Separate volumes with compact shadows, dark
contact edges and selective bright roof edges. Prefer light walls against dark
roofs and warm roofs against cooler surrounding terrain. Use small coloured
accents where they improve recognition. Avoid muddy brown masses, random noise,
blur, glossy rendering, oversized outlines and cartoon proportions.

The cultural directions below are **design instructions**, not claims that one
building type represents every place or period within a culture. Cultural
overrides change materials and architecture while preserving the common layout.

## 2. Dimensions and construction guides

### Authority: style guide before guide drawings

**This style guide, especially its culture-specific instructions, takes precedence
over the guide drawings.** Guides are construction aids for placement, scale,
clearance and registration, not compulsory architecture or silhouettes. Do not
stretch low houses into tall boxes, turn every wall into the same diamond ring,
or crop away distinctive roofs, gates and bastions to match a wireframe. Preserve
the canvas, map projection, tile limits, road/mission/flag clearances and room for
the largest town. When cultural architecture needs a different envelope, record
it in `layout.json` and adapt the working guide/export mask to the design.

### Shared canvas and projection

- Every runtime layer uses an uncropped transparent **128 Ã— 96** canvas and a
  corresponding **512 Ã— 384** detail version, conventionally named `.size9.png`.
- Preserve the same composition, anchors and proportions at both resolutions.
  The detail version refines the drawing rather than changing the design.
- The actual ground tile is **128 Ã— 64**. Its diamond on the settlement canvas
  has vertices **(64,32), (128,64), (64,96), (0,64)**. The map painter places the
  canvas at `(0,-32)` relative to that tile.
- Ground projection: `x = 64 + u - v`, `y = 64 + (u + v) / 2 - z`.
- Ground surfaces, road ends, shadows and future moats stay inside the tile
  diamond. The approved flag and mast deliberately extend above it while
  remaining inside the common canvas. Use the culture's required building and
  wall silhouettes; update construction metadata when their envelopes change.

The diamond limits the available ground; it does not prescribe a diamond-shaped
town. Rounded, clipped, irregular or six-sided outlines are acceptable inside
the reserved space. Do not revive the previous oversized hexagonal layout.

### What the guides define

Construction metadata is in the root-level `layout.json` and `how-to.md`,
with matching PNGs in `.guides_european` and `.guides_native`. The layout stores
common geometry once and each family under `families.european` or `families.native`. The labelled overview distinguishes:

1. **Tile / outer diamond:** the maximum ground boundary.
2. **Wall / centred footprint:** the enclosure's ground envelope, centred on
   `(64,64)`, with projected vertices `(64,40), (112,64), (64,88), (16,64)`.
3. **Interior / centred footprint:** the clear interior of the thickest wall,
   using `u,v = -20..20`.
4. **Building floors and marker reserves:** the individual occupied areas.

Building floors stay within `u,v = -18..18`. Preserve the clear space between
buildings, walls, streets and the mission house. The largest settlement must fit
inside every appropriate defence level. The wire boxes define massing, placement
and height limits; their rectangular shapes are not compulsory architecture.

There are **19 distinct construction drawings**, exported under canonical
filenames as 16 European layers and 9 native layers (50 PNGs across two sizes): three grounds, six settlement building layers, eight
wall halves, one mission house and one flag with mast. Layer order is:

**ground â†’ rear wall â†’ buildings â†’ mission house â†’ flag â†’ front wall**.

The near wall hides the foot of the flagpole, which is planted inside the town.
Rear curtain faces must remain behind roofs even where their pixels descend
below the wall coping. Split wall artwork at the actual side-corner joins,
outside the building reserves; a straight cut through the upper town is not a
valid front/back division. Front and back alpha masks remain complementary.

### Grounds and streets

Use exactly **ground_a, ground_b and ground_c** for both European
and native settlements. Do not add a separate native ground, a defence-dependent
ground or an approach layer. Their respective ground radii are 13, 19 and 22
map units around the same centre.

- **Small:** one road from the centre to `(25,0)`, leaving towards the lower right.
- **Medium:** the same outgoing road, plus a lower-left internal arm to `(0,17)`.
- **Large:** main arms to `(25,0)`, `(0,20)`, `(-18,0)` and `(0,-18)`. Add the
  approved internal streets at `u=-9`, `u=11` and `v=-9`, as recorded in the JSON.

Only the lower-right road continues beyond the wall footprint. The lower-left
arm stops just inside it. Additional large streets stay inside the interior
footprint and must clear both native and European large building plans.

### Ground surface character

**Approved baseline (2 December 2026):** the current `generic_european/ground_a`,
`ground_b` and `ground_c` artwork, in both normal and `.size9` resolution, defines
the ground style for future work. Preserve its sparse coverage, short access
paths, restrained planting and fine material detail. Apply this treatment to
generic and culture-specific grounds, European and native alike; culture-specific
materials may vary without increasing vegetation density or filling the plot.
The older masters below are supporting material references, not permission to
restore their larger planted areas or longer road extensions.

Do not include swastikas or swastika-like motifs, including accidental hooked-cross
patterns formed by paths, paving, grass gaps or their combination with buildings.
Check both the isolated ground and the assembled settlement at playing scale.
Prefer organic, asymmetrical circulation; if a decorative connection creates a
hooked-cross reading, interrupt or omit that connection while preserving required
access routes and building clearances.

Use the older generic, French and Spanish ground masters as material and edge
references: **organic, lightly worn clearings with earth tracks, grass pockets
and local patches of stone**, rather than a filled diamond of dirt or paving.
Their old road arrangements and dimensions are not layout references; the current
guides still determine the footprint limits and the road network.

The guide outline is a maximum envelope, not an instruction to paint that entire
shape. Let the level's approved worn-earth track or tracks connect to small open
areas, with transparent breaks and subdued olive-green grass tufts nearby. Never
invent additional branches for level 1. The
surrounding terrain should remain visible through the gaps. The outer contour
must be asymmetric and broken, with shallow natural incursions. A few chips taken
from an otherwise solid diamond do not achieve this effect.

Keep vegetation sparse: a few small, separated tufts or low plants beside the
tracks, with occasional loose stones. Do not surround the clearing with a grass
border, plant a continuous green carpet, or clip plants into square blocks. Most
of the space between the paths must show the underlying map terrain.
Do not increase planting with settlement size: the progression is primarily from
a simple dust track to modest central paving and then a tidier paved centre.

Register the path centre and lower-right endpoint to the guides instead of
stretching the complete artwork bounds to fill the plot. Preserve the artwork's
irregular transparent contour inside the allowed envelope. The lower-right
endpoint is `(25,0)`, only one map unit beyond the wall footprint. Finish it with
a short, broken, fading shoulder rather than a long narrow straight ribbon.

Roads are gently worn earth or gravel tracks in the same colour family as their
surroundings. Make their edges uneven and their shoulders dissolve into nearby
soil and grass. Follow the guide centre lines and clearances, but do not reproduce
the cream wire guides as bright, ruler-straight stripes. Avoid pale road ribbons
drawn on top of a dark uniform carpet.

- **ground_a / level 1:** one short, unbranched dust path from the settlement
  centre towards the lower-right exit, following the guide. Add a little grass,
  a few small loose stones and low plants. Do not add a crossroads, junction,
  side paths or faint secondary earth arms. Most surrounding space stays open
  or transparent. The path must read as a single simple access track.
- **ground_b / level 2:** the two guide-aligned dust-path arms with more worn
  ground around them. A modest, connected patch of simple tiles or flagstones
  may appear in the centre. Keep the outer paths dusty, with grass pockets and
  plants; do not spread paving uniformly over the footprint.
- **ground_c / level 3:** a visibly tidier and more substantial paved centre,
  with coherent grey-brown flagstones or cobbles and short connecting streets
  in the approved corridors. Let paving give way to dust paths, earth and plants
  towards the outskirts. Preserve an irregular, open outer edge. The central
  paving should be recognisably more developed than level 2 without covering
  the whole tile as a geometric slab or outlining a decorative road symbol.

Keep the palette warm, earthy and relatively low-contrast: tan, ochre, muted brown,
warm grey stone and restrained olive green. Buildings remain the visual focus.
Use fine deliberate pixel clusters, not coarse random noise. All layers are flat
ground decals with real transparency: no raised island, bevel, dark perimeter
outline, floating shadow, blurred halo or coloured matte. Do not copy the hay
bales or other culture-specific props from the style references into this generic
ground set. The overview's large street-and-building-floor panel remains a
diagnostic drawing, not a fourth ground.

Before accepting a new ground, compare it with the approved three-level set both
on its own and beneath the actual buildings and walls at playing scale. Reject
square or diamond-shaped planting, conspicuous road stubs, hard crop edges,
dark translucent mattes and accidental symbolic road patterns. Terrain must
remain visible through the open areas, and buildings must remain the focal point.

## 3. Settlements

### Common description

Size growth must be visible through occupied area, building count and height.
Do not enlarge the same sprite to represent a larger settlement. Preserve clear
individual roofs and readable gaps. Put small props inside the building reserves;
never obstruct a street, gate, mission house or flag.

The current guides contain **2 / 4 / 8 European buildings** and **2 / 4 / 7 native
buildings** for small / medium / large. Use those counts and circulation as the
base layout. Let cultural architecture determine roof forms and natural heights;
preserve real street clearances and town fit rather than filling the guide boxes.

### Generic European

Use a modest colonial vocabulary of timber, simple framing, restrained plaster
and occasional stone. Combine cream, sandy and grey-brown walls with warm
red-brown and dark grey roofs. Small green or blue-green shutters may provide
accents. Keep distinctive national landmarks for cultural overrides.

Small is an open group of simple dwellings. Medium develops a recognisable
village centre and stronger height variation. Large becomes a dense town with a
taller central building, without losing the street gaps and individual roofs.

### Generic native

Use coherent combinations of timber, earth, bark, reed and woven materials.
Prefer warm honey, ochre and reddish-brown roofs against darker structural wood
and lighter earthen walls. Rounded or elongated roofs may replace the guide's
rectangular roofs while staying within the same reserves.

Small is an open pair of dwellings. Medium adds variety and a communal focus.
Large includes a more substantial communal building. Avoid mixing conspicuous
regional motifs into the generic set.

### European cultural deviations

Unspecified features inherit the generic European design. Material accents on
building foundations or tiny yards belong within the building layer; they do
not create additional ground variants.

| Culture    | Changes from generic European settlements                                                                                                                                                   |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Dutch      | Red-brown brick houses, stepped or shaped gables and dark roof accents. Increase the number and stature of gabled houses with size. Small clinker details may appear within building yards. |
| English    | Timber framing, muted plaster infill, brick chimneys and compact pitched roofs. Larger buildings become more regular and substantial, with brick increasingly visible.                      |
| French     | Pale stone or plaster, steep dark slate roofs, restrained dormers and compact civic buildings. Use cool roof colours against warm, light facades.                                           |
| Spanish    | Warm plaster, terracotta roofs, simple shaded entrances and courtyard-like gaps. Progress from small low flat-roofed terraced houses to substantial, stately colonial residences.           |
| Portuguese | Light plaster, terracotta roofs, restrained stone surrounds and small blue accents. Give larger facades a more regular rhythm without copying Spanish house silhouettes.                    |
| Swedish    | Timber buildings, warm red or ochre accents, pale trim and dark pitched roofs. Larger structures remain strongly defined by their timber construction.                                      |
| Danish     | Brick and plaster, restrained half-timber details and red-brown roofs. Emphasise compact, orderly building groups and simple gable rhythms.                                                 |
| Russian    | Log construction, pale plaster on larger buildings and steep timber roofs. A larger communal building may receive a distinctive roof profile within its existing height reserve.            |

### Russian settlements: creative colonial direction

Use warm honey/larch log construction, restrained visible log ends and pale
carved window trim. Steep dark forest-green and charcoal timber/shingle roofs
contrast with the timber; pale plaster or white stone becomes more prominent
on larger merchant/communal houses. Keep modest red-brown accents and compact
porches inside the house reserves. Small has two simple izbas; medium has four
more varied buildings; large has eight buildings with one modest taller communal
or chapel-like mass. That principal roof may have one small ochre-gold onion
cupola and tiny cross. No cathedral complex, giant Kremlin landmark or multiple
oversized domes. The Russian character comes from varied log/plaster materials
and roof forms rather than changing projection or enlarging the footprint.

### Portuguese settlements: colonial direction

Use ivory/white lime plaster, modest warm-grey stone door/window surrounds,
compact pitched or hipped terracotta roofs and restrained cobalt-blue/teal
shutters, doors or tiny azulejo-like accents. Give facades a regular Portuguese
merchant-house rhythm rather than copying Spanish flat adobe houses. Small
has two modest one-storey cottages; medium has four buildings including a small
two-storey sobrado/merchant house; large has eight compact houses with a slightly
stronger civic/merchant mass. Small arcades or balconies remain inside their
house reserves. No giant baroque church or palace. Grounds stay sparse: dirt and
gravel, then modest unpatterned grey limestone/calcada-like paving; no bright
black-and-white mosaics, geometric carpets or decorative road patterns.

### Swedish settlements: colonial direction

Use warm oxide-red/red-brown and honey-ochre timber or plank houses, pale cream
corner boards and window frames, compact steep charcoal/grey shingle roofs,
small chimneys and restrained grey fieldstone foundations. This is a colourful
Swedish colonial interpretation rather than a literal reconstruction of one
settlement. Timber stays dominant at every size; occasional pale plaster may
appear on larger merchant houses. Small has two modest cottages; medium has
four varied timber/ochre houses; large has eight buildings with a stronger red
communal/market house. Its roof may carry one short plain wooden lantern/bell
cupola with a grey pyramidal cap, never a tall church spire or onion dome.
Grounds remain sparse earth/gravel, modest grey granite paving at larger levels
and only tiny weathered-board accents inside the existing paths. No snow,
continuous boardwalk, dense grass border or painted geometric paving carpet.

### Danish settlements: colonial direction

Use warm red-brown brick and cream/ochre plaster, restrained red-brown half-timber
accents, pale stone window/door surrounds and simple orderly gables. Roofs are
compact warm russet/red tiles with a few dark grey roofs. Keep the profile plainer
than Dutch stepped/shaped gables and more masonry-dominant than the Swedish set.
Small has two modest brick/plaster cottages; medium has four varied dwellings
and merchant/communal houses; large has eight compact houses with a stronger
civic/merchant mass. No landmark tower or ornate palace. Grounds remain sparse
earth/gravel with modest warm-grey cobbles at larger levels and only occasional
muted brick repair stones; no brick carpet or decorative paving patterns.

### Native cultural deviations

Unspecified features inherit the generic native design. Use culture-specific
roof shapes and material treatment without changing the guide's occupied areas.

| Culture  | Changes from generic native settlements                                                                                                                                                                                    |
| -------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Apache   | Low, rounded brush-and-timber shelter forms, warm earth and restrained woven details. Keep a light, open composition even at large size.                                                                                   |
| Sioux    | Conical hide-covered dwelling forms with clear supporting poles and limited painted accents. Translate the guide's masses into compact groups without adding poles outside their silhouette reserves.                      |
| Tupi     | Long, rounded thatched roof forms and dark timber supports. Let the larger communal mass become the main visual anchor.                                                                                                    |
| Arawak   | Broad thatched roofs, light timber structures and small open-sided elements. Emphasise airy spaces and clear roof silhouettes.                                                                                             |
| Cherokee | Timber-and-earth walls with broad thatched roofs. Make the communal building progressively more prominent while retaining distinct domestic masses.                                                                        |
| Iroquois | Elongated bark-covered longhouse forms, curved roof profiles and dark timber framing. Preserve the street corridors when adapting rectangular guide masses.                                                                |
| Inca     | Warm grey or ochre masonry, clear stone plinths, restrained openings and compact thatched roofs. Use more substantial stone construction around a central pyramid in larger settlements.                                   |
| Aztec    | Light plastered masonry, flat or shallow roof forms and small stepped platforms. The principal communal mass may become a compact ceremonial form around a central stepped pyramid, within its guide height and footprint. |

### Aztec settlements: visible ceremonial pyramid

A clearly readable stepped pyramid is mandatory at all three sizes. Small has
one modest stepped sanctuary and one dwelling. Medium has a larger stepped
pyramid with a summit shrine and three domestic buildings. Large has one broad
ceremonial pyramid with two small summit temples, one deep red and one turquoise,
and six domestic buildings. This is a stylised Mexica-inspired game design,
not a literal miniature reconstruction of Tenochtitlan. Use light plaster over
warm grey volcanic masonry, compact flat roofs and restrained red/turquoise trim.
No Egyptian smooth pyramid, jungle ruins or European-looking houses.

The pyramid may replace and reorganise the rear construction boxes: preserve
natural stepped proportions, town interior, road corridors, lower-left mission
reserve and inside-town mast clearance. Its footprint remains inside the walls;
its height makes it recognisable without blocking the surrounding dwellings.
Keep the approved sparse generic grounds and owner-colour flag through family
fallback. Mission houses continue to follow the European missionary's culture.
The single native defence is low plastered stone with modest stepped coping,
exposed dark stone at its foot and two plain open entrances. Avoid a European
bastion ring, tall gate towers or a solid paving carpet.

### Inca settlements: Andean stone and golden thatch

Use warm grey/ochre fitted polygonal stonework, clear stone plinths, compact
trapezoidal dark entrances and steep golden straw/reed-thatched roofs. Keep the
palette rich and legible: warm light roofs against cooler masonry and dark
contact shadows. This is an Andean-inspired game interpretation, not a literal
reconstruction of a particular historical city.

Small has two modest stone-and-thatch dwellings. Medium has a broad two-tier
stone ceremonial platform with a small thatched sanctuary and three domestic
buildings. Large has a broader three-tier platform, a thatched civic/sanctuary
hall above, and six detached dwellings/storehouses. Interpret the earlier
central-pyramid instruction as a low, broad terraced ushnu-like ceremonial mass,
not a tall painted Mesoamerican pyramid or a copy of the Aztec twin temples.
Its low tiers, short broad steps and fitted stone construction remain visible.
Natural roof and terrace proportions outrank individual rear wire boxes.

Reserve the lower-left foreground for the European mission and keep the mast
clear inside the right wall. Grounds remain the approved sparse generic native
surfaces and the regular flag remains owner-coloured through family fallback.
The single optional enclosure is low, subtly battered fitted polygonal stone
with plain coping and two modest open entrances. Avoid European battlements,
large towers, continuous terrace/ground carpets, mountain scenery or decorative
red/turquoise painted friezes. No additional native mission or flag-status files.

### Tupi settlements: rounded palm-thatch longhouses

Use elongated, rounded or barrel-vaulted palm-thatch roofs with curved ends,
dark timber supports and restrained woven reed/palm sidewalls. Roofs form the
main mass and have broad visible surfaces; keep exposed facades low. Warm honey,
ochre and russet thatch contrasts with dark structural wood and shaded entrances.
Use fine deliberate clusters and a little variation between roofs. Avoid stone
plinths, pyramids, European gables/chimneys, conical tipis and oversized props.
This is a Tupi-inspired game interpretation, not one fixed village reconstruction.

Small has two modest rounded dwellings. Medium has a larger communal maloca
and three smaller dwellings. Large has a distinctly elongated communal maloca
as the main visual anchor and six smaller huts. Follow the map's 2:1 axes;
length and occupied area communicate growth rather than extra building height.
Natural rounded roofs take precedence over rectangular wire-box silhouettes.
Keep each roof readable and preserve internal circulation, the lower-left mission
reserve, the inside-town mast and room within the common defence footprint.

The single optional defence uses warm timber stakes with occasional restrained
woven infill, a slightly uneven top and simple readable posts at two open gates.
Keep it low and lighter than a European stockade; no tall fence, towers, massive
earth bank or dense noisy picket pattern. Shared sparse generic-native grounds
and the neutral owner-colour flag remain in use through family fallback.
Mission houses continue to follow the European missionary's culture; no separate
native mission or political flag-status files are required.

### Arawak settlements: broad roofs and open timber structures

Use broad, low palm-thatch roofs, light warm timber posts and restrained low
woven-palm wall sections. Domestic bohio forms are circular or short oval, with
rounded bell/conical thatch profiles and modest dark entrances. The larger
communal caney uses a broad low hipped/oval roof and a small shaded open-sided
veranda on slender timber supports. These are Arawak/Taino-inspired game design
choices, not a reconstruction of every Caribbean settlement. Preserve the high
2:1 map viewpoint and generous roof surfaces.

Small has two modest round dwellings. Medium has a somewhat larger communal
caney and three dwellings. Large has a broader airy caney and six small
house/shelter masses, including one modest open-sided roof structure. Use warm
sand, pale straw, honey and ochre roof variation against darker shaded interiors.
Avoid tall sharp cones, Tupi-style barrel-vault malocas, European gables,
stone plinths, pyramids, oversized props or invented tribal emblems.

Register the generated buildings individually, retaining natural proportions,
clear circulation, the lower-left mission reserve and the inside-town mast.
All floor reserves stay within +/-18 map units, and every size must clear the
nine European mission silhouettes. Exact cultural positions live under
`cultures.arawak.masses_uv` in layout.json. Written architecture takes priority
over rectangular wire-box silhouettes.

The single optional enclosure is low and visually open: thin light timber
posts/bindings with occasional short woven palm panels and see-through gaps.
Keep both entrances simple and open; no heavy stockade, massive gateposts,
towers, bank, dense pickets or masonry. Grounds and the regular owner-colour
flag use generic-native fallback; missions follow the European missionary's
culture. No duplicate grounds, native mission or extra flag-status assets.

### Cherokee settlements: warm earth walls and a communal council house

Use warm reddish/ochre earth-daub walls, restrained dark timber framing and broad
compact dry straw/reed-thatched roofs in golden brown and muted russet. Prefer
modest rounded-corner rectangular or polygonal domestic masses, small dark
entrances and broad visible roofs under the high 2:1 map camera. Walls are more
substantial than the airy Caribbean timber/weave sets. Avoid masonry plinths,
European gables/chimneys, tropical palm fans, tipis, Tupi barrel-vault malocas,
pyramids and invented cultural emblems. This is a Cherokee-inspired game design,
not a claim that one house form represents every place or period.

Small has two modest earth-and-timber dwellings. Medium adds a broader low
communal council house and three dwellings. Large has a distinctly more prominent
rounded/octagonal council house with a broad low faceted thatch roof and six
domestic buildings. A tiny subtle smoke opening may appear in the communal roof;
no tall spike, chimney, tower or monumental conical structure. Growth comes from
occupied area, count and the communal mass while keeping domestic roofs readable.

Register the generated buildings individually, retaining natural proportions,
clear circulation, the lower-left mission reserve and the inside-town mast.
Exact floor positions live under `cultures.cherokee.masses_uv` in layout.json;
all floors stay within +/-18 and every size clears all nine European mission
silhouettes. Written architecture takes priority over wire-box silhouettes.

The single optional defence uses substantial low warm timber posts and modest
bracing, with a narrow low reddish earthen reinforcement directly at the foot.
Keep both entrances open and simple. Do not add a tall European stockade,
towers, a wide earth bank or dirt carpet. Grounds and the regular owner-colour
flag use generic-native fallback; missions follow the European missionary's
culture. No duplicate grounds, native mission or extra flag-status assets.

### Iroquois settlements: curved bark-covered longhouses

Use elongated bark-covered longhouse forms, gently arched roofs, overlapping
warm grey-brown/russet/honey bark panels and restrained dark bent-timber ribs
and lashings. Bark covers both the roof and low sides; entrances are small dark
openings at the ends. Tiny restrained smoke openings may appear along the roof
ridge. Preserve broad visible roof surfaces under the high 2:1 map camera and
clear roof-edge highlights against the surrounding terrain. Avoid muddy grey
masses, golden palm thatch, Tupi malocas, European gables/chimneys, masonry,
conical tipis, earth pyramids and invented cultural emblems. This is a stylised
Haudenosaunee-inspired game design, not a reconstruction of every settlement.

Small has two compact bark dwellings. Medium has a larger communal longhouse
and three shorter lodges. Large has a distinctly elongated communal longhouse
and six domestic lodges of varied length and isometric orientation. Growth is
shown through length, area and count while maintaining separate readable roofs.
Register the two/four/seven generated masses individually with natural aspect
ratios, floor-depth order and explicit floors in `cultures.iroquois.masses_uv`.
Every floor remains within +/-18 and all three groups clear all nine European
mission silhouettes. Written architecture takes priority over guide boxes.

The single optional defence is a low, more closely spaced timber palisade with
clear thicker supports and restrained inner braces. Use slight natural variation
in rounded/pointed timber tops, fine readable spacing and two plain open gates.
No towering European stockade, gate towers, wide bank or earth carpet. Grounds
use generic-native fallback; missions follow the European missionary's culture.
The regular marker uses the carved wooden pole and owner-colour cloth below.

### Apache settlements: low brush-and-timber shelters, open composition

Use low rounded or short-oval brush-and-timber wickiup-inspired shelters: bent
dark branch ribs, irregular dry brush/reed/grass covering, warm ochre/tan/russet
earth at the low wall and small dark arched entrances. Show restrained woven
details and occasional visible framing. Keep silhouettes hand-built and slightly
asymmetric, with fine deliberate texture and clear sunlit edges. Avoid dense
noise, muddy grey masses, heavy adobe/stone buildings, neat tropical palm-shingle
rings, European gables/chimneys, Tupi long malocas and tall pointed Sioux tipis.
This is an Apache-inspired game design, not a reconstruction of every group or
period. Preserve the high 2:1 map camera and broad visible curved roofs.

Small has two modest shelters. Medium has one somewhat broader low gathering
shelter and three smaller dwellings. Large has a broader but still lightweight
oval gathering shelter and six domestic shelters. No monumental communal hall
or extra tall building: show size through count and spread while retaining a
light, open village. Natural brush forms take priority over guide wire boxes.

Register the two/four/seven generated sprites individually at the cultural
floors in `cultures.apache.masses_uv` in layout.json. All floors remain within
+/-18 and every size clears all nine European mission silhouettes. Preserve
gaps, circulation, the lower-left mission area and inside-town mast. The large
principal shelter deliberately occupies less area than the massive communal
buildings of other cultures.

The single optional enclosure is a light irregular brush-and-timber barrier
with modest narrow earth support immediately at its foot. Use short loosely
woven sections, slight changes in height and thin weathered uprights; keep both
entrances simple and open. No tall or dense stockade, masonry, towers, wide bank
or dirt carpet. Grounds and the regular owner-colour flag use generic-native
fallback; missions follow the European missionary's culture. No duplicate grounds,
native mission or extra flag-status assets.

### Sioux settlements: light hide tipis and an attached totem pennant

Use clearly conical hide-covered tipis with warm ivory/buff/tan hide panels,
restrained seams/folds, dark flap entrances and short visible timber supporting
pole ends. Keep the high 2:1 map camera, elliptical ground footprint, broad visible
hide planes and upper-left lighting. A few lower panels may have narrow red-ochre
bands or small muted blue/ochre accents. Do not copy tribal emblems, pictograms,
crosses or hooked-cross motifs. Avoid thatched domes, bark longhouses, masonry,
platforms, monumental halls, giant pole sprays and skyscraper cones. This is a
Sioux-inspired game interpretation rather than a reconstruction of every group.

Small has two modest tipis. Medium has a somewhat larger gathering tipi and
three domestic tipis. Large has a broader but still compact gathering tipi and
six domestic tipis. Growth comes from count, occupied area and modest scale
variation rather than one oversized chief's tent. Pole ends remain inside the
individual silhouettes and the common canvas. Register the two/four/seven
generated masses individually, retaining natural proportions and depth order.
Exact floors live under `cultures.sioux.masses_uv` in layout.json. Every floor
stays within +/-18 and all three groups clear all nine European mission shapes.

The single optional defence is a light sparse timber-and-earth perimeter with
slender posts, a few low rough branch rails and modest narrow earthen support.
Minimal heavy construction, two simple open entrances, no dense stockade,
towers, wide bank or filled dirt carpet. Grounds use generic-native fallback;
mission houses follow the European missionary's culture.

As explicitly requested, Sioux settlements use a pronounced carved wooden game
totem with the owner-colour pennant physically attached. Use one expressive
abstract mask-like head, stepped collars and dark geometric notches; warm honey/
russet wood with bright carved edges and compact shadows. This is an authored
game marker, not a reconstruction of a historical Sioux artefact. Avoid copied
cultural emblems, stacked Pacific Northwest figures, wings or feathers. Keep
base (100,64), top (100,16), 48px height, head up to 6px and narrow 2-3px foot.
Use the approved magenta cloth at its shared horizontal position, its hoist
overlapping the wood with the carving composited in front. No floating gap.
Only the cloth changes owner colour. Validate attachment in both source sizes
and all eight zooms. Sioux use the common flagpole and a central cloth design.

## 4. Walls and fortifications

### Common description

Draw each defence as separate rear and front layers with matching endpoints,
ground anchors and material treatment. Maintain the available interior for the
largest town. Avoid dense repeating pickets, noisy masonry and decorative trim
that becomes unreadable at normal scale.

Every defence has a lower-right opening. The simple European wooden level has
one opening; the other European levels and native enclosure retain two. Use the
approved openings and dimensions. Road-connection details do not impose further
constraints on the wall design, and the lower-left road does not extend outside.

### Generic European

The progression is **wood â†’ stone â†’ fortification**:

- **Wood:** a low, weathered timber palisade, uneven but deliberately constructed.
- **Stone:** a recognisable masonry town wall with readable stone courses and a modest coping. It must not look stronger than the highest level.
- **Fortification:** heavier stone facing, earth-backed defensive mass and a strong parapet. Small angular shoulders are acceptable inside the envelope.

Guide heights are 4, 6 and 7 logical pixels respectively. Materials and thickness must communicate the progression as well as height.

Generic wall guides define placement and clearance, not mandatory cultural
silhouettes. Cultural revisions must preserve the tile limits and largest-town
interior; see the approved Dutch treatment below.

### Generic native

Use one low timber-and-earth enclosure, with simple gate posts and a less regular rhythm than the European palisade. The guide height is 3 logical pixels. Cultural material changes do not introduce additional native defence levels.

### European cultural deviations

| Culture    | Changes from generic European defences                                                                                                                                                                                                                                                                                                                                                                              |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Dutch      | Low level inspired by historical New Amsterdam Wall Street wall: https://www.history101.nyc/wall-street-palisade-1653. Mid-level a compact red-brick-and-earth fortification with towerlike gate houses inspired by the Oostpoort in Delft. The highest level fort is inspired by the Vauban-like shape of Fort Amsterdam at Manhattan (https://en.wikipedia.org/wiki/Fort_Amsterdam) surrounded by a narrow ditch. |
| English    | Rough timber at the first level, grey-brown stone and plain coping above it. Highest level uses solid, practical masonry and earthworks.                                                                                                                                                                                                                                                                            |
| French     | Weathered timber, then pale stone with darker coping. The highest level combines limestone-like facing with compact earthen defensive forms.                                                                                                                                                                                                                                                                        |
| Spanish    | Middle level uses low yellow-beige plastered masonry with small worn patches. Highest level is taller-looking, cleaner and more substantial plastered stonework.                                                                                                                                                                                                                                                    |
| Portuguese | Pale plaster over stone, selective warm exposed masonry and restrained coping. Differentiate the highest level through heavier defensive mass.                                                                                                                                                                                                                                                                      |
| Swedish    | Strong timber character at the first level, then cool grey fieldstone with restrained timber fittings. Keep the highest level compact and functional.                                                                                                                                                                                                                                                               |
| Danish     | Timber at the first level, brick-dominant middle walls and a brick-and-earth fortified upper level. Use simpler profiles than the Dutch treatment.                                                                                                                                                                                                                                                                  |
| Russian    | Rough log palisade, then substantial stonework with visible timber gate construction. The highest level emphasises heavy walls and earth backing.                                                                                                                                                                                                                                                                   |

### Dutch defences: approved treatment

- **Wood:** low, weathered timber palisade.
- **Middle:** low brick curtains with small, simplified Delft/Oostpoort-inspired
  gate turrets (about 12-14 logical pixels). Gates sit flush in each wall's
  diagonal plane, with matching 2:1 perspective and visible roof tops.
- **Highest:** four substantial angular Fort Amsterdam-inspired bastions,
  recessed brick curtains and broad earth parapets; not a recoloured diamond ring.
- **Moat:** a clearly readable muted blue-green water band, about 2-3 logical
  pixels wide, following the OUTSIDE of the bastions and curtains only. No water
  ribbon against inner wall faces: the courtyard stays dry and transparent up
  to the masonry. Keep walls, interior and water within
  their cultural tile envelope; widening water must not shrink the town reserve.
- **Crossings:** two full-height breaks through wall and parapet, lower-left and
  lower-right, with open side gates and short wooden plank bridges. Roads,
  aprons and bridges stay at ground level, never on the wall top. Bridges span
  the entire moat. Geometry is recorded in `layout.json -> cultures.dutch.defences`.

### Spanish defences: approved direction

- **Wood:** inherit the low weathered generic European palisade.
- **Middle:** low yellow-beige plastered masonry/adobe, worn coping, chipped
  patches and occasional small holes; simple flush ground-level gates.
- **Highest:** higher, cleaner, thicker plastered stonework with restrained
  corner strengthening. No Dutch gate towers, star-bastion silhouette or moat.
- Both masonry levels keep the largest town interior open. Their two gate
  facades follow their own 2:1 diagonal wall planes; roads cross at ground level.

### French defence direction

- **Wood:** inherit the low weathered generic European palisade.
- **Middle:** pale warm limestone/stone courses with darker grey coping,
  modest thickness and simple open gates flush in their diagonal wall planes.
- **Highest:** heavier limestone facing, compact earth-backed parapets and
  restrained angular/chamfered defensive shoulders. Keep the largest-town
  interior clear; no oversized towers, moat or Dutch brick-star-fort copy.
- Both masonry levels keep their two road passages at ground level. Preserve
  cultural stone silhouettes instead of cutting them to generic wireframe rings.

### English defences: period-inspired direction

- **Wood:** low rough oak/log palisade with irregular cut tops, visible timber
  bracing and restrained clipped corner shoulders; an early English Atlantic
  settler-fort character. One plain open lower-right entrance.
- **Middle:** a practical grey-brown fieldstone redoubt with battered footing,
  plain coping and squat angular corner shoulders. Low open gateways follow
  each curtain's diagonal plane. No elaborate medieval towers or battlements.
- **Highest:** a compact colonial artillery fort with four low angular bastions,
  recessed curtains, battered grey-brown stone revetments and substantial
  earth-backed parapets. Use English Atlantic redoubts such as Fort William
  Henry as design inspiration rather than attempting an exact reconstruction.
  Small dark embrasure slots may be part of the parapet; no separate gun layer.
- The middle and highest levels have open lower-left and lower-right passages
  through the entire defensive mass at ground level. No path crossing a wall
  top. The highest fort is stronger through thickness, earth and bastion shape,
  rather than extra height or decorative gatehouses. No moat is required.
- Cultural fort silhouettes may depart from guide rings, provided the common
  largest-town interior, map projection and tile boundary remain clear. Record
  the broader safety envelopes under `layout.json -> cultures.english`.

### Russian defences: creative colonial direction

- **Wood:** a low rough log ostrog with stout irregular stakes, horizontal
  bracing and a few small capped corner platforms. One plain open lower-right
  timber gate; no tall forest of stakes or towers hiding the small settlement.
- **Middle:** cool pale grey/cream fieldstone with restrained timber fittings,
  simple low corner strengthening and two modest open timber gate structures
  under small steep green/grey tent caps. Gate faces follow their own wall axes.
- **Highest:** heavy red-brown brick on pale grey/white stone plinths, restrained
  stone arch bands, broad low angular corner works and earth-backed parapets.
  The two sturdy gatehouses have modest dark-green timber tent caps. Freely use
  Russian defensive forms without reproducing a famous Kremlin or importing
  the Dutch fortress silhouette. Strength comes from mass and corner works.
- All gateways remain open at ground level. Preserve the largest-town interior
  and the corrected inside-town flag anchor. No moat or extra ground variants.
  Culture-specific safety envelopes are recorded under `cultures.russian`.

### Portuguese defences: colonial direction

- **Wood:** low weathered timber palisade, plain gate leaves and only small pale
  stone footings beneath the lower-right gate posts. This still reads as wood.
- **Middle:** low pale ivory/warm-grey plaster over stone, selective exposed
  masonry at base and worn corners, restrained grey coping and two modest open
  stone-arched gateways. Keep it lighter and lower than the highest defence.
- **Highest:** Mazagan/El Jadida-inspired Atlantic artillery fortress, with four
  broad low angular bastions, inclined pale stone revetments, limewashed upper
  curtains, exposed buff-grey plinth/corner masonry and earth-backed parapets.
  Tiny squat round stone lookout nubs may distinguish its shoulders. No grand
  gate palace, Dutch brick-star-fort copy, Russian roofed gates or moat.
- Preserve the eight-house interior and two true ground-level gate openings.
  Broad cultural envelopes live under `cultures.portuguese`; front/rear split
  and mast occlusion use the corrected shared depth rules.

### Swedish defences: colonial direction

- **Wood:** a low sturdy timber-and-earth skans with stout weathered stakes,
  horizontal log bracing and a simple lower-right open timber entrance. A few
  red-brown gate-post accents may distinguish the fittings; keep it mostly wood.
- **Middle:** low cool-grey rough granite/fieldstone with restrained darker
  coping, plain stone piers and modest red-brown timber gateway fittings. No
  white plaster coating, red brick curtains, large towers or ornate gatehouses.
- **Highest:** heavier battered granite revetments, thick olive-brown earth
  parapets, recessed curtains and four low angular corner platforms. A pair of
  squat red-timber blockhouse/lookout accents with dark roofs may mark rear or
  side corners. No medieval castle silhouette or oversized towers.
- Stone levels keep both lower-left and lower-right ground-level entrances
  open through the facing and earth mass. The eight-house interior and corrected
  flag anchor stay clear; no moat or additional ground variants. Cultural safety
  envelopes live under `cultures.swedish` and use the shared depth mask.

### Danish defences: colonial direction

- **Wood:** low weathered timber palisade with a simple lower-right open entrance
  and only small red-brick footings under its wooden gate posts.
- **Middle:** low red-brown brick curtains on a pale grey stone plinth, restrained
  grey coping and two plain open arched gateways with modest cream/ochre trim.
  No Delft towers, stepped gables, giant bastions or elaborate heraldic portals.
- **Highest:** heavier battered brick revetments, thick olive-brown earth
  parapets, recessed curtains and four broad low angular corner works. Pale
  stone plinths and restrained ochre/cream gate/corner accents give contrast;
  small practical firing slits may mark the squat faces. Keep the silhouette
  sober and lower than a medieval castle, without roofed towers or blockhouses.
- Both masonry levels keep their lower-left and lower-right ground-level gate
  throats open through all masonry and earth mass. Preserve the eight-house
  interior, shared near-coping depth split and inside-town mast anchor. No moat
  or additional ground variants. Envelopes live under `cultures.danish`.

### Native cultural deviations

| Culture | Changes from the generic native enclosure |
| --- | --- |
| Apache | A lighter, irregular brush-and-timber barrier with modest earth support. |
| Sioux | A light timber-and-earth perimeter with minimal heavy construction. |
| Tupi | Warm timber stakes and occasional woven infill, with readable gate posts. |
| Arawak | Light timber or woven sections; keep the enclosure visually open and low. |
| Cherokee | More substantial timber posts with restrained earthen reinforcement. |
| Iroquois | A more closely spaced timber palisade with clear structural supports. |
| Inca | Replace most timber with low, fitted-looking stonework in warm grey tones. |
| Aztec | Replace most timber with low plastered masonry, stepped accents and restrained exposed stone. |

## 5. Mission house

### Common description

The mission house is one optional, separate layer inside the native settlement.

Its reserve is `u=-17..-8, v=9..18`. Keep it integrated into the village, readable and clear of the roads. Use a simple cross and one compact architectural mass; do not add a detached church complex or an oversized religious emblem.

### Generic European mission

Use a small light-plastered house, a warm roof, dark entrance and simple wooden cross. Its brightness distinguishes its function without overpowering the village. The missionary's European culture determines architectural deviations. The village owner's culture does not select or modify the mission-house image.

### Use in native settlements

Use the European mission-house layer in its reserved position inside the native settlement. Its common scale, lighting and ground contact must make it feel integrated. Do not create native mission variants or host-specific overlays.

### European cultural deviations

| Culture | Changes from the generic mission house |
| --- | --- |
| Dutch | Small brick plinth or brick wall accents, simple gable and dark roof. |
| English | Plain timber framing or light plaster, a compact pitched roof and small brick chimney. |
| French | Pale stone or plaster and a dark, slightly steeper roof. |
| Spanish | Warm light plaster, terracotta roof and a simple shaded doorway. |
| Portuguese | Light plaster, terracotta roof and a very small blue or stone doorway accent. |
| Swedish | Timber walls, pale trim and restrained warm red or ochre accents. |
| Danish | Modest brick or half-timber accents with a simple warm roof. |
| Russian | Log or timber wall treatment and a steeper dark roof; keep the approved simple cross readable. |

### Native cultural deviations

None. Apache, Sioux, Tupi, Arawak, Cherokee, Iroquois, Inca and Aztec settlements
all use the mission style belonging to the European missionary's owner, falling
back to the generic European mission house. No native mission files are required.
Missionary-owner selection is implemented in the compositor as described in
`structure.md`. Culture-specific mission art is used when available; otherwise
the generic European mission house is selected.

## 6. Flags and mast

### Shared runtime cloth

All flag designs live in `graphics/nation/flags`. Do not paint or export a
national flag into a settlement or ship sprite. `MiniFlagImages` prepares shared
miniatures from those flat designs at startup and after effective game/mod
resource changes. A rectangular grayscale relief mask adds light and shadow
only: no UV displacement, perspective, skew, waving outline or symbol distortion.
Preserve the design's proportions and alpha. Keep the existing large decorative
waving flags separate from these small map flags.

The settlement cloth occupies a 12 x 8 logical-pixel bounding box, hoist at
`(101,17)`, flying to the right. Ships retain their own placement bounds. Cache
masters and standard sizes before use; cache any additional zoom sizes on demand.
Never regenerate heraldry in a paint loop.

### Mast and cultural totem

The mast is a separate, flag-free `flagpole.png` / `flagpole.size9.png` layer.
Retain base `(100,64)` and top `(100,16)`, 48 logical pixels high, inside the wall.
A culture may supply its own mast or totem through
`image.settlement.<culture>.flagpole`. That overrides the wood only; the attached
flag always comes from the central flag library. The front wall is painted last
and hides the mast foot. Keep the hoist attached with no transparent gap.

The Iroquois layer points to `iroquois/totem.png` and its detail version. Its
placement starts the cloth at x=102 so it attaches to the wider carved pole.
Other native and European cultures inherit the simple generic wooden mast unless
they provide their own override. Do not duplicate flags to create cultural masts.

### Political designs

Normal players request `image.country.flag.<culture>`, royalist/intervention
players `<culture>REF`, and rebel/independent players `<culture>Indep`.
Privateers use `image.country.flag.pirate`. Architecture does not change with
political status. The central files and this source table remain authoritative:

| Culture / source country | Regular | Royalist / intervention | Independent |
| --- | --- | --- | --- |
| Dutch / `netherlands` | orange-white-blue tricolour | gold Dutch lion with sword and arrows on red | black beaver on gold |
| English / `england` | Saint George red cross on white | quartered France Modern and England | thirteen-star American flag |
| French / `france` | three gold fleurs-de-lis on white | three gold fleurs-de-lis on blue | three green maple leaves on white |
| Spanish / `spain` | red Cross of Burgundy on white | quartered Castile and Leon | gold-blue-red Miranda tricolour |
| Portuguese / `portugal` | crowned Portuguese arms on white | quartered gold castles and Portuguese blue shields on red and white | gold armillary sphere on blue |
| Russian / `russia` | white-blue-red tricolour | Saint George slaying the dragon on red | white-blue-white bands with white crosses on blue |
| Swedish / `sweden` | gold Nordic cross on blue | quartered Swedish crowns and lions with white diagonal waves | blue saltire and two blue stars on gold |
| Danish / `denmark` | white Nordic cross on red | three blue lions and red hearts on gold | blue bear on white |

Native cultures currently have plain cloth source files in their existing nation
colors. Replace those files with specific designs later; they are flags, not the
old crossed-arrow UI icon. Additional experimental designs are registered under
separate keys and shown in the debug library, but not selected for normal owners.
An unmarked `default.png` is used for ownerless previews or unknown cultures.

No `pennant_regular`, `pennant_royalist`, `pennant_independent`, reserved magenta
tint ramp or per-nation miniature export remains in the production contract.

## 7. Final review

Review every asset first at normal playing scale on a busy map, then at detail
resolution. Check the following before replacing the guides:

- Small, medium and large are immediately distinguishable in both families.
- Cultural differences read through architecture and materials without breaking
  the common scale, projection, street layout or occupied areas.
- Every building fits inside every appropriate defence level, including the
  largest town and the native mission house.
- Rear and front wall layers join exactly, with no gaps, double edges or opaque
  interior. Defence strength progresses clearly from wood to stone to fortification.
- Only the three approved grounds exist. The right road exits beyond the wall
  footprint; the left arm stops inside it. Large internal streets clear both
  building plans and remain inside the interior footprint.
- Ground, shadows and props do not spill into neighbouring terrain or water.
  Vertical flag overhang is intentional and is not clipped to the ground diamond.
- Mission houses remain integrated, identifiable and clear of roads.
- Every flag uses the approved mast, rightward cloth and attachment points.
  Cloth and mast cover no buildings. All three European political variants fit identically.
- Both resolutions align exactly. Fractional zoom produces no drifting layers,
  seams, halos or unexpected transparent backgrounds.

Use the real FreeCol settlement compositor and map painter for the final proof,
not only an image-editor montage. Update the working construction references and
the actual map-renderer sheet when the layout changes. Record necessary changes
to anchors, footprint or height in the construction metadata; adapt the guides
to the style-led design rather than overriding the style to preserve a drawing.
