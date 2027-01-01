# Resource declarations

Every `.properties` file directly inside `data/base` is a general resource declaration file. Names are free: `blablabla.properties`, `terrain.properties` or `resources_ui.properties` all work. Each file uses the usual FreeCol resource keys and values. Files in subdirectories are not automatically merged as resource declarations: for example `heraldry/definitions.properties` has its own declarative catalog format.

Texts are not resource declarations: they live in the `strings/` folder
(`FreeColMessages*.properties`). `savegame.properties` is not one either.

## One layout for the base game, rules sets and mods

`data/base` is the base scenario. Every mod in `data/mods/<id>/` uses the same
layout and overrides or extends the base game while it is active:

| Folder or file | Contents |
|---|---|
| `strings/FreeColMessages[_lang].properties` | texts (a mod's replace or add keys) |
| `maps/*.fsm` | maps; a mod's maps are only offered while the mod is active |
| `rules/<type>/*.xml`, `rules/nations/*.properties` | rules per type and nation settings |
| `heraldry/` | heraldic definitions and attributions |
| `graphics/`, `sound/`, `*.properties` at the top | resources |
| `specification.xml` | top-level rules changes (optional) |
| `previews/*.png` | images shown in the Mods panel (mods only; name order) |

The rules sets (classic, freecol, testing) are in `data/base/rulesets/<id>/`, with
the same layout.  A mod changes part of an existing rules type with
`preserve="true"`: the given attributes are applied, the rest of the type is kept.

## Installing and activating mods (alpha2)

All mod packs live in `data/mods/`, as folders or ZIP/FMD files with `mod.xml`.
There is no second user-mod directory. A descriptor can declare `id`, `version`,
`name` and `description`; use a unique stable ID and bump the version for incompatible
changes. Example: `<mod id="pirates" version="0.1.0" name="Pirates"/>`.
Add `standalone_overhaul="true"` to a mod that rebuilds the whole game, such as Africa and
North America: only one of those can be active, ticking one in the Mods panel unticks another.

Use the Mods button at the bottom left of the title background. Click a mod to see its
preview images and description (`mod.<id>.name`/`description` in the mod's own `strings/`,
else `mod.xml`). Check the desired
mods and press OK to validate, save and apply the selection without restarting.
Cancel, Escape and closing discard the draft. The preference-dialog mod list is hidden.
The selected gameplay rules are included when the new-game wizard builds its specification.

Saves and game specifications record the exact mod IDs, versions and load order in
`modManifest`. A save temporarily activates that selection; it does not overwrite the
menu preference. Missing packs or different versions block loading with an error.
Saved gameplay rules are not reapplied. Returning to the title/new-game screen restores
the menu selection. Old saves without a manifest require no mods.

The bundled `data/mods/pirates` is a playable development skeleton with placeholder art.
`data/mods/more-production` (it replaced Stone) gives more ways to make the same goods. Goods made
in another way are a type of their own that is `stored-as` the usual one: stonework counts as
hammers, clothing of cloth as coats, grain drink as rum. A building may have several `<production>`
elements; all who work in it use the same one. A `consumeOnlySurplusProduction` modifier with a
scope on a goods type keeps a building from using the store of just those goods.
`data/mods/africa` replaces the American native roster and adds African terrain
bonuses and trade themes for use with an Africa map; it also works with Pirates.
See each pack's README.txt. No previous FreeCol mod packs are converted.

## Current organization

- `resources.properties`: general game/UI/art/audio/font resources.
- `resources_heraldry.properties`: heraldic charges and tinctures, national seals, cloth/relief presentation, ship pennants and settlement flag placement.
- `resources_nations.properties`: bright player/map colour choices, independent of heraldic tinctures.
- `localization/<locale>.properties`: language-specific resource overrides, currently mostly font assignments.
- `graphics/nation`: monarch, mercenary and founding-father portraits (formerly `graphics/characters`).
- `rules/nations/<nation>.properties`: everything about one nation, see below. Its anthem, intro music and monarch portrait are declared there, not in `resources.properties`.

Moving a key from one general file to another or renaming a general file needs no Java change. Keep keys unique across general files when possible. Aliases such as `resource:color.heraldry.or` can refer to keys in another file; all declarations are merged before aliases are resolved.

## Load order and languages

1. `resources.properties`, if present.
2. All other general root `.properties` files in alphabetical order.
3. Applicable language overrides, from general to specific. The last definition of a duplicate key wins.

For example, `localization/ar.properties` applies to Arabic and `localization/ar_EG.properties` overrides it for Egypt. Other languages' files are never loaded. Script forms such as `zh-hant.properties` and a more specific `zh_Hant_TW.properties` are supported, as are variants such as `be-tarask.properties`. Use underscores with normal locale casing, or lowercase hyphenated identifiers.

For compatibility with existing mods, root files named `resources_<recognized language>.properties` remain language-specific rather than general. The game's own language files have all moved to `localization`, so they no longer clutter the root. A name such as `resources_ui.properties` is general because `ui` is not a recognized language identifier.

Declarations are read as UTF-8. Java properties escapes and continued lines are supported. The same rules apply to directory data packs and packaged ZIP/FMD mods. Base, rules, mods and save-resource layer precedence is unchanged; ordering described above applies inside each layer.

After editing or moving resources, use Debug > Resources > Reload resources or restart the updated game. This format requires the resource-chunk loader introduced with this reorganization; older JARs read only the old resources file family.

# Nation settings

## Starting sovereignty and survival

The optional rules keys `independentAtStart`, `survivesWithoutMapUnits`,
`alwaysAtWar` and `alwaysAllowedToTrade` each default to `false` when absent from
a nation definition. They are separate:

- `independentAtStart = true`: a playable European state starts independent,
  without a mother country, monarch or colonial immigration. Its starting
  independence does not count as winning an independence war. Standard foreign
  trade and local population growth remain available. Independent players have a
  paid World Market using the Europe screen, docks and normal ocean voyage.
  Homeland/REF nations retain
  their royal role and harbour for expedition logistics.
- `survivesWithoutMapUnits = true`: absence of units and settlements does not
  automatically eliminate the state. This also works for a colonial or native
  state without making it independent. It does not revive an explicitly dead state
  or prevent a military expedition from surrendering.
- `alwaysAtWar = true`: an outlaw nation. It is at war with every European nation
  from the moment they meet (not with homelands and their expeditionary forces),
  and no treaty, monarch or tension changes that. With natives it makes peace or
  war like any other nation. Others do not let this war decide their policy.
- `alwaysAllowedToTrade = true`: ships and wagon trains trade with foreign colonies
  in war as well, both ways and without a trade agreement. An AI also sends ships
  to sell its goods, and to buy what it is short of.

The first two flags are true for the eight homeland/REF definitions in the base
game, and all four for the Pirate Republic in its mod. XML uses `independent-at-start`,
`survives-without-map-units`, `always-at-war` and `always-allowed-to-trade`; saves
and network specifications retain the flags.

## Treasury and intrinsic nation features

- `startingGold`: a nonnegative national starting treasury grant, default 0. It is
  added to the existing difficulty starting-money bonus when a new European player
  is randomized. All 29 base nation files expose it as 0; pirates use 8000. Loading
  a save never grants it again. Royal players receive the national grant at creation;
  natives retain their existing settlement economy when the grant is zero.
- `plunderColonies`: how often, in percent, an AI player of this nation plunders a
  colony that has no defenders left, instead of taking it over (default 10, pirates 90).
  It carries off the goods to its nearest colonies with room for them, and gold, and
  the colony stays with its owner. A human player always gets the choice. After a
  plunder there is no gold to find for 20 turns. Saved as `plunder-colonies`.
- `birthFood` and `birthUnits`: how much food a colony of this nation needs for a new
  colonist (0, the default, follows the unit type: 200), and who comes: one or more
  full unit IDs separated by commas, with equal chances. A conquered colony follows its
  new owner. Pirates use 100, with indentured servants and petty criminals. Saved as
  `birth-food` and `birth-units`.
- `preferredShip`: an optional full unit ID, e.g. `model.unit.pirateSloop`. Local
  ship-market lists and AI purchases prefer it. The field is saved as `preferred-ship`.
- `abilities`: semicolon-separated inherent nation abilities. These are separate
  from national advantages and remain when advantages are changed or disabled.
  Pirates grant `model.ability.pirateHarbour` and `model.ability.buildCustomHouse`.

The World Market offers paid, weighted random recruits and the existing purchase/
training catalogue. Soldiers are equipped when purchased there. Recruits wait at
the docks: load them onto a purchased ship and sail to the New World. Existing
independent saves without a harbour gain a World Market when opened. Earning
independence during play also opens one. No free colonial immigration is introduced.

A building with `model.ability.tradeShips` opens a local ship market when clicked.
Its required abilities control which nations may use it. Automatic ship-market
buildings are created in new and captured eligible settlements and cannot be
demolished while eligible. Ship purchases require sea access and appear directly
at the colony; only owned empty docked ships can be sold, for half their base
price scaled by remaining hit points. Ineligible conquerors lose pirate-only
facilities. All transactions and gold changes are checked on the server.

Everything about one nation lives in one file: `rules/nations/dutch.properties`, `rules/nations/english.properties`, `rules/nations/sioux.properties`, and so on (29 files, including the homelands such as `dutchREF` and four nations that only lend their names, such as `austrian`).

## What a nation file holds

- Names: `name`, `ruler`, `europe` (harbour), `newLandName`.
- Rules: `nationType` (the national advantage, e.g. `trade`), `selectable`, `color` (`#rrggbb`), `preferredLatitude` (start row on the map), `startsOnEastCoast`, `homeland` (the mother country, e.g. `dutchREF`).
- AI personality: `aiExpansion`, `aiDevelopment`, `aiCommerce`, `aiNaval`, `aiAggression`, `aiCooperation`, see "AI personalities".
- Heraldry: `flag`, `arms`, `flag.independent`, `arms.independent`, written as `style:field,field`, for example `plain:netherlands_tricolor` or `perPale:netherlands_tricolor,netherlands_beaver`. The fields are definitions from `heraldry/definitions.properties`. The heraldry editor saves a nation's flag and arms back into this file.
- Media, relative to the data folder: `anthem`, `intro`, `monarch`.
- Name lists, each one key with names separated by `;`: `cities` (natives), `cities.classic`, `cities.freecol`, `ships`, `regions.land`, `regions.mountain`, `regions.river`, `regions.lake`. A long list may continue over lines that end in `\`.

Names in the nation file are English. Translations are in `rules/nations/localization/<language>.properties`, one file per language, with keys such as `dutch.name` or `dutch.cities.freecol`. Only what differs from English is there; a missing key falls back to English.

`rulesets/classic/specification.xml` keeps only `<nation id="..."/>` placeholders, which fix the order of the nations. Its values are taken from the nation files.

## Modding

A rules set or mod may have its own `rules/nations/` folder.

- To change a nation, add a file with the same name and only the keys you change. For example, `rules/nations/dutch.properties` with `color = #123456` changes the Dutch colour and keeps everything else.
- A list key replaces the whole list. A mod's `cities.freecol` is the complete new list; no names of the original remain.
- To remove a base nation, override its file with `enabled = false`. Missing
  `enabled` defaults to true. A later layer can explicitly restore it with
  `enabled = true` (its nation type must still exist). This affects new-game
  rules; saved games retain their recorded roster.
- To add a nation, add a new file with at least `nationType`. For example, `rules/nations/venetian.properties` with `name`, `nationType = trade`, `selectable = true`, `color`, `preferredLatitude`, `homeland = dutchREF`, `flag`, `arms` and its name lists. A file without `nationType` only provides names.
- Translations for a mod go into `rules/nations/localization/<language>.properties` in the mod.

Load order: base data, then the rules set, then mods in order. Within a layer, the plain files come first, then the language files from general to specific. Saved games keep their own rules, so changed nation files apply to new games.

# Rules folders

The game rules are kept one type per file under `data/base/rules/`:

| Folder | Section | What |
|---|---|---|
| `nations/` | (properties) | nations, see "Nation settings" |
| `nationtype/` | `european-nation-types`, `indian-nation-types` | national advantages, starting units, settlements, native skills/regions, AI preferences |
| `foundingfather/` | `founding-fathers` | founding fathers |
| `unittype/` | `unit-types` | units |
| `buildingtype/` | `building-types` | buildings |
| `goodstype/` | `goods-types` | goods |
| `role/` | `roles` | unit roles (soldier, pioneer, ...) |
| `tiletype/` | `tile-types` | terrain |
| `resourcetype/` | `resource-types` | tile resources |
| `tileimprovementtype/` | `tile-improvement-types` | roads, plowing, ... |
| `unitchangetype/` | `unit-change-types` | unit changes (education, capture, ...); with `required-option="<id>"` a change only counts when that yes/no game option is on |
| `disaster/` | `disasters` | disasters |
| `event/` | `events` | events |
| `season/` | `seasons` | summer and winter: snow and yields |

Each file is a small XML fragment whose root is the section, with one type, for example `rules/nationtype/trade.xml`:

```xml
<european-nation-types>
  <european-nation-type id="model.nationType.trade" extends="model.nationType.default">
    <unit id="ship" type="model.unit.merchantman"/>
    <modifier id="model.modifier.tradeBonus" type="percentage" value="-50"/>
    <ai-preference id="production" value="1.2"/>
  </european-nation-type>
</european-nation-types>
```

`rulesets/classic/specification.xml` keeps game-wide modifiers, options and an empty placeholder per type (`<unit-type id="..."/>`), which fixes the order of the types in lists. Its type contents come from these files. A rules set (`data/base/rulesets/<set>/rules/...`) and a mod (`rules/...` in the mod) may have the same folders.

- Override: a file with a type whose `id` already exists replaces that type completely. The file name does not matter, but using the same name is clearest.
- Add: a new `id` adds a type. With `extends="..."` it starts from another type; files are read after the files they extend or upgrade from.
- Remove: `<delete id="..."/>` inside the section removes a type.
- Load order: base rules after the root rules set (classic), then each rules set's own folders, then mods in order. The `freecol` rules set extends classic and is applied after the base folders.

## Turns per year and seasons

Game Options > Year Options (options in `specification.xml`, kept in every save):

- `model.option.earlySeasons`: turns per year at the start, 1 or 2 (default 1);
- `model.option.seasonYear`: the year in which the number changes (default 1600);
- `model.option.seasons`: turns per year from then on, 1 or 2 (default 2).

A rules set, mod or save without one of them gets the default.

With two turns a year the first is summer and the second winter. With one turn a year there is no season. `rules/season/summer.xml` and `winter.xml` say what a season does:

```xml
<seasons>
  <season id="model.season.winter" snow-latitude="35" minimum-latitude="35">
    <modifier id="model.goods.grain" type="percentage" value="-50"/>
  </season>
</seasons>
```

- `snow-latitude`: snow on the map from this latitude to the pole, thinner at the edge; over 90 is never.
- `snow-edge` (default 5): how gradual that edge is, in degrees; snow starts so far before `snow-latitude` and is full twice as far beyond it.
- `snow-variation` (default 0): each year the snow comes at most so many degrees further or less far, by chance but fixed for a game.
- `<terrain id="model.tile.mountains" snow="10"/>` inside the season: this land has snow as if it lay 10 degrees nearer to the pole; a negative number is less snow.
- `snow-color` (default `f2f8ff`) and `snow-opacity` (default 90, percent): how it looks. Snow is drawn over the normal terrain pictures. None of these change yields.
- `minimum-latitude`: the modifiers count from this latitude to the pole.
- Modifiers change what tiles in use yield. South of the equator the opposite season counts.

In the base game the seasons have no snow and no effect on yields. See `data/mods/seasons`.

A map has the latitude of its north and south edge (map editor > Tools > Map Latitudes; for random maps the map options). Snow, yields by season and the historical starts of nations follow from these two numbers, so give a map of one region its real ones. In files north is **negative**: a map from 78 north to 13 north has `minimumLatitude="-78" maximumLatitude="-13"`, and `preferredLatitude = -40` is a nation at 40 north. A nation whose latitude is not on the map starts at the height it would have on a map of the world.

## Linked by road

Finished roads and settlements in an unbroken row link places, always, without options (since 1.3.0alpha6). The numbers are constants at the top of `common/model/RoadNetwork.java`:

- `PRODUCTION_BONUS`: 20 percent more from buildings in colonies of one owner that are linked (not bells or crosses);
- `TRADE_BONUS`: 25 percent better prices from a linked native settlement;
- `GOODWILL`: 5 points of tension less each turn between two European nations with linked colonies, unless there is war (once for each nation, on both sides); a linked native settlement is bothered 5 times 25 points less;
- `FORT_SUPPLY`: 25 percent defence for a fort linked to a colony of its owner.

Computer players build such roads too (`server/ai/RoadPlanner.java`): sooner with more `aiDevelopment` (to their own colonies), and with more `aiCommerce` and `aiCooperation` (to good neighbours). See `.codex/ROADS.md`.

## AI personalities (nations)

A colonial nation file may say how the AI plays that nation, with six preferences from 1 (very low) to 5 (very high); 3 is neutral:

| Key | More of it means |
|---|---|
| `aiExpansion` | founds colonies longer, sometimes with two parties at a time, and pays for colonists; wants immigrants more (with `immigration` of the nation type): a preacher from a colony of 4 |
| `aiDevelopment` | workshops, shipyards and schools first; pays to finish buildings |
| `aiCommerce` | factories, custom houses, warehouses and wagon trains first; pays to finish them; keeps some ships for trade |
| `aiNaval` | buys a ship sooner, builds drydocks sooner; from 4: a fleet in proportion to its ports; from 2: warships, twice as many in war |
| `aiAggression` | larger army in peace; from 4: thin garrisons, a field army and attacks on settlements; with `aiCooperation` 3 or less it starts wars against weaker colonial neighbours, with 1 or 2 also against natives nearby; from 4: declares independence before it is sure to win the war (needs 58% of the royal strength, weighted with its support, with 5 only 52%, others 65%), but not again after a defeat; from 70% on the crown gives an AI nation its independence without a war |
| `aiCooperation` | values peace and alliances higher, so it ends wars sooner and cheaper; from 4: never starts a war of conquest, gives in to native demands |

- A missing key counts as 3. A wrong value gives a warning in the log and counts as 3.
- A mod changes only the keys in its own file; an empty value removes a preference. A nation without any of these keys plays by its nation type (see below), as before.
- With a personality, the weights of the nation type (its advantage) multiply those of the personality: the character plays its advantage. The switches (`aggressive`, `attackNatives`, `acceptNativeDemands`, `acceptMercenaries`) come from the personality. `immigration` above 1: a colony of 4 or more has a preacher; otherwise from 8.
- Ships for the merchant fleet: the cheapest first when `aiNaval` times `fleet` weighs more than `transport` (many small ships), the largest first when `transport` weighs more, otherwise the ship of the nation.
- From a `production` weight of 1.25, a colony that can still grow makes its best market goods before liberty. Above 1, sites with goods that sell well (raw or made into wares, with the bonus of the advantage) are worth more for a new colony, up to twice; inland colonies get a wagon train to the port.
- Every AI puts liberty first, and wants its buildings twice as much, in a colony that can not take one more without a worse government. With a personality, a founding father that brings liberty counts double, and an expert that makes liberty is worth its price. Colonists that a colony can not place go elsewhere.
- Every AI with a personality recruits a few ordinary colonists rather than train an expert that costs more than three recruits, and buys a ship when for five turns more people wait on the docks than its ships in or bound for Europe can carry.
- In XML the same preferences are the attributes `ai-expansion`, `ai-development`, and so on, of `<nation>`. Saved games keep their own.
- Each step changes a weight by 15%. From its personality and situation such an AI also picks a strategy (expand, develop, trade, defend, conquer, independence), reviewed every five turns; the log shows the changes.

War and peace between colonies, for nations with a personality:

- Such an AI starts a war only with an army, the advantage of strength, a known colony of the other within 12 tiles over land, and no other European war. Allies are safe, and a peace holds for at least 20 turns. The crown can still declare wars of its own.
- During a war it weighs what peace is worth: who is stronger, how long the war lasts, whether there is something to win, its other enemies and its character. If peace is worth something it offers it, at most every 10 turns, the weaker side with gold. If it would rather fight on, peace can still be bought, and it names its price.
- At sea its warships hunt enemy warships they can beat, escort transports and blockade enemy ports, unless the enemy fleet is twice as strong; the others guard its own ports.
- In peace too, nations with a taste for it keep up to three privateers, at most one for every two ports. They lie off foreign ports (not those of allies), attack the ships that pass and bring the loot home. `aiNaval` and `aiCommerce` count most, `aiAggression` half as much: (2 x naval + 2 x commerce + aggression) / 5 - 2.4, rounded.
- Any nation with a personality hunts privateers near its ports and transports, whoever owns them, without a war. A victim buys at least one warship.
- A nation with `aiAggression` 3 or more that is conquering also ships troops: they gather in a port or in Europe, sail with an escort, land next to an enemy colony and attack from there.
- Offers come by messenger, without an envoy. A human player gets them at the start of the turn.

## AI preferences (nation types)

`<ai-preference id="..." value="..."/>` in a European nation type sets how an AI playing that advantage behaves. Numbers are weights (1 is neutral); `true`/`false` are switches.

- Weights: `military`, `immigration`, `production` (manufacturing, market goods, rich sites), `fortify`, `export` (custom house), `storage` (warehouses), `transport` (wagon trains, large ships), `fleet` (number of merchant ships, small ones), `expansion` (small new colonies), `liberty`, `build`, `repair`.
- Character: `stronghold` (0 is none: colony sites that are easy to defend and near foreign ports, a stockade but no fortress), `garrison` (soldiers per colony that never work or march off), `colonySize` (asks for no more settlers from this size), `colonies` (neither founds nor conquers more from this number), `piracy` (number of raiders), and a goods identifier such as `model.goods.rum` (prefers to make it, or pays more for it).
- Switches: `aggressive` (attack rather than defend), `attackNatives`, `acceptNativeDemands`, `acceptMercenaries` (also in peacetime).

The classic values are in `conquest.xml`, `immigration.xml`, `trade.xml`, `building.xml`, `naval.xml` and `furTrapping.xml`. A specification without any AI preference, such as one in an old saved game, keeps the former built-in behaviour.
