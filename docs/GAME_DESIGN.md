# Game Design

One design document for the whole game. It replaces GAME_PLAN.md, PROGRESSION.md and SYSTEMS.md. Exact content numbers are in `content.json`; if a table here differs from that file, stop and ask.

## 1. The game

An original, cosy 2D isometric farming game for Android. The player restores an overgrown farm with the villagers, area by area.

- 60 levels, 62 crops, 8 fruit trees, 20 animal types, 104 breeds, 12 workshops, 63 recipes, 25 land areas
- Fully offline. No internet permission, no ads, no real-money purchases
- Bangla and English
- Runs well on phones with 2-3 GB RAM and 720p screens

**Rules that never change**
1. Nothing dies, withers, expires or is destroyed.
2. The player never loses items or progress because storage is full, the app closes or the clock changes.
3. Everything can be reached without spending Gems.
4. The player can always recover from having no Coins.
5. Every level unlocks a crop or tree and at least one field.

**Releases:** 1.0 is levels 1-30, 1.1 is levels 31-45, 1.2 is levels 46-60. Until a release ships, its content is hidden and XP is kept for later.

## 2. How a player progresses

Plant and feed > harvest and collect > craft > fill orders > earn Coins and XP > level up > open land > repair the building > unlock new items.

- **Short visit, 2-3 minutes:** collect, replant, feed, fill orders.
- **Long visit, 10-15 minutes:** breeding, land clearing, crafting plans, decorating.

### Expected pace

These results come from a simplified simulation with no Gems used. It leaves out breeding costs, decorations, farmhouse upgrades and the sanctuary, so real play will differ.

| Player | Visits a day | Level 5 | Level 10 | Level 20 | Level 30 | Level 45 | Level 60 |
|---|---|---|---|---|---|---|---|
| light | 2 | day 3 | day 9 | day 27 | day 47 | day 92 | day 168 |
| casual | 3 | day 2 | day 6 | day 18 | day 32 | day 63 | day 113 |
| active | 8 | day 1 | day 3 | day 8 | day 15 | day 34 | day 66 |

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

