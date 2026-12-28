# Game Design

Version 3. One design document for the whole game. The story text is in `STORY.md`. Exact content numbers are in `content.json`; if a table here differs from that file, stop and ask.

## 1. The game

An original, cosy 2D isometric farming game for Android. The player restores a flooded farm and brings forty neighbours home, one lantern at a time.

- 60 levels, 62 crops, 8 fruit trees, 21 animal types, 108 breeds, 25 fish, 40 farmhands, 13 workshops, 90 recipes, 27 land areas
- Fully offline. No internet permission, no ads, no real-money purchases
- Bangla and English
- Runs well on phones with 2-3 GB RAM and 720p screens

**Rules that never change**
1. Nothing dies, withers, expires or is destroyed.
2. The player never loses items or progress because storage is full, the app closes or the clock changes.
3. Gems can buy almost anything, but everything can also be reached without them.
4. The player can always recover from having no Coins, and prices stay low: a normal player should afford new land within about a day of unlocking it.
5. Every level unlocks a crop or tree and at least one field.

**Releases:** 1.0 is levels 1-30, 1.1 is levels 31-45, 1.2 is levels 46-60. Until a release ships, its content is hidden and XP is kept for later.

### Story in the game

After a great flood, forty neighbours left the village of Meghbari. Each hung a lantern on the old banyan tree. The player inherits Nanu's farm, and every farmhand who returns lights one lantern. Twelve chapters, five levels each, tell the story through Nanu's letters.

| Chapter | Levels | Title | Lanterns lit by the end | Keepsake |
|---|---|---|---|---|
| 1 | 1-5 | The Unlit Tree | 4 | Nanu's straw hat |
| 2 | 6-10 | Bread and Voices | 7 | The dock bell rope |
| 3 | 11-15 | What the Forest Kept | 10 | A carved wooden deer |
| 4 | 16-20 | The Road Opens | 14 | The bell clapper |
| 5 | 21-25 | Threads | 17 | The two-handed quilt |
| 6 | 26-30 | The Night of Hilsa | 20 | The village bell |
| 7 | 31-35 | Sweet Things Keep | 24 | The jar with your name |
| 8 | 36-40 | Strangers Bring Seeds | 27 | A traveller's compass |
| 9 | 41-45 | The Honey Year | 30 | Marium's gate key |
| 10 | 46-50 | Beyond the Valley | 34 | The valley map |
| 11 | 51-55 | The Last Letters | 37 | The spare teacup |
| 12 | 56-60 | Forty Lights | 40 | The moonflower |

- A chapter opens with a letter and a short scene, and ends with a scene of at most 5 dialogue boxes. Everything can be skipped and read again in the Letters book.
- Hiring a farmhand plays a 3-second scene: they walk to the banyan and light their lantern. The tree always shows how many are lit.
- An ending plays when its last level is reached and that chapter's farmhands are hired. Waiting for it never blocks levels or unlocks.
- Release 1.0 ends with chapter 6, a complete ending of its own: the bell rings and half of the lanterns shine.
- Flood scenes are gentle. Nobody died, and the text says so.

## 2. How a player progresses

Plant and feed > harvest and collect > craft > fill orders > earn Coins and XP > level up > open land > repair the building > unlock new items.

- **Short visit, 2-3 minutes:** collect, replant, feed, fill orders.
- **Long visit, 10-15 minutes:** breeding, land clearing, crafting plans, decorating.

### Expected pace

These results come from a simplified simulation with no Gems used. It includes fishing, special animals and hiring. It leaves out breeding costs, decorations, farmhouse upgrades and farmhand bonuses, so real play will differ.

| Player | Visits a day | Level 5 | Level 10 | Level 20 | Level 30 | Level 45 | Level 60 |
|---|---|---|---|---|---|---|---|
| light | 2 | day 3 | day 7 | day 20 | day 38 | day 76 | day 143 |
| casual | 3 | day 2 | day 5 | day 14 | day 25 | day 53 | day 98 |
| active | 8 | day 1 | day 2 | day 6 | day 12 | day 27 | day 52 |

### When the player levels up
1. Show everything unlocked, one card at a time, with a skip button.
2. Give Coins (50 x the level just finished) and Gems (2, or 10 at every tenth level).
3. Give free seeds for 5 fields of each new crop, or 1 free sapling of a new tree.
4. Allow the new fields to be bought and placed.
5. Start the level's main quest.
6. Add new items to orders and the market.

### Opening a land area
1. Reach the level and pay the Coin cost. Areas open in order.
2. Farmhands clear it: weeds 10s, small tree 1m, rock 3m, large tree 10m each.
3. Repair the building. Planks: level / 2, rounded up. Nails: level / 3, rounded up. Bricks: level / 5, rounded down.
4. Make or collect the first product. The area is then complete.

Clearing always gives at least the materials the repair needs. Opening an area gives XP equal to 5 x its level.

## 3. Level table

