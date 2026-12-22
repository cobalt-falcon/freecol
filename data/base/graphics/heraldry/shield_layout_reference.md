# Uniform shield geometry

The SVG resources define two separate planes on a 500 x 500 canvas:

- `shield_mask.svg`: actual contour, bounds (25,0)-(475,500). Used for final clipping and charge fitting.
- `shield_shape_mask.svg`: nominal square, bounds (25,0)-(475,450). Used for divisions, splits, ordinaries, charge anchors and arrangements. This is a transform reference, never a clipping mask.

All 500 x 500 geometric SVGs use the same field transform. On the full shield, x'=25+0.9*x and y'=0.9*y. On a 750 x 500 flag, x'=1.5*x and y'=y. A source centre of (250,250) therefore reaches (250,225) on the shield and (375,250) on the flag. There are no independent 45% or 90% corrections in Java.

## Independent split fields

Splits use their own SVG resources, with central source axes x=250 and y=250. Their transformed shield axes are x=250 and y=225. Divisions use the same transform but only partition tinctures; they do not partition charges.

The nominal quarters are 225 x 225, centred at (137.5,112.5), (362.5,112.5), (137.5,337.5), (362.5,337.5). Local divisions and ordinaries map directly into these squares. Actual lower split fields continue to the shield tip.

## Authored overflow

Geometry outside the SVG viewport is retained until actual split/shield clipping. To reach y=500, a full-field source must reach y=555.556; a lower-quarter source must reach y=611.112. Relevant backgrounds and continuous vertical ordinaries extend to at least 650. Original geometry within the source canvas is unchanged. Explicit SVG clip paths remain effective.

Intentionally finite/free-positioned ordinaries, such as `full` used for a scaled canton, retain their authored extent and explicit transforms. The renderer does not extrapolate, repeat or stretch geometry to fill missing artwork.

## Figurative charges and presentation

The existing cached silhouette fit is unchanged. Visible alpha bounds determine centring; the fixed anchor and actual split/shield contour determine the proportional fit. Outer clipping remains limited to 2% alpha area and 0.016 times shield height. Explicit scale, width/height, rotation, mirror and arrangements remain declarative. There are no warps, automatic stretches, lower-quarter shifts or fixed shrink factors.

The 500 x 500 `shield_frame.svg` follows the contour and is rendered at the requested output resolution in an isolated transparent layer before compositing. No PNG frame asset is used. The 800 x 800 glow retains the central (150,150)-(650,650) reference and its original colour, opacity and blur. Presentation and UI positioning are unchanged.

See `shield_layout_reference.png` for the current grid and checker charges. `.codex/reports/heraldry-geometry/comparison.png` compares the previous and current implementation. Other older images are historical examples, not the current specification.
