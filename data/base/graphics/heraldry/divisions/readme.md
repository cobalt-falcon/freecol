# SVG divisions

- Nominal source canvas: (0,0)-(500,500). Authored overflow extends outside it; relevant fields reach y=650 so lower quarters reach the shield tip. Keep the viewport 500 x 500.
- Slots: #ff0000, #00ff00, #0000ff, #ffff00, #00ffff. Black stays black; tincture `none` is transparent.
- Register `image.heraldry.division.ID=graphics/heraldry/divisions/ID.svg|N`, with exactly 1-5 tinctures. Plain uses one.
- Shared geometric mapping: full 750 x 500 flag, or the nominal shield shape (25,0)-(475,450). Subdefinitions use their local nominal field. No warp.
- The shape reference does not clip. Overflow reaches the actual split field and `shield_mask.svg`, including below y=450. Explicit internal SVG clips remain active.
- Divisions colour one definition; `splits/` partitions independent definitions. Both use the same base transform.

See [divisions-reference.png](divisions-reference.png) and [../shield_layout_reference.md](../shield_layout_reference.md).