| Level | XP to next | Fields | New crop or tree | New area (Coins) | Farmhand | Fish | Other unlocks |
|---|---|---|---|---|---|---|---|
| 1 | 10 | 6 | wheat, corn | - | - | - | Chicken, villager quests |
| 2 | 20 | 8 | radish | Mill Yard (20) | Kamal | - | Feed Mill |
| 3 | 45 | 10 | alfalfa | - | Rina | - | truck orders |
| 4 | 70 | 12 | carrot | Baker's Corner (100) | Abdul | - | Bakery, daily rewards |
| 5 | 105 | 14 | lettuce | Cow Meadow (150) | Shefali | - | Cow, achievements |
| 6 | 150 | 16 | strawberry | - | - | - | market stall |
| 7 | 195 | 18 | pea | Dairy Lane (290) | Tomas | - | Dairy |
| 8 | 255 | 20 | oats | - | Nadia | - | Breeding Barn, collection book |
| 9 | 320 | 22 | turnip | Sheep Hill (490) | - | - | Sheep |
| 10 | 395 | 24 | tomato, onion | River Bend (600) | Jahid | puti, tilapia | Kitchen, river fishing, fish market, 10 Gems |
| 11 | 480 | 25 | potato | - | Bela | mola | weather and forecast |
| 12 | 570 | 26 | cabbage | Goat Rocks (900) | - | rohu | Goat |
| 13 | 670 | 27 | spinach | Whispering Wood (1,000) | Arun | crayfish | Deer, special decorations |
| 14 | 780 | 28 | cotton | Weaver's Yard (1,200) | Hasna | carp | Textile Mill |
| 15 | 900 | 29 | barley, apple tree | - | - | climbing perch | fruit trees, River Grill |
| 16 | 1,030 | 30 | broccoli | Horse Paddock (1,800) | Yusuf | - | Horse |
| 17 | 1,175 | 31 | flax | - | Mina | tengra | Squirrel, farmhand skills |
| 18 | 1,325 | 32 | blueberry, orange tree | Orchard Grove (2,700) | - | catla | Juice Bar |
| 19 | 1,485 | 33 | banana tree | - | Farid | crab | paths and fences |
| 20 | 1,660 | 34 | watermelon, lemon tree | - | Ruma | - | Fox, 2nd breeding pair, 10 Gems |
| 21 | 1,845 | 35 | eggplant | - | - | pabda | large orders |
| 22 | 2,040 | 36 | cauliflower | Rabbit Dell (5,200) | Moyna | - | Rabbit |
| 23 | 2,250 | 37 | bell pepper | - | Oli | prawn | more market shelves |
| 24 | 2,470 | 38 | rice | Rice Flats (6,900) | - | trout | better boat |
| 25 | 2,705 | 39 | okra | - | Salma | - | Owl, farmhouse 1 |
| 26 | 2,950 | 40 | indigo | - | Dipu | hilsa | barn styles |
| 27 | 3,210 | 41 | zucchini | Old Oak Field (8,700) | - | - | fish trophies wall |
| 28 | 3,480 | 42 | pumpkin | - | Leela | - | Reindeer, autumn decorations |
| 29 | 3,765 | 43 | jute | - | Babul | boal | weekly challenge |
| 30 | 4,065 | 44 | chickpea | Harvest Square (11,000) | - | salmon | farmhouse 2, village bell, 10 Gems |
| 31 | 4,380 | 45 | sugarcane | Duck Pond (12,500) | Kusum | - | Duck, Sugar Mill |
| 32 | 4,705 | 46 | raspberry | - | Nasir | - | seasonal events |
| 33 | 5,050 | 47 | sunflower | Misty Falls (17,000) | - | eel | deep-water fishing |
| 34 | 5,405 | 48 | sugar beet | - | Rosa | - | Goose, farm pets |
| 35 | 5,780 | 49 | cucumber, peach tree | Cellar Hill (22,000) | Imran | chitol | Preserves |
| 36 | 6,170 | 50 | mustard | - | - | - | Kangaroo, storms |
| 37 | 6,570 | 51 | garlic | - | Zoya | pike | county fair |
| 38 | 6,990 | 52 | chili, mango tree | Camel Dunes (31,000) | Hamid | - | Camel |
| 39 | 7,425 | 53 | rose | Flower Terrace (34,500) | - | - | Florist |
| 40 | 7,880 | 54 | tulip | - | Tara | giant catfish | rainbows, 3rd breeding pair, 10 Gems |
| 41 | 8,350 | 55 | lavender | - | Gopal | - | beehive |
| 42 | 8,835 | 56 | celery | Alpaca Ridge (46,500) | - | - | Alpaca |
| 43 | 9,340 | 57 | asparagus | - | Anika | - | Craft Studio |
| 44 | 9,860 | 58 | artichoke | - | Noor | - | farmhand outfits |
| 45 | 10,400 | 59 | saffron | - | - | sturgeon | farmhouse 3 |
| 46 | 10,960 | 60 | peanut, sweet potato, millet | Valley Gate (66,000) | Mizan | - | second farm, Llama |
| 47 | 11,535 | 61 | vanilla | - | Pari | - | Ice Cream Parlour |
| 48 | 12,130 | 62 | cocoa tree | - | - | golden mahseer | free prize wheel |
| 49 | 12,740 | 63 | pineapple | Buffalo Marsh (83,500) | Rahim | - | Buffalo |
| 50 | 13,375 | 64 | kale | Snow Shore (90,000) | Ishita | - | Penguin, 10 Gems |
| 51 | 14,025 | 65 | quinoa | - | - | - | snow |
| 52 | 14,700 | 66 | tea leaf, mint | Tea Hills (104,000) | Sagor | arapaima | Tea House |
| 53 | 15,390 | 67 | coffee bean tree | - | Jui | - | valley orders |
| 54 | 16,105 | 68 | ginger | Bear Wood (119,000) | - | - | Bear |
| 55 | 16,835 | 69 | cranberry | - | Parveen | - | farmhouse 4 |
| 56 | 17,590 | 70 | turmeric | - | Biplob | - | rare decorations |
| 57 | 18,365 | 71 | blackberry | - | - | moon carp | master orders |
| 58 | 19,160 | 72 | dragon fruit | Wild Plains (153,500) | Asha | - | Big cat |
| 59 | 19,980 | 73 | grape | - | Karim | - | golden tool decorations |
| 60 | - | 74 | moonflower | - | - | silver queen hilsa | farm statue, 10 Gems |

Fields is the most the player may own. Each new field costs 5 x current level Coins; the first 6 are free.

**Village projects** use spare Coins. From level 20 the player can fund optional improvements that change how Meghbari looks: a painted bridge, school garden, riverside lamps, boat parade, music stage and a clock tower. Each has 5 stages costing 2,000, 8,000, 20,000, 40,000 and 60,000 Coins. They give decorations and small scenes, never anything needed to progress.

After level 60, every 20,000 XP gives 2 Gems and a decoration token.

## 4. Main quests

Each has three tasks. Reward: XP equal to 10% of that level's requirement, 1 upgrade tool, and 20 x level Coins. Quests are never required to level up and stay open until finished. Tasks count from the quest's start, except "own" and "raise" tasks.

1. harvest 12 wheat; collect 3 eggs; plant 6 corn
2. open Mill Yard; welcome Kamal home; make 2 batches of poultry feed
3. harvest 8 alfalfa; welcome Rina home; fill 3 truck orders
4. open Baker's Corner; repair the oven; bake 3 bread
5. open Cow Meadow; buy a cow; collect 3 milk
6. harvest 12 strawberry; sell 5 items at the market; bake 3 corn muffin
7. open Dairy Lane; repair the dairy; make 3 butter
8. build the Breeding Barn; breed 1 chicken; harvest 12 oats
9. open Sheep Hill; buy 2 sheep; collect 4 wool
10. open River Bend; make 1 batch of simple bait; catch 6 fish
11. build the Kitchen; make 3 tomato soup; fill 6 orders
12. open Goat Rocks; buy 2 goats; make 3 goat cheese
13. open Whispering Wood; make 2 batches of forest feed; befriend a deer
14. open Weaver's Yard; repair the loom; make 3 wool yarn
15. plant 2 apple trees; build the River Grill; make 3 fish fry
16. open Horse Paddock; buy 2 horses; collect 4 horsehair
17. befriend a squirrel; harvest 16 flax; make 2 hazelnut cookie
18. open Orchard Grove; repair the juice press; make 4 orange juice
19. harvest 6 banana; make 3 berry smoothie; place 10 path tiles
20. breed 2 pairs at once; befriend a fox; make 2 truffle pasta
21. harvest 20 eggplant; finish 2 large orders; sell 10 fish
22. open Rabbit Dell; buy 2 rabbits; make 1 quilt
23. harvest 20 bell pepper; sell 20 market items; own an uncommon breed
24. open Rice Flats; harvest 20 rice; make 3 stuffed peppers
25. upgrade the farmhouse; befriend an owl; own 20 animals
26. harvest 20 indigo; make 3 indigo scarf; make 1 hilsa and rice
27. open Old Oak Field; clear 10 trees; harvest 20 zucchini
28. harvest 20 pumpkin; make 4 pumpkin pie; befriend a reindeer
29. harvest 24 jute; finish a weekly challenge; do 5 breedings
30. open Harvest Square; upgrade the farmhouse; make 2 grilled salmon
31. open Duck Pond; build the Sugar Mill; make 5 sugar
32. harvest 24 raspberry; make 4 toffee; finish 5 event or villager tasks
33. open Misty Falls; make 1 batch of deep bait; catch 6 deep-water fish
34. buy 2 geese; collect 4 down; make 4 beet syrup
35. open Cellar Hill; repair the cellar; make 4 strawberry jam
36. befriend a kangaroo; make 4 pickles; make 2 mustard hilsa
37. enter the county fair; harvest 24 garlic; make 4 smoked eel
38. open Camel Dunes; buy 2 camels; make 2 camel milk fudge
39. open Flower Terrace; build the Florist; make 3 rose bouquet
40. breed 3 pairs at once; make 4 tulip basket; fill 20 orders
41. build the beehive; collect 4 honeycomb; make 3 honeycomb candle
42. open Alpaca Ridge; buy 2 alpacas; collect 4 alpaca fleece
43. build the Craft Studio; make 2 alpaca sweater; own 1 rare breed
44. harvest 28 artichoke; dress a farmhand; make 3 feather hat
45. upgrade the farmhouse; harvest 28 saffron; own 50 animals
46. open Valley Gate; buy 2 llamas; make 2 mountain blanket
47. build the Ice Cream Parlour; make 4 vanilla ice cream; harvest 20 vanilla
48. harvest 6 cocoa; make 4 chocolate ice cream; catch 1 golden mahseer
49. open Buffalo Marsh; buy 2 buffalo; make 4 pineapple sundae
50. open Snow Shore; make 2 batches of cold climate feed; befriend a penguin
51. harvest 30 quinoa; collect 10 wool; fill 20 orders
52. open Tea Hills; repair the tea house; make 5 mint tea
53. harvest 6 coffee bean; make 3 coffee; fill 5 valley orders
54. open Bear Wood; befriend a bear; make 5 ginger tea
55. upgrade the farmhouse; harvest 32 cranberry; complete 1 breed collection
56. harvest 32 turmeric; make 5 turmeric milk; place a rare decoration
57. finish 3 master orders; harvest 32 blackberry; raise a farmhand to level 10
58. open Wild Plains; make 3 batches of savanna feed; befriend a big cat
59. harvest 32 grape; fill 30 orders; complete 2 breed collections
60. harvest 40 moonflower; own one epic breed; light the fortieth lantern

