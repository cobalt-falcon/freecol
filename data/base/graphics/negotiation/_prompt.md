# Plaatjes van de onderhandelschermen

De zes PNG’s zijn gemaakt met ImageGen op basis van de bestaande houten dialoogstijl
en de illustraties voor ontmoetingen. De PNG’s behouden hun bestandsnamen en
afmetingen. Het oude script `.codex/tools/negotiation_placeholders.py` is alleen
bestemd voor de vroegere prototypes, en laat bestaande beelden staan.

| Bestand | Maat | Waarvoor | Let op |
|---|---|---|---|
| `picture_frame.png` | 1264×320 | De lijst om de afbeelding | Midden doorzichtig. Verhouding 4 : 1 (ongeveer). Hoekstukken binnen een vierkant van 1/5 van de hoogte: die blijven gelijk, de lange zijden worden uitgerekt. Het lijstwerk is overal 1/10 van de hoogte dik (32 van 320). |
| `picture_background.png` | 1280×336 | Landschap bij een gesprek zonder plek op de kaart: een brief | Geheel gevuld. Rustig, zonder mensen, schepen of gebouwen; horizon iets boven het midden. |
| `world_map.png` | 256×256 | Het teken voor een wereldkaart | Doorzichtige achtergrond, leesbaar op 36 beeldpunten. |
| `exchange_arrow.png` | 220×40 | Pijl bij "in ruil voor" | Doorzichtige achtergrond, goudkleurig, op middelbruin hout. |
| `patience_full.png` | 64×64 | Geduld dat er nog is | Doorzichtige achtergrond, leesbaar op 15 beeldpunten. |
| `patience_spent.png` | 64×64 | Geduld dat op is | Zelfde vorm als `patience_full.png`, gedoofd. |

De afbeelding in de lijst bestaat uit lagen, zie onderaan.

## Beeldopdracht voor de lijst

Een rechte, brede schilderijlijst van donker mahoniehout uit de zeventiende eeuw, recht van voren gezien,
met fijn houtsnijwerk van bladranken, twee smalle vergulde biezen en vier messing hoekstukken met een rozet.
Licht van linksboven. Binnen de lijst en erbuiten volledig doorzichtig. Geen tekst, geen schilderij.

## Beeldopdracht voor de achtergrond

Een breed panoramisch landschap aan de kust van de Nieuwe Wereld, omstreeks 1600, geschilderd in olieverf in
gedempte warme tinten: bleke lucht met zachte wolken, verre blauwgroene heuvels, een smalle strook water en
een lege weide op de voorgrond. Rustig en licht nevelig, zonder mensen, dieren, schepen of gebouwen.


## Beeldopdracht voor de pictogrammen

- Wereldkaart. Een opengevouwen vroegmoderne zeekaart op warm perkament. Verweerd blauwgroen water scheidt de vereenvoudigde okerkleurige continenten. Een kleine kompasroos en omgekrulde hoek geven reliëf. De kaart blijft leesbaar naast de goederenpictogrammen.
- Ruilpijl. Een rechte dubbele pijl uit gegoten verguld messing met een sobere afgeschuinde rand. Beide punten blijven herkenbaar op de middentoon van het houten scherm.
- Geduld. Een ronde messing penning met een amberkleurig midden. De opgebruikte penning gebruikt hetzelfde silhouet, met een donkere kern en een gedempte bronzen rand. Beide staten zijn ontworpen voor de geduldsmeter van 15 px.

## De afbeelding in lagen: `sky`, `terrain` en `people`

Van achter naar voren: de lucht, het terrein van het vak waar het gesprek plaatsvindt, links wij en rechts zij.
De productielagen zijn gemaakt met ImageGen. De kunst sluit aan op de geschilderde
ontmoetingsprenten, met rustige landschappen die de figuren leesbaar houden. Het
oude `.codex/tools/meeting_placeholders.py` dient voor prototypes en laat
bestaande bestanden staan.

| Map | Maat | Wat | Let op |
|---|---|---|---|
| `sky` | 1280×336 | Vijf luchten: `temperate`, `cold`, `dry`, `humid`, `high` | Geheel gevuld. Welk terrein welke lucht krijgt, staat in `skins.properties`. `cold` is ook de lucht bij sneeuw. |
| `terrain` | 1280×336 | Een strook per terreinsoort, bijvoorbeeld `plains` of `rainForest` | Lucht doorzichtig, horizon op de helft. Bij hoge vensters valt er links en rechts iets af. Midden rustig houden: daar staan de leiders. `sea` en `lake` hebben een scheepsdek vooraan. Sneeuw tekent het spel er zelf op, dus geen winterversies nodig. |
| `people` | 640×320 | Los van elkaar: groepen op de achtergrond en hoofdpersonen op de voorgrond | Doorzichtige achtergrond. Altijd getekend voor de linkerkant, kijkend naar rechts: het spel spiegelt de rechterkant. Zie hieronder. |

### Namen in `people`

`WIE[_EEUW][_VOLK]_LAAG[_mask][NUMMER].png`, alles in kleine letters:

