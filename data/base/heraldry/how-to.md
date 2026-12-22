# Heraldic data contract

A definition is a reusable design independent of players and attributions. The
same definition renders as both flag and coat of arms. Definitions have no
national-colour preview, output-purpose selector or separate background tincture.
The game supplies a plain underlay in the player colour; the Definitions editor
keeps transparent design areas transparent.

## Divisions

Register each division in `data/base/heraldry.properties` (or a mod resource file):

```properties
image.heraldry.division.per_bend=graphics/heraldry/divisions/per_bend.svg|2
image.heraldry.division.tricolor_horizontal=graphics/heraldry/divisions/tricolor_horizontal.svg|3
```

The integer declares the exact tincture count, 1 through 5. Plain takes one.
There is no repeat-axis setting: the SVG defines all polygons and repetitions.
Keep the SVG page 500x500 units. Slots are red `ff0000`, green `00ff00`, blue
`0000ff`, yellow `ffff00`, cyan `00ffff`, in that order. Black stays black.
Recolouring happens before rasterization. Tinctures may be `none` or a registered
heraldic colour.

```properties
example.division=tricolor_horizontal
example.colors=gules,none,azure
```

The editor shows exactly the declared number of colour fields. Decreasing the
count truncates the stored list; increasing it appends `none`. Removed colours
are not retained. The obsolete `.base` property is rejected.

### Geometry

Divisions are never warped or manipulated as artwork. The source page maps to:

- Flag: scale X by 1.5, Y by 1; clip to `graphics/heraldry/flag_mask.svg` (750x500).
- Shield: scale X by 0.8, Y by 0.9, translate X by 50; clip to
  `graphics/heraldry/shield_mask.svg` (500x500). Nominal target: (50,0)-(450,450).

Authored paths outside 0-500 keep that same transform, continuing beyond the
nominal rectangle until the silhouette clips them. There is no artificial
overscan or outer SVG-page clip. Nested clipping paths still apply. Without
lower overflow a design can leave a transparent area towards the shield tip.
The game underlay is visible there.

Each mask's `path` with `id="field"` owns the silhouette used by rendering and
guides. There is no duplicate contour in Java. Mask viewport sizes are fixed.

## Ordinaries and charges

Divisions, Ordinaries and Charges each have their own bordered, collapsible
section. Opening or closing a section changes only the layout. Ordinary and
charge settings have independent selections and controls inside their own box.
Existing `charge.N` data and artwork
positioning remain. The resource selects the category: `image.heraldry.ordinary.ID`
or `image.heraldry.charge.ID`. Ordinaries use the same straight mapping as divisions; only artwork charges retain their existing warp.
This revision does not redesign their positioning.

Layer properties: resource, x, y, scale, width, height, rotation, mask1-3,
arrangement, spacingX, spacingY, mirror, stagger. Ordinaries declare 1-5 paint slots with SVG-path|N in heraldry.properties. Artwork uses RGB paint slots
and fixed outlines. Flag artwork retains its aspect ratio and 5% edge margin.

## Attributions and saves

Attributions select definitions as plain, perPale, perFess or quartered; quarter
order is top-left, top-right, bottom-left, bottom-right. Creating a design assigns
it to nobody. Nation defaults live in rules/nations/*.properties.

Rules/mod layers replace each overridden definition or attribution as a whole.
Catalog fingerprints include colour counts, mask and division SVG bytes,
definitions, tinctures and artwork. Generated pixels use the shared ImageCache;
game saves store identity references rather than generated pixels.

Actual sizes is centred below the complete editor. Undo/Redo, atomic saves,
reload and external-edit detection cover the same document. A division and its
changed colour list are edited together.