| Level | XP to next | Fields | New crop or tree | New area (Coins) | Other unlocks |
|---|---|---|---|---|---|
| 1 | 10 | 6 | wheat, corn | - | Chicken, villager quests |
| 2 | 20 | 8 | radish | Mill Yard (100) | Feed Mill |
| 3 | 45 | 10 | alfalfa | - | truck orders, grower |
| 4 | 70 | 12 | carrot | Baker's Corner (400) | Bakery, daily rewards |
| 5 | 105 | 14 | lettuce | Cow Meadow (620) | Cow, lumberjack, achievements |
| 6 | 145 | 16 | strawberry | - | market stall |
| 7 | 195 | 18 | pea | Dairy Lane (1,220) | Dairy |
| 8 | 250 | 20 | oats | - | Breeding Barn, collection book, animal keeper |
| 9 | 315 | 22 | turnip | Sheep Hill (2,020) | Sheep |
| 10 | 390 | 24 | tomato, onion | - | Kitchen, cook, 10 Gems |
| 11 | 470 | 25 | potato | - | weather and forecast |
| 12 | 560 | 26 | cabbage | Goat Rocks (3,600) | Goat |
| 13 | 660 | 27 | spinach | - | special decorations |
| 14 | 770 | 28 | cotton | Weaver's Yard (4,900) | Textile Mill, tailor |
| 15 | 885 | 29 | barley, apple tree | - | fruit trees |
| 16 | 1,010 | 30 | broccoli | Pig Hollow (6,400) | Pig |
| 17 | 1,150 | 31 | flax | - | farmhand skills |
| 18 | 1,295 | 32 | blueberry, orange tree | Orchard Grove (8,100) | Juice Bar |
| 19 | 1,450 | 33 | banana tree | - | paths and fences |
| 20 | 1,620 | 34 | watermelon, lemon tree | - | 2nd breeding pair, 10 Gems |
| 21 | 1,800 | 35 | eggplant | - | large orders |
| 22 | 1,990 | 36 | cauliflower | Rabbit Dell (12,100) | Rabbit |
| 23 | 2,190 | 37 | bell pepper | - | more market shelves |
| 24 | 2,400 | 38 | rice | Rice Flats (14,400) | - |
| 25 | 2,625 | 39 | okra | - | farmhouse 1 |
| 26 | 2,860 | 40 | indigo | - | barn styles |
| 27 | 3,110 | 41 | zucchini | Old Oak Field (18,200) | - |
| 28 | 3,370 | 42 | pumpkin | - | autumn decorations |
| 29 | 3,645 | 43 | jute | - | weekly challenge |
| 30 | 3,930 | 44 | chickpea | Harvest Square (22,500) | farmhouse 2, 10 Gems |
| 31 | 4,230 | 45 | sugarcane | Duck Pond (25,000) | Duck, Sugar Mill |
| 32 | 4,545 | 46 | raspberry | - | seasonal events |
| 33 | 4,870 | 47 | sunflower | Forest Edge (30,000) | sanctuary, Fox, ranger |
| 34 | 5,210 | 48 | sugar beet | - | Goose, farm pets |
| 35 | 5,565 | 49 | cucumber, peach tree | Cellar Hill (35,500) | Preserves |
| 36 | 5,935 | 50 | mustard | - | Deer, storms |
| 37 | 6,320 | 51 | garlic | - | county fair |
| 38 | 6,715 | 52 | chili, mango tree | Horse Paddock (45,500) | Horse |
| 39 | 7,130 | 53 | rose | Flower Terrace (49,500) | Florist, Squirrel |
| 40 | 7,560 | 54 | tulip | - | rainbows, 3rd breeding pair, 10 Gems |
| 41 | 8,005 | 55 | lavender | - | beehive |
| 42 | 8,465 | 56 | celery | Alpaca Ridge (61,500) | Alpaca |
| 43 | 8,940 | 57 | asparagus | - | Craft Studio, Owl |
| 44 | 9,435 | 58 | artichoke | - | farmhand outfits |
| 45 | 9,945 | 59 | saffron | - | farmhouse 3 |
| 46 | 10,470 | 60 | peanut, sweet potato, millet | Valley Gate (81,000) | second farm, Llama |
| 47 | 11,015 | 61 | vanilla | - | Ice Cream Parlour, Kangaroo |
| 48 | 11,575 | 62 | cocoa tree | - | free prize wheel |
| 49 | 12,155 | 63 | pineapple | Buffalo Marsh (98,000) | Buffalo |
| 50 | 12,750 | 64 | kale | Snow Shore (104,000) | Penguin, 10 Gems |
| 51 | 13,365 | 65 | quinoa | - | snow |
| 52 | 13,995 | 66 | tea leaf, mint | Tea Hills (117,000) | Tea House |
| 53 | 14,645 | 67 | coffee bean tree | - | valley orders |
| 54 | 15,315 | 68 | ginger | Bear Wood (131,000) | Bear |
| 55 | 16,005 | 69 | cranberry | - | farmhouse 4 |
| 56 | 16,715 | 70 | turmeric | - | rare decorations |
| 57 | 17,440 | 71 | blackberry | - | master orders |
| 58 | 18,185 | 72 | dragon fruit | Wild Plains (162,500) | Big cat |
| 59 | 18,955 | 73 | grape | - | golden tool decorations |
| 60 | - | 74 | moonflower | - | farm statue, 10 Gems |

Fields is the most the player may own. Each new field costs 10 x current level Coins; the first 6 are free.

After level 60, every 20,000 XP gives 2 Gems and a decoration token.

## 4. Main quests

Each has three tasks. Reward: XP equal to 10% of that level's requirement, 1 upgrade tool, and 20 x level Coins. Quests are never required to level up and stay open until finished. Tasks count from the quest's start, except "own" and "raise" tasks.

