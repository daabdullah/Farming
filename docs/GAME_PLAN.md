# Game Plan

Original offline 2D isometric farming game for Android. 60 levels, 40 crops, 8 trees, 20 animal types, 104 breeds, 12 workshops, 63 recipes. Numbers are starting values to tune in testing. Technology rules are in CLAUDE.md.

## Releases
- 1.0, levels 1-30: 20 crops, 4 trees, 6 animals (36 breeds), 6 workshops, 30 recipes
- 1.1, levels 31-45: 11 crops, 2 trees, 8 animals (40 breeds), 4 workshops, 20 recipes
- 1.2, levels 46-60: 9 crops, 2 trees, 6 animals (28 breeds), 2 workshops, 13 recipes

## Features
1.0: drag to plant, water and harvest; feed, collect, breed and raise animals; workshop queues; truck orders; villager quests; market stall with computer buyers; farmhands; sun, rain and 3-day forecast; barn, silo, land expansion, decorations; collection book; achievements; daily rewards; tutorial; Bangla and English; optional offline reminders when crops or products are ready; autosave and backup file.
1.1: wildlife sanctuary, beehive, storms, rainbows, seasonal events by phone date, county fair against computer farms, farmhand outfits, farm pets.
1.2: exotic animals, second farm area, snow, prize wheel without real money.

## Crops (level, grow time)
1.0: wheat 1, 2m; corn 1, 5m; alfalfa 3, 10m; carrot 4, 15m; strawberry 6, 30m; oats 8, 20m; tomato 10, 45m; onion 10, 40m; potato 11, 1h; cabbage 12, 1h15m; spinach 13, 25m; cotton 14, 2h; barley 15, 50m; flax 17, 2h30m; blueberry 18, 3h; watermelon 20, 4h; bell pepper 23, 2h; rice 24, 5h; indigo 26, 6h; pumpkin 28, 8h
1.1: sugarcane 31, 3h; raspberry 32, 1h30m; sunflower 33, 2h; sugar beet 34, 3h30m; cucumber 35, 1h; mustard 36, 1h30m; garlic 37, 4h; chili 38, 2h30m; rose 39, 6h; tulip 40, 5h; lavender 41, 8h
1.2: peanut 46, 2h; sweet potato 46, 4h; millet 46, 3h; vanilla 47, 10h; pineapple 49, 12h; tea leaf 52, 6h; mint 52, 1h; ginger 54, 5h; turmeric 56, 8h

## Trees (level, regrow time)
1.0: apple 15, 4h; orange 18, 5h; banana 19, 4h; lemon 20, 6h
1.1: peach 35, 8h; mango 38, 8h
1.2: cocoa 48, 12h; coffee 53, 12h

## Farm animals (level; product, time; feed; breeds)
Breed order is 2 common, 2 uncommon, 1 rare, 1 epic.
- Chicken 1; egg, 20m; poultry; Leghorn, Rhode Island Red, Plymouth Rock, Sussex, Silkie, Ayam Cemani
- Cow 5; milk, 1h; large livestock; Holstein, Jersey, Brown Swiss, Ayrshire, Red Chittagong, Highland
- Sheep 9; wool, 2h; small herd; Merino, Suffolk, Dorset, Texel, Jacob, Valais Blacknose
- Goat 12; goat milk, 1h30m; small herd; Saanen, Alpine, Nubian, Boer, Black Bengal, Nigerian Dwarf
- Pig 16; truffle, 4h; pig; Yorkshire, Duroc, Hampshire, Berkshire, Kunekune, Mangalica
- Rabbit 22; angora wool, 3h; rabbit; English Angora, French Angora, Satin Angora, German Angora, Giant Angora, Jersey Wooly
- Duck 31; feather, 2h; poultry; Pekin, Khaki Campbell, Rouen, Indian Runner, Cayuga, Crested
- Goose 34; down, 4h; poultry; Embden, Toulouse, Chinese, African, Pilgrim, Sebastopol
- Horse 38; no product, speeds up deliveries; large livestock; Quarter Horse, Morgan, Appaloosa, Clydesdale, Friesian, Akhal-Teke
- Alpaca 42; alpaca fleece, 6h; small herd; Huacaya White, Huacaya Fawn, Huacaya Brown, Huacaya Black, Suri White, Suri Rose Grey
- Llama 46; llama wool, 6h; small herd; Classic, Medium, Woolly, Silky, Argentine, Suri
- Buffalo 49; buffalo milk, 3h; large livestock; Murrah, Nili-Ravi, Surti, Jafarabadi, Mehsana, Mediterranean
Beehive building, level 41: honeycomb, 4h, no feed.
Chance of double product: common 0%, uncommon 10%, rare 25%, epic 50%.

