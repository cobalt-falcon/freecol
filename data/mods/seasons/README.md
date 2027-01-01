# Seasons (skeleton)

Two turns a year from 1492 on: summer and winter. The numbers are a first proposal, to
be tuned.

- **Winter**: snow on the land around 40 degrees latitude (thin from 35, full from 50);
  from 35 degrees to the pole grain, sugar, tobacco and cotton -50%, fish -25%, furs +25%.
- **Snow differs** (looks only): each winter the snow comes up to 6 degrees further or
  less far; mountains and hills have more, desert and scrub forest less.
- **Summer**, from 25 degrees: grain +25%.
- South of the equator it is winter when the calendar says summer.
- A game to 1850 has 718 turns (610 without the mod).

## Where to change it

- `specification.xml`: turns per year (1 or 2), before and after the year of change.
- `rules/season/summer.xml` and `winter.xml`: `snow-latitude` (over 90 is never),
  `snow-edge`, `snow-variation`, `snow-color`, `snow-opacity`, `<terrain>` for more or
  less snow on a kind of land, `minimum-latitude` for the modifiers, and one `<modifier>` for each kind of goods.

## Ideas for later

Frozen rivers and harbours, slower travel through snow, harder disasters by season,
winter stores in the AI's plans, snow on roofs.