1. harvest 12 wheat; collect 3 eggs; plant 6 corn
2. open Mill Yard; repair the mill; make 2 batches of poultry feed
3. harvest 8 alfalfa; hire the grower; fill 3 truck orders
4. open Baker's Corner; repair the oven; bake 3 bread
5. open Cow Meadow; buy a cow; collect 3 milk
6. harvest 12 strawberry; sell 5 items at the market; bake 3 corn muffin
7. open Dairy Lane; repair the dairy; make 3 butter
8. build the Breeding Barn; breed 1 chicken; harvest 12 oats
9. open Sheep Hill; buy 2 sheep; collect 4 wool
10. build the Kitchen; hire the cook; make 3 tomato soup
11. harvest 16 potato; have 10 fields watered by rain; fill 6 orders
12. open Goat Rocks; buy 2 goats; make 3 goat cheese
13. harvest 16 spinach; make 3 potato salad; place 5 decorations
14. open Weaver's Yard; repair the loom; make 3 wool yarn
15. plant 2 apple trees; harvest 6 apple; make 2 batches of pig feed
16. open Pig Hollow; buy 2 pigs; make 2 truffle omelette
17. harvest 16 flax; make 3 linen; raise a farmhand to level 3
18. open Orchard Grove; repair the juice press; make 4 orange juice
19. harvest 6 banana; make 3 berry smoothie; place 10 path tiles
20. breed 2 pairs at once; make 4 watermelon cooler; fill 10 orders
21. harvest 20 eggplant; finish 2 large orders; upgrade the barn
22. open Rabbit Dell; buy 2 rabbits; make 1 quilt
23. harvest 20 bell pepper; sell 20 market items; own an uncommon breed
24. open Rice Flats; harvest 20 rice; make 3 stuffed peppers
25. upgrade the farmhouse; harvest 20 okra; own 20 animals
26. harvest 20 indigo; make 3 indigo scarf; change the barn style
27. open Old Oak Field; clear 10 trees; harvest 20 zucchini
28. harvest 20 pumpkin; make 4 pumpkin pie; place 5 autumn decorations
29. harvest 24 jute; finish a weekly challenge; do 5 breedings
30. open Harvest Square; upgrade the farmhouse; fill 15 orders
31. open Duck Pond; build the Sugar Mill; make 5 sugar
32. harvest 24 raspberry; make 4 toffee; finish 5 event or villager tasks
33. open Forest Edge; make 2 batches of forest feed; attract a fox
34. buy 2 geese; collect 4 down; make 4 beet syrup
35. open Cellar Hill; repair the cellar; make 4 strawberry jam
36. attract a deer; make 4 pickles; collect 10 wood
37. enter the county fair; harvest 24 garlic; make 4 tomato sauce
38. open Horse Paddock; buy a horse; make 4 toffee
39. open Flower Terrace; build the Florist; make 3 rose bouquet
40. breed 3 pairs at once; make 4 tulip basket; fill 20 orders
41. build the beehive; collect 4 honeycomb; make 3 honeycomb candle
42. open Alpaca Ridge; buy 2 alpacas; collect 4 alpaca fleece
43. build the Craft Studio; make 2 alpaca sweater; attract an owl
44. harvest 28 artichoke; dress a farmhand; make 3 feather hat
45. upgrade the farmhouse; harvest 28 saffron; own 50 animals
46. open Valley Gate; buy 2 llamas; make 2 mountain blanket
47. build the Ice Cream Parlour; make 4 vanilla ice cream; attract a kangaroo
48. harvest 6 cocoa; make 4 chocolate ice cream; spin the free wheel
49. open Buffalo Marsh; buy 2 buffalo; make 4 pineapple sundae
50. open Snow Shore; make 2 batches of cold climate feed; attract a penguin
51. harvest 30 quinoa; collect 10 wool; fill 20 orders
52. open Tea Hills; repair the tea house; make 5 mint tea
53. harvest 6 coffee bean; make 3 coffee; fill 5 valley orders
54. open Bear Wood; attract a bear; make 5 ginger tea
55. upgrade the farmhouse; harvest 32 cranberry; complete 1 breed collection
56. harvest 32 turmeric; make 5 turmeric milk; place a rare decoration
57. finish 3 master orders; harvest 32 blackberry; raise a farmhand to level 10
58. open Wild Plains; make 3 batches of savanna feed; attract a big cat
59. harvest 32 grape; fill 30 orders; complete 2 breed collections
60. harvest 40 moonflower; own one epic breed; build the farm statue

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
| apple | 15 | 4h | 600 | 22 |
| orange | 18 | 5h | 720 | 27 |
| banana | 19 | 4h | 760 | 23 |
| lemon | 20 | 6h | 800 | 31 |
| peach | 35 | 8h | 1400 | 44 |
| mango | 38 | 8h | 1520 | 45 |
| cocoa | 48 | 12h | 1920 | 65 |
| coffee bean | 53 | 12h | 2120 | 66 |