## Sanctuary animals (attracted, not bred; visitors pay coins)
Forest feed: Fox 33 (Red, Silver, Fennec, Arctic); Deer 36 (Spotted, Fallow, Sika, Red); Squirrel 39 (Grey, Red, Fox, Black Giant); Owl 43 (Barn, Tawny, Great Horned, Snowy)
Savanna feed: Kangaroo 47 (Eastern Grey, Red, Antilopine, Tree); Big cat 58 (Cheetah, Leopard, Lion, Bengal Tiger)
Cold-climate feed: Penguin 50 (Gentoo, Adelie, Rockhopper, Emperor); Bear 54 (Black, Brown, Sun, Polar)

## Breeding
Two adults of the same animal make one baby. Pick one parent at random as the base: 70% that parent's breed, 25% one tier up, 5% two tiers up, never above epic. After 8 tries without an upgrade, the next baby is upgraded if a higher tier exists. Babies need 3 feedings to grow up. Nothing ever dies.

## Workshops and recipes
A recipe unlocks when its workshop and all its ingredients are unlocked, unless a level is shown.
- Feed Mill 2: poultry (wheat, corn); large livestock (corn, alfalfa); small herd (alfalfa, oats); pig (barley, corn); rabbit (carrot, alfalfa); forest, level 33 (raspberry, sunflower); savanna, level 46 (sweet potato, millet); cold-climate, level 50 (millet, peanut)
- Bakery 4: bread (wheat); corn muffin (corn, egg); carrot cake (carrot, wheat, egg); strawberry tart (strawberry, wheat, butter); pumpkin pie (pumpkin, wheat, egg)
- Dairy 7: butter (milk); cheese (milk); cream (milk); goat cheese (goat milk); strawberry yogurt (milk, strawberry)
- Kitchen 10: tomato soup (tomato, onion); potato salad (potato, egg, spinach); vegetable stew (carrot, potato, cabbage); truffle omelette (egg, cheese, truffle); stuffed peppers (bell pepper, rice, onion)
- Textile Mill 14: wool yarn (wool); cotton cloth (cotton); linen (flax); indigo scarf (wool yarn, indigo); quilt (cotton cloth, angora wool); mountain blanket, level 46 (llama wool, linen)
- Juice Bar 18: apple juice (apple); orange juice (orange); carrot juice (carrot); berry smoothie (strawberry, blueberry, banana); watermelon cooler (watermelon, lemon)
- Sugar Mill 31: sugar (sugarcane); beet syrup (sugar beet); strawberry candy (strawberry, sugar); toffee (butter, sugar); caramel apple (apple, sugar)
- Preserves 35: strawberry jam (strawberry, sugar); peach jam (peach, sugar); pickles (cucumber, mustard); tomato sauce (tomato, garlic); mango chutney (mango, chili, sugar)
- Florist 39: rose bouquet (rose); sunflower bunch (sunflower, lavender); tulip basket (tulip, linen); lavender sachet (lavender, cotton cloth); honeycomb candle (honeycomb, lavender)
- Craft Studio 43: down pillow (down, linen); alpaca sweater (alpaca fleece, indigo); angora mittens (angora wool, wool yarn); feather hat (feather, cotton cloth)
- Ice Cream Parlour 47: vanilla ice cream (cream, vanilla, sugar); pineapple sundae (vanilla ice cream, pineapple); mango sorbet (mango, sugar); peanut swirl (cream, peanut, sugar); chocolate ice cream (cream, cocoa, sugar)
- Tea House 52: milk tea (tea leaf, buffalo milk, sugar); mint tea (mint, honeycomb); ginger tea (tea leaf, ginger); turmeric milk (turmeric, buffalo milk); coffee (coffee)

## Farmhands and weather
Farmhands: grower, animal keeper, cook, lumberjack, tailor; sanctuary ranger in 1.1. Each has 10 levels with faster work, bonus items and unlocks.
Weather: rain waters crops, sun speeds fruit trees, storms give wood, snow boosts wool, rainbows raise the chance of a rare breed. Weather never destroys anything.

## Economy
- Two currencies: Coins (main) and Gems (rare). XP and upgrade tools are not currencies.
- Coins come from orders, the market stall, quests and sanctuary visitors. They buy seeds, animals, buildings, land and common decorations.
- Gems come only from level-ups, achievements, completed breed collections and daily rewards. They finish timers early and buy extra workshop slots, special decorations and outfits.
- New players start with 200 Coins, 10 Gems and 10 poultry feed. The feed is needed because the Feed Mill opens at level 2.
- Each level-up gives 2 Gems; every 10th level gives 10 instead.
- Finishing a timer early costs 1 Gem per 30 minutes left, rounded up.
- No required progress or breed may need Gems.
- There are no ads. Everything can be earned without payment. No real-money purchases in Release 1.0.
- Release 1.1 event tickets work only during their event, then convert to Coins.
- XP comes from harvesting, crafting, breeding and orders.
- Crafted goods sell for about 30% more than their ingredients.
- Barn, silo and land tools come from orders and lumberjack trips.

## Offline rules
Autosave after every action with two backup copies. Timers continue while the game is closed. If the phone clock moves backwards, timers pause and nothing is lost.

## Build order
Speed test, prototype, core systems, Release 1.0 content, testing and Play Store launch, Release 1.1, Release 1.2.
