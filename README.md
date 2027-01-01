# FreeCol - Colonization Strategy Game

## About this fork: 1.3 alpha 12

This branch is an unofficial development version, based on the official
FreeCol 1.2.0. It is not a release of the FreeCol team. The main changes:

* **Artwork:** new terrain, forests, rivers, settlements, buildings, goods and
  units, with settlement styles per culture.
* **Interface:** a step-by-step new game wizard, restyled panels, a Manage menu,
  a forces report and smoother image scaling.
* **Heraldry:** flags and coats of arms are drawn from shared definitions, with
  an editor in the game and a standalone one.
* **Map generator:** land form, erosion, rivers, temperature and climate now
  work together as one chain.
* **Forts and land:** pioneers can build small and large forts and claim land
  with an explicit order.
* **Natives:** settlements in three sizes that grow, shrink and spread, nomadic
  nations, warriors for hire and requests for help.
* **Mother countries and colonial states:** permanent European homelands, and
  several colonial states per culture, including splitting a colony.
* **Diplomacy:** negotiation at a distance, lasting alliances, paid wars, trade
  agreements and the exchange of maps.
* **Computer players:** a personality per nation and changing strategies, with
  better colony growth, naval warfare and invasions overseas.
* **Mods and rules:** a mod selection screen, rules split into one file per
  type, and mods for Africa, North America, new European nations, pirates,
  seasons and more ways of production.

### New since alpha 3

* **Playable natives:** a native nation can be chosen and played. It is a
  sandbox: there is no winning condition, surviving is enough.
* **Native life and character:** natives work their own land, and the number of
  people decides the size of a settlement. Nations differ in character, have a
  chief in the capital and choose their own aims. Refugees leave fallen
  settlements.
* **Relations with natives:** settlements remember deeds and have moods. Angry
  ones send raiding parties that may warn, demand or plunder.
* **Native diplomacy and rivalry:** peace with compensation, alliances and
  border agreements, and friendship, quarrels and wars between native nations.
* **Trade and negotiation:** one haggling screen for native trade and a
  matching screen for diplomacy, with layered pictures of the meeting.
* **War of Independence:** a war score, foreign aid in steps, a royal army with
  its own treasury, and computer players that declare independence themselves.
* **Computer players:** better use of gold, idle colonists and full warehouses,
  treasure fleets and hunts for them, and faster, smarter path finding.
* **Roads, treasure and the map:** roads help workshops, trade and forts.
  Treasures can be split and merged. Regions, settlements and forts can be
  renamed on the map.
* **Artwork and information:** new event and first contact pictures, advisers
  who bring the messages, and production chains in the Colopedia.
* **Mods:** ready-made and own combinations. Seasons is new, Stone became More
  Production and Brandenburg became New Nations, with Courland and the Ottoman
  Empire.
* **Ledger (unfinished):** a menu with the world map through the years, nations
  compared, economy, wars and treaties, and a chronicle. Also new are
  independence odds in the forces report and trade routes on a map.
* **Fixes:** many errors found by playing automated games, in saving, diplomacy,
  native trade, lost city rumours and the War of the Spanish Succession.

Alpha 12 is a work in progress. Known problems: in the forces report a bar can
cover the first digit of a percentage and the first opening can take several
seconds, and very high scores overlap the rank in the ledger. The ledger has not
been tested with the Africa and North America mods or with a native player.

The rest of this file is the README of the official project.

<!-- [![Coverity Scan Build Status](https://img.shields.io/coverity/scan/13524.svg)](https://scan.coverity.com/projects/freecol-freecol) -->
[![Weekly Downloads](https://img.shields.io/sourceforge/dw/freecol.svg)](https://sourceforge.net/projects/freecol/)
[![Total Downloads](https://img.shields.io/sourceforge/dt/freecol.svg)](https://sourceforge.net/projects/freecol/)


[![Latest Release](https://img.shields.io/github/release/FreeCol/freecol/all.svg)](https://github.com/FreeCol/freecol/releases) [![Latest Release Downloads](https://img.shields.io/github/downloads/FreeCol/freecol/total.svg)](https://github.com/FreeCol/freecol/releases)

FreeCol is a turn-based strategy game based on the old game
Colonization, and similar to Civilization. The objective of the game is
to create an independent nation.

You start with only a few colonists defying the stormy seas in their
search for new land. Will you guide them on the Colonization of a New
World?

## About FreeCol

**Website: [FreeCol.org](http://www.freecol.org/)**

The FreeCol team aims to create an Open Source version of Colonization
(released under the GPL). At first we'll try to make an exact clone of
Colonization. The visuals will be brought up to date with more recent
standards but will remain clean, simple and functional. Certain new
'features' will be implemented but the gameplay and the rules will be
exactly the same as the original game. Examples of modern features are:
an isometric map and multiplayer support.

This clone will be developed incrementally and result in FreeCol 1.0.0
which will be an almost exact Colonization clone. Incremental
development basically means that we'll add features one at a time. This
allows us to have a running program at all times and also to release an
unfinished but working game once in a while.

Once FreeCol 1.0.0 is finished we'll start working towards FreeCol
2.0.0. FreeCol 2 will go beyond the original Colonization and will have
many new features, it will be an implementation of our (and our users')
image of what Colonization 2 would have been.

## Downloads

#### Supports Mac OS X, Windows, and Linux

The latest binary releases are created weekly and contain Mac OS X, Windows, and Linux installers.

* See: [Weekly Releases](https://github.com/FreeCol/freecol/releases)

## Contributing

Ways you can contribute:

* Download the [latest nightly release](https://github.com/FreeCol/freecol/releases) and play the game.
* Report any bugs you find to our [Bug Tracker.](https://sourceforge.net/p/freecol/bugs/)
* Suggest features or improvements in our [Improvement Requests Tracker.](https://sourceforge.net/p/freecol/improvement-requests/)
* Discuss FreeCol on our [Forums.](https://sourceforge.net/p/freecol/discussion/)
* Contribute to our [code base](https://github.com/FreeCol/freecol) by Forking and submitting a Pull Request. See [Creating a pull request from a fork.](https://help.github.com/articles/creating-a-pull-request-from-a-fork/)

See [doc/developer.tex](doc/developer.tex) for more details on contributing to the FreeCol project.


## Building

Build the latest version of the code by running:

```sh
ant
```

Requires Java 11, Ant, and Java SDK to build.


## License

The source code is licensed under the GPL v2. Most of the content, like artwork, music and sound effects, are also licensed under GPL v2. Some of the content is licensed using CC BY 4.0. Please refer to the README file in the same directory as the included content for more details.