- 4 of each type may be planted at unlock, plus 1 every 5 levels, up to 8.
- A sapling matures in twice its regrow time, then gives 3 fruits per harvest forever.

## 8. Animals

| Animal | Level | First price | Product | Time | Feed | Product price | Breeds (2 common, 2 uncommon, rare, epic) |
|---|---|---|---|---|---|---|---|
| chicken | 1 | 50 | egg | 20m | poultry feed | 10 | Leghorn, Rhode Island Red, Plymouth Rock, Sussex, Silkie, Ayam Cemani |
| cow | 5 | 250 | milk | 1h | livestock feed | 25 | Holstein, Jersey, Brown Swiss, Ayrshire, Red Chittagong, Highland |
| sheep | 9 | 450 | wool | 2h | herd feed | 45 | Merino, Suffolk, Dorset, Texel, Jacob, Valais Blacknose |
| goat | 12 | 600 | goat milk | 1h30m | herd feed | 35 | Saanen, Alpine, Nubian, Boer, Black Bengal, Nigerian Dwarf |
| pig | 16 | 800 | truffle | 4h | pig feed | 90 | Yorkshire, Duroc, Hampshire, Berkshire, Kunekune, Mangalica |
| rabbit | 22 | 1100 | angora wool | 3h | rabbit feed | 70 | English Angora, French Angora, Satin Angora, German Angora, Giant Angora, Jersey Wooly |
| duck | 31 | 1550 | feather | 2h | poultry feed | 50 | Pekin, Khaki Campbell, Rouen, Indian Runner, Cayuga, Crested |
| goose | 34 | 1700 | down | 4h | poultry feed | 95 | Embden, Toulouse, Chinese, African, Pilgrim, Sebastopol |
| horse | 38 | 1900 | none: speeds up deliveries | - | livestock feed | - | Quarter Horse, Morgan, Appaloosa, Clydesdale, Friesian, Akhal-Teke |
| alpaca | 42 | 2100 | alpaca fleece | 6h | herd feed | 140 | Huacaya White, Huacaya Fawn, Huacaya Brown, Huacaya Black, Suri White, Suri Rose Grey |
| llama | 46 | 2300 | llama wool | 6h | herd feed | 145 | Classic, Medium, Woolly, Silky, Argentine, Suri |
| buffalo | 49 | 2450 | buffalo milk | 3h | livestock feed | 80 | Murrah, Nili-Ravi, Surti, Jafarabadi, Mehsana, Mediterranean |

- **Beehive:** level 41, in Flower Terrace. One honeycomb every 4h, price 90, no feed.
- Each further animal of a type costs 20% more. The first 2 chickens are free.
- A home holds 4, plus 2 for every 5 levels after unlock, up to 12.
- The first common breed is sold at unlock, the second 3 levels later. The rest come from breeding.
- Cycle: hungry > eating > product ready > collect. One feed gives one product. A hungry animal simply waits.
- Chance of double product: common 0%, uncommon 10%, rare 25%, epic 50%.
- Each horse makes orders return 5% faster, up to 40%.
- Collecting gives XP equal to the product price / 10, rounded up. Petting gives 1 XP once a day.
- Spare animals can rest in a storage pasture and are never lost.

### Breeding

1. Pick two adults of the same type. Cost: 30 x the animal's unlock level.
2. One parent is chosen at random as the base.
3. Result: 70% the base parent's breed, 25% one tier up, 5% two tiers up, never above epic. If a tier has two breeds, pick one at random.
4. After 8 tries without an upgrade, the next baby is upgraded if a higher tier exists.
5. Time by result: common 1h, uncommon 4h, rare 12h, epic 24h.
6. The baby needs 3 feedings at least 1h apart. If its home is full, it waits in the Breeding Barn.

Breeding pairs at once: 1 at level 8, 2 at level 20, 3 at level 40. Parents still give products.

First discovery XP: common 20, uncommon 50, rare 150, epic 400. Finding 3 breeds of a type gives 5 Gems; all 6 gives 20 Gems and a decoration.

