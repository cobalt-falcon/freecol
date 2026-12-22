Pirates 0.3.0 - playable skeleton for FreeCol 1.3.0alpha2

Enable Pirates with the Mods button at the bottom left of the title screen.
Choose New Game, leave national advantages enabled, then select the Pirate
Republic in the nation lobby. If its flag is greyed out, switch that nation on
with the on/off button below its flag first. Its starting ship is the Pirate Sloop.
Other nations and the selected Classic/FreeCol rules remain available.

The sloop inherits piracy and captureGoods from the privateer. It has speed 9,
attack 6, defence 4, three holds and four hit points. It can be built through
the normal ship systems, by pirates only. Its artwork is a dark-hulled sloop with black sails and a separately rendered pirate flag.

Pirates start independent with 8,000 gold, plus the difficulty's starting-money
bonus. There is no mother country, monarch, royal tax or free immigration.
The base-game World Market uses the Europe screen: hire random colonists, buy
equipped soldiers, artillery and ships. Load the passengers onto a ship and sail
to the New World using the normal voyage. This also works after total defeat.

Every pirate settlement automatically has a permanent Pirate Harbour. Its art shows a weathered timber wharf, scattered rum barrels and repair gear. Click
that building to buy ships directly in its port or sell owned empty ships there.
Ships sell for half their base price, adjusted for damage. Sea access is required.
The Pirate Sloop is offered first and preferred by the AI. A captured settlement
gains a harbour immediately when its new owner is a pirate.
The harbour also distils up to 6 rum from 2 sugar per turn without a worker.

The Pirate Harbour exports goods using the warehouse's normal export settings.
It replaces the custom house for pirates and works with any national advantage.
Population grows locally through food production. A pirate settlement attracts
an indentured servant or a petty criminal for every 100 food, where others need
200 for a free colonist (birthFood and birthUnits in the nation settings).
Starting independent does not count as winning.

The generic nation settings independentAtStart, survivesWithoutMapUnits,
alwaysAtWar and alwaysAllowedToTrade are true for pirates. They default to false
when omitted from a definition. So pirates are at war with all Europeans they meet,
for good, and make no treaties with them. With natives they are free to choose. Trade goes on: their ships may visit the colonies of
others, and others their harbours, without a trade agreement.

Played by the AI, pirates found small strongholds on ground that is easy to
defend, near the ports of others, with a stockade, a guard and little to loot.
They build no churches, chase merchants rather than warships, and smuggle. They like to make rum, and cigars and silver as well, raid
at sea and on land, bring their goods to foreign colonies below the market price
and pay well for muskets, horses and tools. See rules/nationtype/pirate.xml.
This is still a foundation: no crew morale, ransom or custom pirate victory yet.

Data lives in rules/unittype, rules/nationtype and rules/nations. Text lives
in strings/FreeColMessages*.properties; resource registration in resources.properties.
Bump mod.xml's version when making incompatible changes. Saves require the
exact recorded version and load order. Keep mod IDs unique.

Pirate artwork

The 25 on-foot occupation and unarmed sprites and the 10 equipment sprites
are selected by the pirate owner's culture. These include scout and seasoned
scout, infantry and veteran infantry, dragoon and veteran dragoon, pioneers
and missionaries. Other nations keep their existing art. All pirate
characters use fixed colours. The game reuses the appropriate equipped art
across civilian occupations.

Normal and detail sizes follow the shared artwork guides. Foot characters
use 40 x 72 and 160 x 288. Mounted characters use 72 x 96 and 288 x 384.
The sloop uses 100 x 96 and 400 x 384. The harbour uses 224 x 120 and
896 x 480. The mod uses the same graphics folder layout as the base game.