- **WIE**: `colonist`, `traveler`, `scout`, `military`, `native` of `native_armed`.
- **EEUW**: `_17` of `_18`, alleen bij `military` en `scout`. `_17` geldt tot 1700, `_18` vanaf 1700.
- **VOLK**: bijvoorbeeld `_inca` of `_dutch`. De namen zijn dezelfde als bij `meet_the_inca.png`.
- **LAAG**: `_background` (de groep) of `_foreground` (de hoofdpersoon).
- **NUMMER**: niets voor de eerste variant, dan `1`, dan `2`. Bij een masker staat het nummer achter `_mask`.

| Wie | Wanneer | Achtergrond | Voorgrond |
|---|---|---|---|
| `colonist` | Burgers in een nederzetting, een nederzetting, schepen en brieven | `colonist_background`, `colonist_background1` | `colonist_foreground` (de herkenbare basiskolonist) |
| `traveler` | Huifkarren en burgers buiten een nederzetting | `traveler_background`, `traveler_background1` | `traveler_foreground`, `traveler_foreground1`, `traveler_foreground2` |
| `scout`, 17e eeuw | Verkenners tot 1700 | `scout_17_background`, `scout_17_background1` | `scout_17_foreground`, `scout_17_foreground1` (conquistador) |
| `scout`, 18e eeuw | Verkenners vanaf 1700 | `scout_18_background`, `scout_18_background1` | `scout_18_foreground`, `scout_18_foreground1`, `scout_18_foreground2` (verkenner of pelsjager) |
| `military`, 17e eeuw | Soldaten, dragonders en geschut tot 1700 | `military_17_background`, `military_17_background1` | `military_17_foreground`, `military_17_foreground1`, `military_17_foreground2` |
| `military`, 18e eeuw | Dezelfde vanaf 1700 | `military_18_background`, `military_18_background1` | `military_18_foreground`, `military_18_foreground1`, `military_18_foreground2` |
| `native` | Een nederzetting of een ongewapende inheemse | `native_background` | `native_foreground`, ook voor de krijgers |
| `native_armed` | Inheemse krijgers | `native_armed_background` | geen: gebruikt `native_foreground` |

Samen 14 groepen en 16 hoofdpersonen, elk met een eigen masker, zoals `military_17_foreground_mask1.png` bij
`military_17_foreground1.png`. Regels in een properties-bestand zijn niet nodig.

**Compositie.** Beide lagen hebben hetzelfde doek van 640×320 en worden precies op elkaar gelegd, onderkanten gelijk.
Het spel combineert elke groep met elke hoofdpersoon van dezelfde soort en eeuw.

- Hoofdpersoon: rechts op het doek, onderaan afgesneden, verder niemand erop.
- Groep: links en in het midden, zonder hoofdpersoon. Schilder de figuren volledig, ook waar een hoofdpersoon ervoor
  kan staan: dat gedeelte verschilt per hoofdpersoon.

De bestanden uit de tabel vormen de productieset.