### Sanctuary

| Family | Level | Feed | Types, in attraction order |
|---|---|---|---|
| fox | 33 | forest feed | Red, Silver, Fennec, Arctic |
| deer | 36 | forest feed | Spotted, Fallow, Sika, Red |
| squirrel | 39 | forest feed | Grey, Red, Fox, Black Giant |
| owl | 43 | forest feed | Barn, Tawny, Great Horned, Snowy |
| kangaroo | 47 | savanna feed | Eastern Grey, Red, Antilopine, Tree |
| penguin | 50 | cold climate feed | Gentoo, Adelie, Rockhopper, Emperor |
| bear | 54 | cold climate feed | Black, Brown, Sun, Polar |
| big cat | 58 | savanna feed | Cheetah, Leopard, Lion, Bengal Tiger |

- Building a habitat costs 200 x unlock level Coins.
- The four types need 5, 10, 20 and 40 feed in turn. Sanctuary animals are not bred.
- Visitors come every 4h and pay 10 Coins for the first type, 20, 30 and 40 for the others. Up to 3 visits are stored.
- Completing a family gives 15 Gems.

## 9. Workshops and recipes

| Workshop | Level | Base craft time |
|---|---|---|
| Feed Mill | 2 | 5m |
| Bakery | 4 | 15m |
| Dairy | 7 | 20m |
| Kitchen | 10 | 30m |
| Textile Mill | 14 | 40m |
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
| pig feed | feed mill | 15 | 2 barley, 1 corn | 3 | 5m | 10 | 3 |
| rabbit feed | feed mill | 4 | 2 carrot, 1 alfalfa | 3 | 5m | 5 | 2 |
| forest feed | feed mill | 33 | 2 raspberry, 1 sunflower | 3 | 5m | 24 | 8 |
| savanna feed | feed mill | 46 | 2 sweet potato, 1 millet | 3 | 5m | 41 | 13 |
| cold climate feed | feed mill | 50 | 2 millet, 1 peanut | 3 | 5m | 36 | 11 |
| bread | bakery | 4 | 3 wheat | 1 | 15m | 15 | 2 |
| corn muffin | bakery | 4 | 2 corn, 1 egg | 1 | 15m | 26 | 3 |
| carrot cake | bakery | 4 | 2 carrot, 2 wheat, 2 egg | 1 | 15m | 46 | 5 |
| strawberry tart | bakery | 7 | 2 strawberry, 2 wheat, 1 butter | 1 | 22m | 127 | 13 |
| pumpkin pie | bakery | 28 | 2 pumpkin, 2 wheat, 2 egg | 1 | 15m | 148 | 15 |
| butter | dairy | 7 | 2 milk | 1 | 20m | 75 | 8 |
| cheese | dairy | 7 | 3 milk | 1 | 20m | 108 | 11 |
| cream | dairy | 7 | 1 milk | 1 | 20m | 42 | 5 |
| goat cheese | dairy | 12 | 2 goat milk | 1 | 20m | 101 | 11 |
| strawberry yogurt | dairy | 7 | 1 milk, 2 strawberry | 1 | 20m | 56 | 6 |
| tomato soup | kitchen | 10 | 3 tomato, 1 onion | 1 | 30m | 51 | 6 |
| potato salad | kitchen | 13 | 2 potato, 1 egg, 2 spinach | 1 | 30m | 67 | 7 |
| vegetable stew | kitchen | 12 | 2 carrot, 2 potato, 2 cabbage | 1 | 30m | 70 | 7 |
| truffle omelette | kitchen | 16 | 3 egg, 1 cheese, 1 truffle | 1 | 45m | 319 | 32 |
| stuffed peppers | kitchen | 24 | 2 bell pepper, 2 rice, 1 onion | 1 | 30m | 141 | 15 |
| wool yarn | textile mill | 14 | 2 wool | 1 | 40m | 137 | 14 |
| cotton cloth | textile mill | 14 | 3 cotton | 1 | 40m | 71 | 8 |
| linen | textile mill | 17 | 3 flax | 1 | 40m | 82 | 9 |
| indigo scarf | textile mill | 26 | 1 wool yarn, 2 indigo | 1 | 1h | 294 | 30 |
| quilt | textile mill | 22 | 2 cotton cloth, 1 angora wool | 1 | 1h | 306 | 31 |
| mountain blanket | textile mill | 46 | 2 llama wool, 1 linen | 1 | 1h | 514 | 52 |
| apple juice | juice bar | 18 | 3 apple | 1 | 20m | 96 | 10 |
| orange juice | juice bar | 18 | 3 orange | 1 | 20m | 115 | 12 |
| carrot juice | juice bar | 18 | 4 carrot | 1 | 20m | 26 | 3 |
| berry smoothie | juice bar | 19 | 2 strawberry, 2 blueberry, 1 banana | 1 | 20m | 102 | 11 |
| watermelon cooler | juice bar | 20 | 2 watermelon, 1 lemon | 1 | 20m | 110 | 11 |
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

