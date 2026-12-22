# SVG splits

Splits partition independent definitions; divisions only partition tinctures within one definition.

- Source viewport: 500 x 500. `plain`, `per_pale`, `per_fess`, `quartered` use central source axes x=250, y=250.
- Register `image.heraldry.split.ID=graphics/heraldry/splits/ID.svg|N`. Field slots use red, green, blue, yellow, cyan in order (maximum five).
- Use the same transform as divisions/ordinaries: full flag rectangle or `shield_shape_mask.svg`. The shape is a reference, not a clip.
- Shield split axes consequently become x=250 and y=225. Nominal quarter fields are 225 x 225; actual lower fields continue to the shield tip.
- Authored overflow reaches y=650. It remains visible until final clipping on the actual field and shield contour. The source geometry inside (0,0)-(500,500) is unchanged.

See [splits-reference.png](splits-reference.png) and [../shield_layout_reference.md](../shield_layout_reference.md).