De Afrika-mod heeft eigen lagen in [graphics/negotiation](../../../mods/africa/ASSETS.md#negotiation-pictures).
De algemene inheemse figuren volgen daar dezelfde opzet, met aparte groepen
voor bewoners en krijgers en een gedeelde onderhandelaar.

**Kleur van de natie.** Wit in het masker krijgt de kleur van de natie, zwart blijft zoals het is. Het masker is even
groot als het plaatje. Lichte en donkere plooien blijven zichtbaar. Teken de stof onder het masker in een middeltoon,
bijvoorbeeld middelblauw: heel donkere stof blijft donker. Zonder masker wordt er niets gekleurd.

**Eigen plaatje voor een volk.** Volksspecifieke lagen staan in [`graphics/nation/negotiation_people`](../nation/negotiation_people).
Gebruik `native_VOLK_background.png` voor bewoners, `native_armed_VOLK_background.png` voor krijgers
en `native_VOLK_foreground.png` voor de gedeelde leider. Elke laag heeft een eigen `_mask`.
Voor andere rollen werkt hetzelfde patroon, bijvoorbeeld `military_17_dutch_foreground.png`. Het werkt ook in een
mod en per laag. `native_inca` geldt ook voor de krijgers van de Inca, tenzij er een `native_armed_inca`-laag is.
Een genoemd personage is een extra variant, bijvoorbeeld `native_inca_foreground1.png`.

**Stamhoofd in de hoofdstad.** Een ontmoeting met een inheemse hoofdstad, of met het volk zelf zoals bij een brief, gebruikt `native_VOLK_chief.png`
als voorgrond en `native_VOLK_chief_mask.png` voor de landenkleur. De bewonersgroep blijft de gewone
achtergrondlaag van dat volk. Een hoofdstad zonder eigen stamhoofd toont de culturele onderhandelaar.
Gebruik in ImageGen het gezicht, de leeftijd en de kenmerkende kleding uit `monarch_native` en neem
de kadrering, richting, transparantie en schilderstijl over uit `native_VOLK_foreground.png`.

| Volk | Stamhoofd | Portretreferentie |
|---|---|---|
| Apache | Geronimo | `geronimo.png` |
| Arawak | Tamanaco | `tamanaco.png` |
| Azteken | Moctezuma II | `moctezuma.png` |
| Cherokee | Moytoy | `moytoy.png` |
| Inca | Atahualpa | `atahualpa.png` |
| Irokezen | Segoyewatha | `segoyewatha.png` |
| Sioux | Taoyateduta | `taoyateduta.png` |
| Tupi | Guaira | `guaira.png` |

| Volk | Kleding en rekwisieten van de groepen | Herkenningsteken van de leider |
|---|---|---|
| Apache | Okerkleurige hertleren kleding, hoge beenkappen en geweven dekens | Okerkleurige tuniek en turquoise halsketting |
| Arawak | Licht katoen met rode geometrische randen en gevlochten manden | Goudkleurige hoofdtooi en halsplaat |
| Azteken | Lichte katoenen tunieken, draagmanden en ronde schilden bij de krijgers | Donkergroene verenwaaier en rood-witte mantel |
| Cherokee | Lichte omslaghemden, lederen beenkappen en roodbruine schouderdoeken | Verenmantel en uitgesneden schelpplaat |
| Inca | Rechthoekige tunieken met blokpatronen, geweven doeken en keramiek | Rode mantel en tuniek met vierkante motieven |
| Irokezen | Donkere geweven omslagdoeken, mocassins en mandvlechtwerk | Wampumgordel en donkere mantel met lichte randen |
| Sioux | Licht hertenleer, donkere beenkappen en patroonranden op dekens | Donkere bontmantel en geborduurde bovenkleding |
| Tupi | Eenvoudige geweven omslagen, aardewerk en houten knotsen bij de krijgers | Geel-blauwe verenwaaier en rode verenmantel |

**Wat ontbreekt.** Dan neemt het spel het algemene plaatje, en als dat er niet is dat van de andere eeuw.

**Afwisseling.** Het spel kiest per laag willekeurig een variant. Staat aan beide kanten dezelfde soort, dan krijgt
elke kant een andere, als die er is.


## Beeldopdracht voor de ontmoetingslagen

- Lucht. Schilder vijf volledig dekkende luchten met hetzelfde licht en dezelfde zachte penseelvoering. De gematigde lucht is linnengrijs met ivoorkleurige wolken. De koude lucht is leigrijs, de droge lucht bleek turquoise met een oker waas, de vochtige lucht blauwgroen met gelaagde bewolking en de berglucht helder en koel.
- Terrein. Schilder het herkenbare landschap van elk kaartterrein als een breed voorgrondpaneel. Houd de lucht werkelijk transparant, de verre horizon rond het midden en de volle voorgrond aan de onderrand. Geef het midden weinig contrast achter de leiders. Gebruik een laag houten dek en reling voor zee en meer.
- Mensen. Schilder de groepen en de hoofdpersonen als aparte beelden, met de aantallen uit de tabel en met uiteenlopende gezichten, gebaren en kleding. Gebruik de bestaande FreeCol-prenten als referentie voor kostuums, licht en schilderstijl. Plaats de onderhandelaar rechts op een eigen doek, kijkend naar rechts. Schik de achtergrondfiguren in een overlappend groepje voor kolonisten en inheemse bewoners, in losse clusters voor verkenners en inheemse krijgers, en in een opgestelde linie voor soldaten. Houd de schaal van de achtergrondfiguren onderling vergelijkbaar. Zet ze iets verder achter de onderhandelaar. Schilder hun stof, gezichten en uitrusting met zachtere details en minder lokaal contrast, met warme en herkenbare huid- en materiaalkleuren. Geef de onderhandelaar de scherpste contouren en de duidelijkste lichte en donkere accenten. Laat de bedoelde blauwe stof zichtbaar. De afzonderlijke maskers volgen alleen de stukken stof die de landenkleur krijgen, zoals een jas, vest, sjaal of tailleband.
- Volksvarianten. Gebruik voor de bewoners en krijgers de eigen `brave`- en `brave.armedBrave`-sprites uit `units/natives_tribal` als referentie voor kleding en silhouet. Varieer de gezichten, houdingen en kledingstukken. Laat de bewoners ongewapend en teken de krijgers in rustige groepjes met gedragen bogen, knotsen of andere wapens zonder vuurwapens. Neem voor de leider het gezicht en de kenmerkende kleding uit de eigen `meet_the_X`-prent over. Houd ceremoniële veren, sieraden en wampum buiten het stofmasker. Gebruik de ingebouwde ImageGen voor het schilderwerk.
- Reizigers. Schilder twee achtergrondgroepen landkolonisten en wagenvolk met eenvoudig reisgoed, linnen, bedrollen, touw en proviand. Een wagenknecht met werkhandschoenen, een koloniste met een leren tas en een oudere reiziger met een opgerolde deken wisselen elkaar af als onderhandelaar.