- Recipes that use another crafted item take 50% longer. The times above include this.
- Queue: 2 slots, a third 5 levels after unlock, a fourth 10 levels after. Slots 5 and 6 cost 15 and 30 Gems.
- Ingredients are taken when queued and returned if the craft is cancelled before it starts.
- Finished goods wait safely on the shelf when the barn is full.
- Mastery: 50, 150 and 400 crafts make a recipe 5%, 10% and 15% faster.
- Tapping a missing ingredient opens the place it comes from.
- Kitchen: Baker's Corner. Sugar Mill: Duck Pond. Craft Studio: Weaver's Yard. Ice Cream Parlour: Dairy Lane. Buildings without a repair quest cost 100 x unlock level Coins.

## 10. Orders and selling

**Truck board:** 3 orders at level 3, plus 1 every 6 levels, up to 9.
- Items per order: 1-2 types at levels 3-10, 2-3 at levels 11-30, 3-4 later.
- Amounts: crops and fruit 3-6, plus 1 per 10 levels. Other goods 1-3, or 1-2 if worth 200 or more.
- Mix: about half crops, a quarter animal products, a quarter crafted goods.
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

## 11. Coins, Gems and storage

| | Coins | Gems |
|---|---|---|
| Earned from | Orders, market, quests, level-ups, visitors | Level-ups, achievements, collections, daily rewards, weekly challenge |
| Spent on | Seeds, animals, buildings, land, fields, common decorations | Finishing timers, workshop slots 5-6, special decorations, outfits |

- Finishing a timer costs 1 Gem per 30 minutes left, rounded up. Always confirm first.
- Neither currency can go below zero.
- **Silo** holds crops and fruit. **Barn** holds everything else. Both start at 50.
- One upgrade each every 2 levels, adding 25. Upgrade N costs N planks, N nails and N / 2 bricks, rounded up.
- Rewards that do not fit wait in the mailbox forever.
- If a tool is needed and has not dropped in 5 chances, the next chance gives it.

## 12. Farmhands

| Farmhand | Level | Job | Bonus per farmhand level |
|---|---|---|---|
| Grower | 3 | Plants and harvests chosen fields | 2% chance of an extra crop |
| Lumberjack | 5 | Clears land, goes on material trips | 3% faster |
| Animal keeper | 8 | Feeds and collects | 2% faster products |
| Cook | 10 | Food workshops | 2% faster crafting |
| Tailor | 14 | Cloth and craft workshops | 2% faster crafting |
| Ranger | 33 | Sanctuary | 3% more visitor Coins |

- Farmhand levels 1-10. XP to next: 20 x farmhand level squared, 1 XP per task.
- Skills open at player level 17. Farmhand level 3: one more queued task. Level 6: 10% chance of a double result. Level 10: repeats its last task while away, using stored items only.
- Lumberjack trips: 30m gives 2 materials, 2h gives 5, 8h gives 12.

## 13. Weather, events and extras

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

**County fair, from level 37.** Weekly, against 5 computer farms of similar strength: best crop, best animal, best craft. Everyone gets a reward.

**Daily rewards, from level 4.** 100 Coins, 5 seeds, 1 tool, 200 Coins, 2 tools, 300 Coins, 3 Gems, then repeat. Missing a day does not reset it. Once per calendar day, and never for a date earlier than the last claim.

**Achievements, from level 5.** Three stages giving 1, 3 and 5 Gems, for crops, animals, breeding, crafting, orders, land and decorating.