Up to 3 optional villager requests run beside the main quest.

## 5. First 10 minutes

The player starts with 200 Coins, 10 Gems, 12 wheat, 10 poultry feed, 6 fields and 2 chickens.

| Step | Player does | Learns |
|---|---|---|
| 1 | Drags across 6 ready wheat fields | Harvesting |
| 2 | Drags wheat seeds over the same fields | Planting |
| 3 | Feeds 2 chickens; the first eggs are ready at once | Feeding and collecting |
| 4 | Sells 1 egg at the farm gate | Selling |
| 5 | Finishes the first tasks and reaches level 2 | Leveling up |
| 6 | Opens Mill Yard, clears it and repairs the mill | Land |
| 7 | Makes poultry feed | Crafting |
| 8 | Fills the first truck order at level 3 | Orders |

Marium, the village guide, gives one short sentence per step. A glowing hand shows the gesture. Every step can be skipped and replayed from Settings.

## 6. Crops and fields

| Crop | Level | Release | Grow time | Seed cost | Sale price each | XP per field |
|---|---|---|---|---|---|---|
| wheat | 1 | 1.0 | 2m | 1 | 2 | 1 |
| corn | 1 | 1.0 | 5m | 1 | 2 | 1 |
| radish | 2 | 1.0 | 3m | 1 | 2 | 1 |
| alfalfa | 3 | 1.0 | 10m | 2 | 3 | 1 |
| carrot | 4 | 1.0 | 15m | 2 | 3 | 1 |
| lettuce | 5 | 1.0 | 12m | 2 | 3 | 1 |
| strawberry | 6 | 1.0 | 30m | 3 | 5 | 2 |
| pea | 7 | 1.0 | 20m | 3 | 5 | 1 |
| oats | 8 | 1.0 | 20m | 3 | 5 | 1 |
| turnip | 9 | 1.0 | 25m | 4 | 6 | 1 |
| tomato | 10 | 1.0 | 45m | 4 | 7 | 2 |
| onion | 10 | 1.0 | 40m | 4 | 7 | 2 |
| potato | 11 | 1.0 | 1h | 4 | 8 | 3 |
| cabbage | 12 | 1.0 | 1h15m | 5 | 10 | 3 |
| spinach | 13 | 1.0 | 25m | 5 | 7 | 1 |
| cotton | 14 | 1.0 | 2h | 5 | 13 | 5 |
| barley | 15 | 1.0 | 50m | 6 | 10 | 2 |
| broccoli | 16 | 1.0 | 1h30m | 6 | 12 | 4 |
| flax | 17 | 1.0 | 2h30m | 6 | 16 | 6 |
| blueberry | 18 | 1.0 | 3h | 7 | 19 | 7 |
| watermelon | 20 | 1.0 | 4h | 7 | 23 | 9 |
| eggplant | 21 | 1.0 | 2h | 8 | 16 | 5 |
| cauliflower | 22 | 1.0 | 3h | 8 | 20 | 7 |
| bell pepper | 23 | 1.0 | 2h | 8 | 16 | 5 |
| rice | 24 | 1.0 | 5h | 9 | 29 | 11 |
| okra | 25 | 1.0 | 1h | 9 | 13 | 3 |
| indigo | 26 | 1.0 | 6h | 9 | 33 | 13 |
| zucchini | 27 | 1.0 | 2h | 10 | 18 | 5 |
| pumpkin | 28 | 1.0 | 8h | 10 | 42 | 17 |
| jute | 29 | 1.0 | 4h | 10 | 26 | 9 |
| chickpea | 30 | 1.0 | 3h | 11 | 23 | 7 |
| sugarcane | 31 | 1.1 | 3h | 11 | 23 | 7 |
| raspberry | 32 | 1.1 | 1h30m | 11 | 17 | 4 |
| sunflower | 33 | 1.1 | 2h | 12 | 20 | 5 |
| sugar beet | 34 | 1.1 | 3h30m | 12 | 26 | 8 |
| cucumber | 35 | 1.1 | 1h | 12 | 16 | 3 |
| mustard | 36 | 1.1 | 1h30m | 13 | 19 | 4 |
| garlic | 37 | 1.1 | 4h | 13 | 29 | 9 |
| chili | 38 | 1.1 | 2h30m | 13 | 23 | 6 |
| rose | 39 | 1.1 | 6h | 14 | 38 | 13 |
| tulip | 40 | 1.1 | 5h | 14 | 34 | 11 |
| lavender | 41 | 1.1 | 8h | 14 | 46 | 17 |
| celery | 42 | 1.1 | 2h | 15 | 23 | 5 |
| asparagus | 43 | 1.1 | 5h | 15 | 35 | 11 |
| artichoke | 44 | 1.1 | 6h | 15 | 39 | 13 |
| saffron | 45 | 1.1 | 10h | 16 | 56 | 21 |
| peanut | 46 | 1.2 | 2h | 16 | 24 | 5 |
| sweet potato | 46 | 1.2 | 4h | 16 | 32 | 9 |
| millet | 46 | 1.2 | 3h | 16 | 28 | 7 |
| vanilla | 47 | 1.2 | 10h | 16 | 56 | 21 |
| pineapple | 49 | 1.2 | 12h | 17 | 65 | 25 |
| kale | 50 | 1.2 | 2h | 17 | 25 | 5 |
| quinoa | 51 | 1.2 | 5h | 18 | 38 | 11 |
| tea leaf | 52 | 1.2 | 6h | 18 | 42 | 13 |
| mint | 52 | 1.2 | 1h | 18 | 22 | 3 |
| ginger | 54 | 1.2 | 5h | 19 | 39 | 11 |
| cranberry | 55 | 1.2 | 7h | 19 | 47 | 15 |
| turmeric | 56 | 1.2 | 8h | 19 | 51 | 17 |
| blackberry | 57 | 1.2 | 4h | 20 | 36 | 9 |
| dragon fruit | 58 | 1.2 | 12h | 20 | 68 | 25 |
| grape | 59 | 1.2 | 9h | 20 | 56 | 19 |
| moonflower | 60 | 1.2 | 14h | 21 | 77 | 29 |

