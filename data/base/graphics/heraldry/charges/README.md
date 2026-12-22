# SVG charges

- Register `image.heraldry.charge.ID=graphics/heraldry/charges/ID.svg|N` in `data/base/heraldry.properties`.
- N declares the number of recolourable masks (0-5). Use consecutive slots: #ff0000, #00ff00, #0000ff, #ffff00, #00ffff. Zero means fixed artwork without mask controls.
- Black and other non-mask colours remain fixed. `none` makes the selected mask transparent.
- The editor shows only declared mask fields and removes excess stored masks when changing resources. Ordinary layers have their own equivalent declarations.
- Legacy mod charge registrations without a count retain three mask slots.
- Charge scaling, visible-silhouette fitting, transformations and arrangements are unchanged.