**Farmhouse** at levels 25, 30, 45 and 55 costs 500 x level Coins and adds 1 market shelf, 1 truck order, 1 lumberjack trip at a time, and 1 breeding pair, in that order.

**Free wheel, from level 48.** One spin a day. Spins are never sold.

**Second farm, from level 46.** Own land and scenery. Shares currency, storage, farmhands and the field limit. Travel is instant.

**Pets, from level 34.** Cat, dog and parrot. They follow the player's taps and find 1 small gift a day.

## 14. Screens

| Screen | Must contain |
|---|---|
| Farm | Coins, Gems, level bar at top; quest button left; shop, orders and collection at bottom |
| Seed picker | Unlocked crops in a curved tray, owned amount, grow time, cost |
| Workshop | Recipes, ingredient counts (have / need), queue, shelf |
| Orders | Board of cards with items, reward, tick when ready, skip |
| Market | Shelves, amount, three price choices, time left |
| Breeding | Two parents, chances for each tier, tries until sure upgrade, time |
| Collection | Breeds by animal, shadows for unknown ones, rewards |
| Shop | Animals, buildings, trees, decorations; locked items show their level |
| Storage | Items, space, upgrade needs |
| Quests | Main quest, villager requests, "Show me" button |
| Settings | Language, music, sound, quality, reminders, backup, replay tutorial |

- Touch targets at least 48dp. Main actions within thumb reach.
- Text at least 14sp. Never use colour alone to show a state.
- Back button closes the top panel, and asks before leaving the game.
- Every empty screen says what to do next.

## 15. Look, sound and feel

- One light direction: top left. Soft shadows painted into sprites. Tile size 128 x 64 at 1x.
- Art sizes 1x, 1.5x and 2x for Low, Medium and High quality.
- Frames: animals idle 8, walk 8, eat 8, happy 6; farmhands walk 8, work 8; buildings working 6.
- A tap must react within 100 ms. Harvested items fly to storage in 0.5s; Coins count up in 0.4s.
- Harvesting a row plays rising notes. Level-up, rare breed and area completion get a special moment under 3s, skippable.
- Sounds: plant, water, harvest, each animal, each workshop, coin, gem, level up, error, tap. Music: day, evening, rain, event.
- Reduced motion option: no camera shake, fewer particles.

## 16. Saving and time

- Save after every action, plus two rotating backups. Write to a new file, check it, then replace the old one.
- Each save has a version and a checksum. If it is damaged, load the newest good backup and tell the player.
- Older saves must always load. Keep one sample save from every release as a test.
- Store when each task started and how long it needs. Never count seconds in the background.
- If the clock moves backwards, pause timers until it passes the last seen time by normal play, or continue from the last seen time after a restart. Never remove anything.
- Backup export and import use the phone's file picker. Importing asks before replacing.

**Reminders** are local, off until the player agrees, at most 3 a day, none from 22:00 to 08:00: crops ready, animals ready, crafts finished.

## 17. Performance limits

| | Limit |
|---|---|
| Frame rate | 30 fps or more on Low, 60 fps target on Medium and High |
| Memory | Under 350 MB in total |
| Cold start | Under 5 seconds on the test phone |
| Download | Under 150 MB |
| Saving | Never delays a frame noticeably |
| 30 minutes of play | No crash, no steady memory growth |

## 18. Required automatic tests

1. Every level unlocks a crop or tree and more fields.
2. Every ingredient, feed and quest task is possible at its level.
3. Orders never ask for locked items or items from closed areas.
4. Clearing an area gives enough to repair it.
5. Full storage, cancelled crafts and app restarts never lose items.
6. A player with nothing can recover.
7. Growth, crafting, market, breeding and weather are right after 1 minute, 8 hours and 30 days away.
8. Breeding results match the stated chances over 100,000 tries.
9. Damaged, old and missing save files are handled.
10. The final Android manifest has no internet permission.
11. Every text exists in Bangla and English.

## 19. Release 1.0 is ready when

- Levels 1-30 can be finished in airplane mode.
- All tests pass and the GitHub build is green.
- The cheapest test phone meets section 17.
- Five new players finish the tutorial without help.
- No placeholder art or sound remains.