- One field gives 2 units per harvest. Fields can be moved for free.
- Four images per crop: seeds, sprout, growing, ready.
- Dragging a seed plants every empty field touched. Dragging the basket harvests every ready field.
- Tapping a growing crop shows its name, time left, water button and Gem cost.
- Watering is optional: once per planting, it cuts the remaining time by 20%.
- If the silo is full, harvesting stops with a message and the crop stays ready.
- With no Coins, seeds, crops or goods, the player gets 6 free wheat seeds.

## 7. Fruit trees

| Tree | Level | Regrow | Sapling cost | Fruit price each |
|---|---|---|---|---|
| apple | 15 | 4h | 300 | 22 |
| orange | 18 | 5h | 360 | 27 |
| banana | 19 | 4h | 380 | 23 |
| lemon | 20 | 6h | 400 | 31 |
| peach | 35 | 8h | 700 | 44 |
| mango | 38 | 8h | 760 | 45 |
| cocoa | 48 | 12h | 960 | 65 |
| coffee bean | 53 | 12h | 1060 | 66 |

- 4 of each type may be planted at unlock, plus 1 every 5 levels, up to 8.
- A sapling matures in twice its regrow time, then gives 3 fruits per harvest forever.

## 8. Animals

| Animal | Level | First price | Product | Time | Feed | Product price | Breeds (2 common, 2 uncommon, rare, epic) |
|---|---|---|---|---|---|---|---|
| chicken | 1 | 30 | egg | 20m | poultry feed | 10 | Leghorn, Rhode Island Red, Plymouth Rock, Sussex, Silkie, Ayam Cemani |
| cow | 5 | 150 | milk | 1h | livestock feed | 25 | Holstein, Jersey, Brown Swiss, Ayrshire, Red Chittagong, Highland |
| sheep | 9 | 270 | wool | 2h | herd feed | 45 | Merino, Suffolk, Dorset, Texel, Jacob, Valais Blacknose |
| goat | 12 | 360 | goat milk | 1h30m | herd feed | 35 | Saanen, Alpine, Nubian, Boer, Black Bengal, Nigerian Dwarf |
| horse | 16 | 480 | horsehair | 2h30m | livestock feed | 60 | Quarter Horse, Morgan, Appaloosa, Clydesdale, Friesian, Akhal-Teke |
| rabbit | 22 | 660 | angora wool | 3h | rabbit feed | 70 | English Angora, French Angora, Satin Angora, German Angora, Giant Angora, Jersey Wooly |
| duck | 31 | 930 | feather | 2h | poultry feed | 50 | Pekin, Khaki Campbell, Rouen, Indian Runner, Cayuga, Crested |
| goose | 34 | 1020 | down | 4h | poultry feed | 95 | Embden, Toulouse, Chinese, African, Pilgrim, Sebastopol |
| camel | 38 | 1140 | camel milk | 4h | savanna feed | 120 | Bikaneri, Jaisalmeri, Kachchhi, Majaheem, Bactrian, Kalmyk |
| alpaca | 42 | 1260 | alpaca fleece | 6h | herd feed | 140 | Huacaya White, Huacaya Fawn, Huacaya Brown, Huacaya Black, Suri White, Suri Rose Grey |
| llama | 46 | 1380 | llama wool | 6h | herd feed | 145 | Classic, Medium, Woolly, Silky, Argentine, Suri |
| buffalo | 49 | 1470 | buffalo milk | 3h | livestock feed | 80 | Murrah, Nili-Ravi, Surti, Jafarabadi, Mehsana, Mediterranean |

- **Beehive:** level 41, in Flower Terrace. One honeycomb every 4h, price 90, no feed.
- Each further animal of a type costs 10% more. The first 2 chickens are free.
- A home holds 4, plus 2 for every 5 levels after unlock, up to 12.
- The first common breed is sold at unlock, the second 3 levels later. The rest come from breeding.
- Cycle: hungry > eating > product ready > collect. One feed gives one product. A hungry animal simply waits.
- Chance of double product: common 0%, uncommon 10%, rare 25%, epic 50%.
- Collecting gives XP equal to the product price / 10, rounded up. Petting gives 1 XP once a day.
- Spare animals can rest in a storage pasture and are never lost.

### Breeding

1. Pick two adults of the same type. Cost: 10 x the animal's unlock level.
2. One parent is chosen at random as the base.
3. Result: 70% the base parent's breed, 25% one tier up, 5% two tiers up, never above epic. If a tier has two breeds, pick one at random.
4. After 8 tries without an upgrade, the next baby is upgraded if a higher tier exists.
5. Time by result: common 1h, uncommon 4h, rare 12h, epic 24h.
6. The baby needs 3 feedings at least 1h apart. If its home is full, it waits in the Breeding Barn.

Breeding pairs at once: 1 at level 8, 2 at level 20, 3 at level 40. Parents still give products.

First discovery XP: common 20, uncommon 50, rare 150, epic 400. Finding 3 breeds of a type gives 5 Gems; all 6 gives 20 Gems and a decoration.

### Special animals

They unlock alongside normal animals and give goods the same way: feed, wait, collect, then use the goods in recipes or sell them.

| Animal | Level | Home | Goods | How | Time | Feed | Price | Types, in order |
|---|---|---|---|---|---|---|---|---|
| deer | 13 | Whispering Wood | shed antler | sheds it naturally | 4h | forest feed | 80 | Spotted, Fallow, Sika, Red |
| squirrel | 17 | Whispering Wood | hazelnut | shares its store | 2h | forest feed | 50 | Grey, Red, Fox, Black Giant |
| fox | 20 | Whispering Wood | truffle | digs it up | 4h | forest feed | 90 | Red, Silver, Fennec, Arctic |
| owl | 25 | Whispering Wood | silver feather | moults it | 6h | forest feed | 110 | Barn, Tawny, Great Horned, Snowy |
| reindeer | 28 | Old Oak Field | reindeer milk | gives milk | 3h | cold climate feed | 85 | Forest, Tundra, Mountain, Svalbard |
| kangaroo | 36 | Old Oak Field | wild lime | finds them | 3h | savanna feed | 90 | Eastern Grey, Red, Antilopine, Tree |
| penguin | 50 | Snow Shore | smooth pebble | brings it as a gift | 6h | cold climate feed | 150 | Gentoo, Adelie, Rockhopper, Emperor |
| bear | 54 | Bear Wood | wild honey | leads you to it | 5h | forest feed | 140 | Black, Brown, Sun, Polar |
| big cat | 58 | Wild Plains | golden whisker | sheds it naturally | 8h | savanna feed | 220 | Cheetah, Leopard, Lion, Bengal Tiger |

| | Normal animals | Special animals |
|---|---|---|
| How to get them | Buy, then breed | Befriend with feed |
| How many | Up to 12 per home | 4 types, one of each |
| Breeding | Yes | No |
| Goods | Yes | Yes, usually worth more |

