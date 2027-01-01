# FreeCol: New Nations

More European powers, each with its homeland. Enable **New Nations** in the Mods screen. It works by itself and with the other mods; in the new-game screen you choose which nations take part. The handcrafted Africa map needs this mod: it has a start for Brandenburg on the Gold Coast.

| Nation | File | Advantage | History |
| --- | --- | --- | --- |
| Brandenburg | `brandenburgian` | trade | Groß Friedrichsburg on the Gold Coast (1683), a trading post on Saint Thomas |
| Courland | `courlander` | building | New Courland on Tobago (1654), Fort Jacob in the Gambia (1651) |
| The Ottoman Empire | `ottoman` | conquest | none: a "what if" |

This mod was called `brandenburg` (0.1.0). `replaces` in `mod.xml` lets saved games and maps with that mod use this one.

## Artwork

Replace a stand-in by a file with the same name and size; nothing else has to change. All paths are below `graphics/`.

| What | Size | Brandenburg | Courland | Ottoman Empire |
| --- | --- | --- | --- | --- |
| Portrait, `nation/monarch_europe/` | 235 × 300 PNG | `frederick_william.png` | `jacob_kettler.png` | `suleiman.png` |
| Home port, `art/harbors/` | 1900 × 760 JPG | `brandenburgian.jpg` | `courlander.jpg` | `ottoman.jpg` |
| Colonies, `map/settlements/<nation>/buildings_a`, `_b`, `_c` | `.png` 128 × 96, `.size9.png` 512 × 384 | done | done | done |
| Mission, `map/settlements/<nation>/mission` | same | done | done | done |
| Charge, `heraldry/charges/` | 500 × 500 SVG | `eagle_brandenburg.svg`, `fleur_de_lys_half.svg` | `crab.svg`, and the lion of the base game | `crescent.svg` |
| Mod preview, `../previews/splash.jpg` | 1040 × 580 | shared harbor scene with several maritime powers | | |

- Colonies have two, four and eight buildings in the shared European layout. The Ottoman fortress uses a custom Theodosian-inspired wall. Other walls, ground, flagpoles and flags use the shared renderer assets.
- Flags and arms: `heraldry/definitions.properties`, or the heraldry editor with this mod chosen. A new charge also needs a line in `resources.properties`.
- Optional: `graphics/art/events/meet_the_<name>.png` (800 × 600), and `anthem` and `intro` sounds in the nation file.

## Another nation

Add `rules/nations/<nation>.properties` and `<nation>REF.properties`, its texts in `strings/`, its artwork in `resources.properties`. No code changes.
