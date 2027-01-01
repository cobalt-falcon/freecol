# More Production

More ways to make the same goods. Nothing here costs lumber, which is scarce.

| Goods | First way | Second way |
|---|---|---|
| Hammers | lumber, carpenter | stone, mason |
| Clothing (was: coats) | furs, tailor | cotton, weaver, cloth, tailor |
| Drink (was: rum) | sugar, distiller | grain, distiller |
| Liberty bells | town hall, no goods | tavern: 2 drink into 6 bells |

- **Stone:** hills and mountains 4, desert and tundra 2, other open land and wetlands 1.
  A river adds 2 (clay), a road 1. Hills and mountains have no river bonus. Every colony
  starts with a stonemason's house. Expert Stonecutter and Master Mason can be recruited,
  bought in Europe and taught at school.
- **Clothing** starts at 14 gold in Europe, not 10, so that making it of cloth pays.
- **Grain drink** only uses food that is left over, after the people have eaten and the
  horses have had their share. So nobody starves for it, but the colony grows more slowly.
- **One building, one recipe:** all who work in a distillery or at the tailor's use the
  same raw material. Changing one colonist (right-click) changes them all.
- **Tavern:** 52 hammers, population 3, three workplaces. The Elder Statesman makes double
  there too, and uses double.
- **Natives** use three times as much drink, so they ask for it first and soon want more. Drink also makes
  their settlements grow, as in the base game.

## How it is made

`clothing`, `spirits` and `stonework` are goods types of their own that are `stored-as`
coats, rum and hammers, the way grain and fish are stored as food. The identifiers
`coats`, `rum` and `furTraderHouse` are those of the base game; only the names differ.

This mod replaces Stone. Games saved with Stone still load and keep their own rules: the
new recipes need a new game.

The tavern, tailor buildings, master tailor and recipe icons have custom artwork. See GRAPHICS.md for filenames and sizes.