- The four types need 5, 10, 20 and 40 of their feed in turn. A home costs 30 x unlock level Coins.
- The second, third and fourth types have a 10%, 25% and 50% chance of double goods.
- All goods are shed, found or shared. No animal is ever harmed.
- Befriending all four types gives 15 Gems and a decoration.

## 9. River, fishing and fish market

| Water | Opens | Time per trip | Bait |
|---|---|---|---|
| shallow | 10 | 15m | simple bait |
| river | 12 | 1h | river bait |
| deep | 33 | 4h | deep bait |

| Fish | Level | Water | Rarity | Price |
|---|---|---|---|---|
| puti | 10 | shallow | common | 10 |
| tilapia | 10 | shallow | common | 16 |
| mola | 11 | shallow | common | 12 |
| crayfish | 13 | shallow | uncommon | 30 |
| climbing perch | 15 | shallow | uncommon | 26 |
| tengra | 17 | shallow | rare | 36 |
| rohu | 12 | river | common | 40 |
| carp | 14 | river | common | 36 |
| catla | 18 | river | common | 50 |
| crab | 19 | river | uncommon | 55 |
| pabda | 21 | river | uncommon | 62 |
| prawn | 23 | river | uncommon | 75 |
| trout | 24 | river | uncommon | 70 |
| hilsa | 26 | river | rare | 140 |
| boal | 29 | river | uncommon | 100 |
| salmon | 30 | river | rare | 130 |
| eel | 33 | deep | common | 130 |
| chitol | 35 | deep | common | 150 |
| pike | 37 | deep | uncommon | 165 |
| giant catfish | 40 | deep | uncommon | 180 |
| sturgeon | 45 | deep | rare | 300 |
| golden mahseer | 48 | deep | rare | 340 |
| arapaima | 52 | deep | rare | 420 |
| moon carp | 57 | deep | legendary | 900 |
| silver queen hilsa | 60 | deep | legendary | 1200 |

### Fishing
1. Choose a water and load 1 bait. Each trip brings back 3 fish.
2. Trips continue while the game is closed. Catches wait in the boat until collected.
3. Each fish is drawn from the unlocked fish of that water. Weights: common 60, uncommon 28, rare 10, legendary 2.
4. If the player is there when a trip ends, a well-timed tap adds 1 extra common fish. Missing the tap loses nothing.
5. After 40 trips without a new rare fish in a water, the next trip includes one. The same applies to legendary fish after 150 trips.

- Lines at once: 2 at level 10, plus 1 every 10 levels, up to 6.
- During monsoon (June to September by phone date) hilsa are three times as likely.
- First catch of each fish gives XP: common 20, uncommon 50, rare 150, legendary 400. The fish book shows weight records.
- Catching every fish in a water gives 15 Gems and a trophy.
- Collecting gives XP equal to price / 10, rounded up, per fish.

### Fish market
- Opens at level 10 beside the dock. Sells fish only: 4 baskets, 8 from level 30, up to 10 of one fish each.
- A basket sells in about 30m at full price, also while the game is closed.
- **Today's catch board:** three unlocked fish sell for 50% more, changing each calendar day.
- Fish also appear in truck orders and River Grill recipes.
- Fish are stored in the barn and never spoil.

## 10. Workshops and recipes

| Workshop | Level | Base craft time |
|---|---|---|
| Feed Mill | 2 | 5m |
| Bakery | 4 | 15m |
| Dairy | 7 | 20m |
| Kitchen | 10 | 30m |
| Textile Mill | 14 | 40m |
| River Grill | 15 | 30m |
| Juice Bar | 18 | 20m |
| Sugar Mill | 31 | 25m |
| Preserves | 35 | 1h |
| Florist | 39 | 45m |
| Craft Studio | 43 | 2h |
| Ice Cream Parlour | 47 | 1h |
| Tea House | 52 | 30m |

