# SVG ordinaries

Ordinaries are geometric layers over a divided field; multiple layers may be combined.

- Nominal SVG viewport: 500 x 500. Authored overflow is retained; continuous vertical elements reach y=650 for lower-quarter use. Intentionally finite/free-positioned elements keep their extent.
- Register `image.heraldry.ordinary.ID=graphics/heraldry/ordinaries/ID.svg|N`, N=1-5.
- Slots: #ff0000, #00ff00, #0000ff, #ffff00, #00ffff. Black stays black; `none` is transparent. Only declared masks are shown and saved.
- Same mapping as divisions and splits: full 750 x 500 flag, or the shield shape (25,0)-(475,450); subdefinitions use their local nominal field.
- The nominal shape never clips. Authored overflow is clipped only by actual split/shield contours and explicit SVG clips. No warp or automatic silhouette fitting.
- Explicit scale, position, width/height, rotation, mirror and arrangements use the original nominal canvas, excluding overflow from size/anchor calculations.

See [ordinaries-reference.png](ordinaries-reference.png) and [../shield_layout_reference.md](../shield_layout_reference.md).
