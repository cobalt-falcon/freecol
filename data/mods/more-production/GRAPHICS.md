# Pictures for More Production

All eight images below are installed and mapped in `resources.properties`. The table records the original art brief.

All paths are under `data/mods/more-production/`. PNG with a transparent background.
Make the large one; the small one is the same picture scaled down.

## Style, for every prompt

- Buildings: "isometric pixel-art colonial building on an irregular patch of trodden earth with
  cobbles and tufts of grass, seen from the front left at the same angle as the reference, light
  from the upper left, crisp dark outline, transparent background, no text, no people".
  Reference: `data/base/graphics/buildings/tobacconists_shop.size640.png`.
- Goods: "single game icon, painted, dark outline, centred, transparent background, no text,
  readable at 32 pixels". Reference: `data/base/graphics/goods/rum.size128.png`.
- People: "full-length standing figure around 1600, painted, slightly turned to the left, whole
  body in view, transparent background". Reference:
  `data/base/graphics/units/artisan/masterFurTrader.size9.png`.

## Needed

| # | What | File | Size | Prompt |
|---|---|---|---|---|
| 1 | Tavern (now a patchwork of other pictures) | `graphics/buildings/tavern.size640.png`, `tavern.png` | 640x480, 160x120 | Two-storey half-timbered tavern, red tile roof, stone chimney, hanging sign with a beer mug (no letters), open porch with a table, benches, mugs and stacked barrels, warm light in the windows |

## Would be better

The game works without these; it now shows the picture of the base game.

| # | What | File | Size | Prompt |
|---|---|---|---|---|
| 2 | Tailor's house (now a log cabin with pelts) | `graphics/buildings/tailors_house.size640.png`, `tailors_house.png` | 640x480, 160x120 | Small half-timbered tailor's house, open workshop with a cutting table, shears, one pelt and two rolls of cloth, a finished coat on a stand |
| 3 | Tailor's shop | `graphics/buildings/tailors_shop.size640.png`, `tailors_shop.png` | 640x480, 160x120 | The same house, larger: two storeys and a side wing, racks with coats, shelves with rolls of cloth, bales of pelts |
| 4 | Clothing factory | `graphics/buildings/clothing_factory.size640.png`, `clothing_factory.png` | 640x480, 160x120 | Long two-storey workshop with a row of large windows and two chimneys, loading door, crates of folded clothing, bales of cloth and pelts |
| 5 | Master Tailor (now in a fur coat, with shears) | `graphics/units/artisan/masterTailor.size9.png`, `masterTailor.png` | 160x288, 40x72 | Tailor in waistcoat and shirt sleeves, measuring tape round the neck, shears in the right hand, folded cloth over the left arm |
| 6 | Clothing (now a fur coat) | `graphics/goods/clothing.size128.png`, `.size64.png`, `clothing.png` | 128x128, 64x64, 32x32 | Dark blue wool coat with a fur collar and brass buttons, on a small pile of folded clothes |

## Only if you want to see the difference in the building

Both are stored and sold as the ordinary goods, so this shows only on the building that makes them,
in the work menu and in the production chains.

| # | What | File | Size | Prompt |
|---|---|---|---|---|
| 7 | Clothing of cloth | `graphics/goods/cloth_clothing.size128.png`, `.size64.png`, `cloth_clothing.png` | 128, 64, 32 | Dark blue wool coat without fur, on a roll of blue cloth |
| 8 | Drink of grain | `graphics/goods/grain_drink.size128.png`, `.size64.png`, `grain_drink.png` | 128, 64, 32 | Stoneware jug and a small barrel with a few ears of wheat |

## Not needed

- Drink: the bottle with barrel of the base game fits. The same goes for the three distilleries.
- Tavern keeper: the Elder Statesman works there.
- Stone, stonework, Expert Stonecutter, Master Mason, stonemason's house and the title picture are done.

A picture that replaces the provisional tavern only has to be put in place. The others each need
one line in `resources.properties`, for example
`image.buildingicon.model.building.furTraderHouse=graphics/buildings/tailors_house.png`.