| Recipe | Workshop | Level | Ingredients | Makes | Time | Price each | XP |
|---|---|---|---|---|---|---|---|
| poultry feed | feed mill | 2 | 2 wheat, 1 corn | 3 | 5m | 3 | 1 |
| livestock feed | feed mill | 3 | 2 corn, 1 alfalfa | 3 | 5m | 4 | 2 |
| herd feed | feed mill | 8 | 2 alfalfa, 1 oats | 3 | 5m | 6 | 2 |
| rabbit feed | feed mill | 4 | 2 carrot, 1 alfalfa | 3 | 5m | 5 | 2 |
| forest feed | feed mill | 13 | 2 cabbage, 1 carrot | 3 | 5m | 11 | 4 |
| cold climate feed | feed mill | 28 | 2 oats, 1 turnip | 3 | 5m | 8 | 3 |
| savanna feed | feed mill | 36 | 2 zucchini, 1 lettuce | 3 | 5m | 18 | 6 |
| simple bait | feed mill | 10 | 1 wheat, 1 corn | 3 | 5m | 3 | 1 |
| river bait | feed mill | 12 | 2 corn, 1 egg | 3 | 5m | 7 | 3 |
| deep bait | feed mill | 33 | 1 river bait, 1 onion | 3 | 7m | 7 | 3 |
| bread | bakery | 4 | 3 wheat | 1 | 15m | 15 | 2 |
| corn muffin | bakery | 4 | 2 corn, 1 egg | 1 | 15m | 26 | 3 |
| carrot cake | bakery | 4 | 2 carrot, 2 wheat, 2 egg | 1 | 15m | 46 | 5 |
| strawberry tart | bakery | 7 | 2 strawberry, 2 wheat, 1 butter | 1 | 22m | 127 | 13 |
| pumpkin pie | bakery | 28 | 2 pumpkin, 2 wheat, 2 egg | 1 | 15m | 148 | 15 |
| hazelnut cookie | bakery | 17 | 2 hazelnut, 2 wheat, 1 egg | 1 | 15m | 156 | 16 |
| barley loaf | bakery | 15 | 3 barley | 1 | 15m | 46 | 5 |
| millet flatbread | bakery | 46 | 3 millet | 1 | 15m | 117 | 12 |
| sweet potato pie | bakery | 46 | 2 sweet potato, 2 wheat, 1 egg | 1 | 15m | 109 | 11 |
| honey cake | bakery | 54 | 1 wild honey, 2 wheat, 2 egg | 1 | 15m | 221 | 23 |
| butter | dairy | 7 | 2 milk | 1 | 20m | 75 | 8 |
| cheese | dairy | 7 | 3 milk | 1 | 20m | 108 | 11 |
| cream | dairy | 7 | 1 milk | 1 | 20m | 42 | 5 |
| goat cheese | dairy | 12 | 2 goat milk | 1 | 20m | 101 | 11 |
| strawberry yogurt | dairy | 7 | 1 milk, 2 strawberry | 1 | 20m | 56 | 6 |
| reindeer cheese | dairy | 28 | 2 reindeer milk | 1 | 20m | 231 | 24 |
| camel milk fudge | dairy | 38 | 2 camel milk, 1 sugar | 1 | 30m | 421 | 43 |
| tomato soup | kitchen | 10 | 3 tomato, 1 onion | 1 | 30m | 51 | 6 |
| potato salad | kitchen | 13 | 2 potato, 1 egg, 2 spinach | 1 | 30m | 67 | 7 |
| vegetable stew | kitchen | 12 | 2 carrot, 2 potato, 2 cabbage | 1 | 30m | 70 | 7 |
| spinach omelette | kitchen | 13 | 3 egg, 1 cheese, 2 spinach | 1 | 45m | 220 | 22 |
| truffle pasta | kitchen | 20 | 1 truffle, 3 wheat, 1 cheese | 1 | 45m | 288 | 29 |
| stuffed peppers | kitchen | 24 | 2 bell pepper, 2 rice, 1 onion | 1 | 30m | 141 | 15 |
| wool yarn | textile mill | 14 | 2 wool | 1 | 40m | 137 | 14 |
| cotton cloth | textile mill | 14 | 3 cotton | 1 | 40m | 71 | 8 |
| linen | textile mill | 17 | 3 flax | 1 | 40m | 82 | 9 |
| indigo scarf | textile mill | 26 | 1 wool yarn, 2 indigo | 1 | 1h | 294 | 30 |
| quilt | textile mill | 22 | 2 cotton cloth, 1 angora wool | 1 | 1h | 306 | 31 |
| buttoned vest | textile mill | 14 | 1 shed antler, 1 cotton cloth | 1 | 1h | 226 | 23 |
| horsehair rug | textile mill | 16 | 2 horsehair, 1 wool yarn | 1 | 1h | 364 | 37 |
| dream hanging | textile mill | 25 | 1 silver feather, 1 wool yarn | 1 | 1h | 351 | 36 |
| jute bag | textile mill | 29 | 3 jute | 1 | 40m | 121 | 13 |
| mountain blanket | textile mill | 46 | 2 llama wool, 1 linen | 1 | 1h | 514 | 52 |
| apple juice | juice bar | 18 | 3 apple | 1 | 20m | 96 | 10 |
| orange juice | juice bar | 18 | 3 orange | 1 | 20m | 115 | 12 |
| carrot juice | juice bar | 18 | 4 carrot | 1 | 20m | 26 | 3 |
| berry smoothie | juice bar | 19 | 2 strawberry, 2 blueberry, 1 banana | 1 | 20m | 102 | 11 |
| watermelon cooler | juice bar | 20 | 2 watermelon, 1 lemon | 1 | 20m | 110 | 11 |
| raspberry lemonade | juice bar | 32 | 2 raspberry, 1 lemon | 1 | 20m | 94 | 10 |
| wild lime cooler | juice bar | 36 | 2 wild lime, 1 sugar | 1 | 30m | 343 | 35 |
| sugar | sugar mill | 31 | 2 sugarcane | 1 | 25m | 72 | 8 |
| beet syrup | sugar mill | 34 | 3 sugar beet | 1 | 25m | 114 | 12 |
| strawberry candy | sugar mill | 31 | 2 strawberry, 1 sugar | 1 | 37m | 125 | 13 |
| toffee | sugar mill | 31 | 1 butter, 1 sugar | 1 | 37m | 210 | 21 |
| caramel apple | sugar mill | 31 | 2 apple, 1 sugar | 1 | 37m | 169 | 17 |
| strawberry jam | preserves | 35 | 3 strawberry, 1 sugar | 1 | 1h30m | 158 | 16 |
| peach jam | preserves | 35 | 3 peach, 1 sugar | 1 | 1h30m | 310 | 31 |
| pickles | preserves | 36 | 3 cucumber, 1 mustard | 1 | 1h | 117 | 12 |
| tomato sauce | preserves | 37 | 3 tomato, 1 garlic | 1 | 1h | 95 | 10 |
| mango chutney | preserves | 38 | 2 mango, 1 chili, 1 sugar | 1 | 1h30m | 286 | 29 |
| rose bouquet | florist | 39 | 3 rose | 1 | 45m | 171 | 18 |
| sunflower bunch | florist | 41 | 3 sunflower, 1 lavender | 1 | 45m | 160 | 16 |
| tulip basket | florist | 40 | 3 tulip, 1 linen | 1 | 1h7m | 273 | 28 |
| lavender sachet | florist | 41 | 2 lavender, 1 cotton cloth | 1 | 1h7m | 245 | 25 |
| honeycomb candle | florist | 41 | 1 honeycomb, 1 lavender | 1 | 45m | 199 | 20 |
| down pillow | craft studio | 43 | 2 down, 1 linen | 1 | 3h | 444 | 45 |
| alpaca sweater | craft studio | 43 | 2 alpaca fleece, 1 indigo | 1 | 2h | 467 | 47 |
| angora mittens | craft studio | 43 | 1 angora wool, 1 wool yarn | 1 | 3h | 359 | 36 |
| feather hat | craft studio | 43 | 2 feather, 1 cotton cloth | 1 | 3h | 312 | 32 |
| pebble necklace | craft studio | 50 | 2 smooth pebble, 1 linen | 1 | 3h | 587 | 59 |
| lucky charm | craft studio | 58 | 1 golden whisker, 1 silver feather, 1 cotton cloth | 1 | 3h | 611 | 62 |
| vanilla ice cream | ice cream parlour | 47 | 2 cream, 1 vanilla, 1 sugar | 1 | 1h30m | 321 | 33 |
| pineapple sundae | ice cream parlour | 49 | 1 vanilla ice cream, 1 pineapple | 1 | 1h30m | 547 | 55 |
| mango sorbet | ice cream parlour | 47 | 3 mango, 1 sugar | 1 | 1h30m | 314 | 32 |
| peanut swirl | ice cream parlour | 47 | 2 cream, 2 peanut, 1 sugar | 1 | 1h30m | 310 | 31 |
| chocolate ice cream | ice cream parlour | 48 | 2 cream, 1 cocoa, 1 sugar | 1 | 1h30m | 332 | 34 |
| milk tea | tea house | 52 | 2 tea leaf, 1 buffalo milk, 1 sugar | 1 | 45m | 329 | 33 |
| mint tea | tea house | 52 | 2 mint, 1 honeycomb | 1 | 30m | 189 | 19 |
| ginger tea | tea house | 54 | 1 tea leaf, 2 ginger | 1 | 30m | 171 | 18 |
| turmeric milk | tea house | 56 | 1 turmeric, 2 buffalo milk | 1 | 30m | 289 | 29 |
| coffee | tea house | 53 | 3 coffee bean | 1 | 30m | 272 | 28 |
| fish fry | river grill | 15 | 2 tilapia, 1 potato | 1 | 30m | 67 | 7 |
| rohu curry | river grill | 15 | 1 rohu, 2 tomato, 1 onion | 1 | 30m | 94 | 10 |
| crayfish boil | river grill | 15 | 3 crayfish, 2 corn | 1 | 30m | 137 | 14 |
| prawn curry | river grill | 24 | 2 prawn, 2 rice, 1 onion | 1 | 30m | 294 | 30 |
| hilsa and rice | river grill | 26 | 1 hilsa, 2 rice | 1 | 30m | 272 | 28 |
| grilled salmon | river grill | 30 | 1 salmon, 1 lemon | 1 | 30m | 224 | 23 |
| mustard hilsa | river grill | 36 | 1 hilsa, 2 mustard | 1 | 30m | 246 | 25 |
| smoked eel | river grill | 37 | 1 eel, 1 garlic | 1 | 30m | 222 | 23 |
| river feast | river grill | 38 | 1 chitol, 2 rice, 1 chili | 1 | 30m | 315 | 32 |

- Recipes that use another crafted item take 50% longer. The times above include this.
- Queue: 2 slots, a third 5 levels after unlock, a fourth 10 levels after. Slots 5 and 6 cost 8 and 15 Gems.
- Ingredients are taken when queued and returned if the craft is cancelled before it starts.
- Finished goods wait safely on the shelf when the barn is full.
- Mastery: 50, 150 and 400 crafts make a recipe 5%, 10% and 15% faster.
- Tapping a missing ingredient opens the place it comes from.
- Kitchen: Baker's Corner. Sugar Mill: Duck Pond. Craft Studio: Weaver's Yard. Ice Cream Parlour: Dairy Lane. River Grill: River Bend. Buildings without a repair quest cost 50 x unlock level Coins.

## 11. Orders and selling

**Truck board:** 3 orders at level 3, plus 1 every 6 levels, up to 9.
- Items per order: 1-2 types at levels 3-10, 2-3 at levels 11-30, 3-4 later.
- Amounts: crops and fruit 3-6, plus 1 per 10 levels. Other goods 1-3, or 1-2 if worth 200 or more.
- Mix: about 45% crops, 20% animal goods, 25% crafted goods, 10% fish from level 10.
- Pays item value + 20%, and XP equal to value / 8, rounded up.
- Ask only for items the player can make now. At least one order must be possible within 10 minutes.
- A skipped or finished order is replaced after 10 minutes.

| Special order | From level | Difference |
|---|---|---|
| Large | 21 | Double amounts, 1.5x reward, sure upgrade tool |
| Weekly challenge | 29 | 10 themed tasks for 5 Gems and a decoration |
| Valley | 46, regular from 53 | Goods from the second farm |
| Master | 57 | 4 crafted goods, double reward |

**Market stall:** 4 shelves at level 6, 8 at level 23, up to 10 of one item per shelf. Low price (80%) sells in about 5m, normal in 30m, high (120%) in 2h. Sales continue while the game is closed.

**Farm gate:** buys anything at 50%, at once, at any level.

## 12. Coins, Gems and storage

| | Coins | Gems |
|---|---|---|
| Earned from | Orders, both markets, quests, level-ups | Level-ups, achievements, collections, daily rewards, weekly challenge |
| Spent on | Seeds, animals, buildings, land, fields, common decorations | Almost anything: see the table below |

- Neither currency is sold for real money.

### What Gems can buy

| Purchase | Gem price |
|---|---|
| Missing Coins for anything | 1 Gem per 25 x player level Coins, rounded up |
| Finishing any timer | 1 Gem per 60 minutes left, rounded up |
| Missing ingredients, feed, bait, fish or tools | Coin value / (10 x player level), rounded up. Tools count as 100 Coins |
| A breed not yet found | Common 5, uncommon 12, rare 35, epic 90 |
| Next special animal type | The Coin value of the feed still needed, priced like missing ingredients |
| Farmhand, land, building, animal or crop up to 5 levels early | 1.5 x its normal Gem price, at least 3 |
| Workshop slots 5 and 6 | 8 and 15 |
| Special decorations and outfits | 3 to 30 |

- Gems never buy story endings, wheel spins or fair results.
- Early farmhands and land areas must still be taken in order.
- Always show the price and ask before spending. Purchases of 20 Gems or more need a second tap.
- Neither currency can go below zero.
- **Silo** holds crops and fruit. **Barn** holds everything else. Both start at 50.
- One upgrade each every 2 levels, adding 25. Upgrade N costs N planks, N nails and N / 2 bricks, rounded up.
- Rewards that do not fit wait in the mailbox forever.
- If a tool is needed and has not dropped in 5 chances, the next chance gives it.

## 13. The forty farmhands

They unlock strictly in order. Each costs Coins, or the matching Gems, and lights one lantern.

| No. | Level | Name | Job | Cost | Story note |
|---|---|---|---|---|---|
| 1 | 2 | Kamal | Lumberjack | 50 | Heard the mill turning and followed the sound home |
| 2 | 3 | Rina | Grower | 75 | Kept a pocket of Meghbari soil through every move |
| 3 | 4 | Abdul | Cook | 100 | Can judge an oven by its smell |
| 4 | 5 | Shefali | Animal keeper | 125 | Names every calf after a cloud |
| 5 | 7 | Tomas | Cook | 175 | Makes cheese and terrible jokes |
| 6 | 8 | Nadia | Animal keeper | 200 | Once carried twelve hens out of the flood in one basket |
| 7 | 10 | Jahid | Fisher | 250 | Talks to the river, and swears it answers |
| 8 | 11 | Bela | Grower | 275 | Plants in spirals because rows make her sad |
| 9 | 13 | Arun | Ranger | 325 | Can sit so still that birds land on him |
| 10 | 14 | Hasna | Tailor | 350 | Has not forgiven Moyna for the needle |
| 11 | 16 | Yusuf | Animal keeper | 400 | Trains horses by singing slightly out of tune |
| 12 | 17 | Mina | Ranger | 425 | Draws every animal before she lets herself touch it |
| 13 | 19 | Farid | Merchant | 475 | Has never sold anything he did not like |
| 14 | 20 | Ruma | Fisher | 500 | The first woman to captain a boat on the Rupali |
| 15 | 22 | Moyna | Tailor | 550 | Still has Hasna's needle |
| 16 | 23 | Oli | Grower | 575 | The youngest farmhand, and the first awake |
| 17 | 25 | Salma | Merchant | 625 | Remembers every debt and forgives most of them |
| 18 | 26 | Dipu | Tailor | 650 | Sews pockets into everything |
| 19 | 28 | Leela | Ranger | 700 | Walks the wood at night without a lamp |
| 20 | 29 | Babul | Lumberjack | 725 | Plants two trees for each one he cuts |
| 21 | 31 | Kusum | Cook | 775 | Turned sugar into a career and then a legend |
| 22 | 32 | Nasir | Fisher | 800 | Fell into Misty Falls once and went back for his hat |
| 23 | 34 | Rosa | Animal keeper | 850 | Raised geese that guard better than dogs |
| 24 | 35 | Imran | Cook | 875 | Keeps a recipe book with no measurements in it |
| 25 | 37 | Zoya | Merchant | 925 | Came with the camels and stayed for the company |
| 26 | 38 | Hamid | Animal keeper | 950 | Crossed a desert with one camel and no map |
| 27 | 40 | Tara | Grower | 1000 | Can name a flower with her eyes closed |
| 28 | 41 | Gopal | Lumberjack | 1025 | Built the first beehive, and was chased by it |
| 29 | 43 | Anika | Tailor | 1075 | Left a city workshop to sew by daylight |
| 30 | 44 | Noor | Ranger | 1100 | Listens to owls and reports what they say |
| 31 | 46 | Mizan | Lumberjack | 1150 | Cut the stairs into the valley pass by hand |
| 32 | 47 | Pari | Cook | 1175 | Believes ice cream is a breakfast food |
| 33 | 49 | Rahim | Merchant | 1225 | Knows the price of everything in nine markets |
| 34 | 50 | Ishita | Ranger | 1250 | Followed the penguins to see where they went |
| 35 | 52 | Sagor | Fisher | 1300 | Named after the sea, and seasick on it |
| 36 | 53 | Jui | Grower | 1325 | Grows tea on slopes goats refuse to climb |
| 37 | 55 | Parveen | Tailor | 1375 | Spins thread so fine you find it by touch |
| 38 | 56 | Biplob | Fisher | 1400 | Has been chasing the same moon carp for thirty years |
| 39 | 58 | Asha | Merchant | 1450 | Opened a shop with one shelf and a great deal of hope |
| 40 | 59 | Karim | Lumberjack | 1475 | Hung the last lantern, and is the last to light his |

| Job | What they do | Bonus while on duty |
|---|---|---|
| Lumberjack | Clears land, goes on material trips | Faster clearing and trips |
| Grower | Plants and harvests chosen fields | Chance of an extra crop |
| Cook | Food workshops | Faster crafting |
| Animal keeper | Feeds and collects from normal animals | Faster products |
| Fisher | Loads bait and collects catches | Shorter trips |
| Ranger | Feeds and collects from special animals | Faster goods |
| Tailor | Cloth, flower and craft workshops | Faster crafting |
| Merchant | Fills shelves and market baskets | Better sale price |

- **On duty:** 2 farmhands at level 2, plus 1 every 4 levels, up to 16. The rest stroll, chat and rest at home. They can be swapped at any time.
- **Farmhand levels 1-10.** XP to next: 20 x farmhand level squared, 1 XP per task.
- **Bonus:** 1% per farmhand level. The total for one job stops at 30%.
- **Skills**, from player level 17: at farmhand level 3, one more queued task; at level 6, 10% chance of a double result; at level 10, repeats the last task while away, using stored items only.
- **Trips:** 30m gives 2 materials, 2h gives 5, 8h gives 12.
- Before the first lumberjack is hired, Marium clears land for the player.
- Each farmhand has a home on the farm map, one favourite food and a short personal request at farmhand level 5.

## 14. Weather, events and extras

**Weather** changes every 4h from a saved schedule, so the forecast is always right.

| Weather | From level | Chance | Effect |
|---|---|---|---|
| Sun | 11 | 50% | Fruit trees 10% faster |
| Rain | 11 | 30% | Waters every field |
| Cloudy | 11 | the rest | None |
| Storm | 36 | 5% | Leaves 5-10 wood |
| Rainbow | 40 | after 1 in 5 rains, for 1h | Doubles the chance of a tier upgrade in breeding |
| Snow | 51 | 5% | Doubles wool from sheep, alpacas and llamas |

**Seasonal events, from level 32.** Eight a year, two weeks each, chosen by phone date: Bangla New Year, mango season, monsoon, animal week, flowers, harvest, pumpkins, winter. Tasks give tickets for decorations. Missed rewards return next year. Spare tickets convert to 10 Coins each.

**County fair, from level 37.** Weekly, against 5 computer farms of similar strength: best crop, best animal, best catch. Everyone gets a reward.

**Daily rewards, from level 4.** 100 Coins, 5 seeds, 1 tool, 200 Coins, 2 tools, 300 Coins, 3 Gems, then repeat. Missing a day does not reset it. Once per calendar day, and never for a date earlier than the last claim.

**Achievements, from level 5.** Three stages giving 1, 3 and 5 Gems, for crops, animals, breeding, crafting, orders, land and decorating.

**Farmhouse** at levels 25, 30, 45 and 55 costs 200 x level Coins and adds 1 market shelf, 1 truck order, 1 lumberjack trip at a time, and 1 breeding pair, in that order.

**Free wheel, from level 48.** One spin a day. Spins are never sold.

**Second farm, from level 46.** Own land and scenery. Shares currency, storage, farmhands and the field limit. Travel is instant.

**Pets, from level 34.** Cat, dog and parrot. They follow the player's taps and find 1 small gift a day.

## 15. Screens

| Screen | Must contain |
|---|---|
| Farm | Coins, Gems, level bar at top; quest button left; shop, orders and collection at bottom |
| Seed picker | Unlocked crops in a curved tray, owned amount, grow time, cost |
| Workshop | Recipes, ingredient counts (have / need), queue, shelf |
| Orders | Board of cards with items, reward, tick when ready, skip |
| Market | Shelves, amount, three price choices, time left |
| Breeding | Two parents, chances for each tier, tries until sure upgrade, time |
| Collection | Breeds, special animals and fish; shadows for unknown ones; rewards |
| River | Waters, lines, bait, boat catch, fish book |
| Fish market | Baskets, today's catch board, time left |
| Farmhands | All forty in order, on-duty slots, levels, next to unlock |
| Letters | Chapters, Nanu's letters, keepsakes |
| Shop | Animals, buildings, trees, decorations; locked items show their level |
| Storage | Items, space, upgrade needs |
| Quests | Main quest, villager requests, "Show me" button |
| Settings | Language, music, sound, quality, reminders, backup, replay tutorial |

- Touch targets at least 48dp. Main actions within thumb reach.
- Text at least 14sp. Never use colour alone to show a state.
- Back button closes the top panel, and asks before leaving the game.
- Every empty screen says what to do next.

## 16. Look, sound and feel

- One light direction: top left. Soft shadows painted into sprites. Tile size 128 x 64 at 1x.
- Art sizes 1x, 1.5x and 2x for Low, Medium and High quality.
- Frames: animals idle 8, walk 8, eat 8, happy 6; farmhands walk 8, work 8; buildings working 6.
- A tap must react within 100 ms. Harvested items fly to storage in 0.5s; Coins count up in 0.4s.
- Harvesting a row plays rising notes. Level-up, rare breed and area completion get a special moment under 3s, skippable.
- Sounds: plant, water, harvest, each animal, each workshop, coin, gem, level up, error, tap. Music: day, evening, rain, event.
- Reduced motion option: no camera shake, fewer particles.

## 17. Saving and time

- Save after every action, plus two rotating backups. Write to a new file, check it, then replace the old one.
- Each save has a version and a checksum. If it is damaged, load the newest good backup and tell the player.
- Older saves must always load. Keep one sample save from every release as a test.
- Store when each task started and how long it needs. Never count seconds in the background.
- If the clock moves backwards, pause timers until it passes the last seen time by normal play, or continue from the last seen time after a restart. Never remove anything.
- Backup export and import use the phone's file picker. Importing asks before replacing.

**Reminders** are local, off until the player agrees, at most 3 a day, none from 22:00 to 08:00: crops ready, animals ready, crafts finished.

## 18. Performance limits

| | Limit |
|---|---|
| Frame rate | 30 fps or more on Low, 60 fps target on Medium and High |
| Memory | Under 350 MB in total |
| Cold start | Under 5 seconds on the test phone |
| Download | Under 150 MB |
| Saving | Never delays a frame noticeably |
| 30 minutes of play | No crash, no steady memory growth |

## 19. Required automatic tests

1. Every level unlocks a crop or tree and more fields.
2. Every ingredient, feed and quest task is possible at its level.
3. Orders never ask for locked items or items from closed areas.
4. Clearing an area gives enough to repair it.
5. Full storage, cancelled crafts and app restarts never lose items.
6. A player with nothing can recover.
7. Growth, crafting, market, breeding and weather are right after 1 minute, 8 hours and 30 days away.
8. Breeding results match the stated chances over 100,000 tries.
9. Damaged, old and missing save files are handled.
10. Farmhands unlock in order, and no purchase skips one.
11. Catch results match the stated weights over 100,000 trips.
12. No Gem purchase can make a balance negative or skip a confirmation.
13. The final Android manifest has no internet permission.
14. Every text exists in Bangla and English.

## 20. Release 1.0 is ready when

- Levels 1-30 can be finished in airplane mode.
- All tests pass and the GitHub build is green.
- The cheapest test phone meets section 18.
- Five new players finish the tutorial without help.
- No placeholder art or sound remains.
