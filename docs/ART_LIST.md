# Art list

Pictures the game needs, in the style of the four new design pictures. Sets A, B and C have arrived. The list for the other parts of levels 11 to 20 comes next.

## Rules for every picture

- One object per picture. No scene, no ground, no shadow, no text, no frame.
- Transparent PNG, or a plain background in one colour. Several objects on one sheet are fine if they do not touch each other, as in set A.
- The whole object is visible, with a little empty space on every side.
- Size: 1024 x 1024 for buildings, 512 x 512 for everything else. Larger is fine.
- Light comes from the top left.
- For single pictures, use the file name below, for example `bakery.png`. On a sheet, keep the order of the list.

**View:** buildings, vehicles, fences and crops use the same angled view as the design pictures (isometric, looking down from the front). Icons are seen from the front, slightly tilted.

**Prompt to reuse:** "[object], single object, isometric mobile farming game asset, soft painted 3D look, rich detail, warm colours, light from the top left, no ground, no shadow, no text, plain solid #FF00FF background, whole object visible". For icons, use "game icon, front view" instead of "isometric".

Give the generator one of the design pictures as a style reference each time, so everything matches.

## Set A: received and in the game (41 pictures)

`tree_pine` was drawn as a round tree. A real pine tree is still welcome.

**Buildings (6):** `feed_mill`, `bakery`, `barn`, `market` (stall without people), `coop`, `hen_house` (a second, smaller coop)

**Farm objects (10):** `tractor`, `truck`, `fence_left` and `fence_right` (one straight piece running each way), `tree_1`, `tree_2`, `tree_pine`, `bush`, `hay_bales`, `sunflowers`

**Crops on the field (6):** `wheat_young`, `wheat_half`, `wheat_ripe`, `corn_young`, `corn_half`, `corn_ripe`. Each is a dense diamond-shaped patch of plants, twice as wide as it is deep, without soil or fence.

**Animals (4):** `hen_white`, `hen_brown`, `rooster`, `chick`. Standing, seen from the side, facing left.

**People (2):** `farmer_man`, `farmer_woman`. Standing, whole body, turned slightly to the left.

**Icons (13):** `icon_wheat`, `icon_corn`, `icon_egg`, `icon_poultry_feed` (sack), `icon_bread`, `icon_corn_muffin`, `icon_coin` (star or leaf on it, no money sign), `icon_gem`, `icon_shovel`, `icon_watering_can`, `icon_sickle`, `icon_lock`, `icon_storage` (crate)

## Set B: received (70 pictures), for levels 2 to 10

All pieces are cut out and stored in `tools/parts`. The ten crops are in the game. The other pictures wait for the feature that needs them.

`radish`, `carrot`, `lettuce`, `turnip`, `onion` and `pea` arrived with the same picture for half and ripe. The half-grown version was made from the ripe one: roots hidden, or the plants smaller.

**Crop icons (10):** `icon_radish`, `icon_alfalfa`, `icon_carrot`, `icon_lettuce`, `icon_strawberry`, `icon_pea`, `icon_oats`, `icon_turnip`, `icon_tomato`, `icon_onion`

**Crops on the field (20):** the same ten, each as `_half` and `_ripe`, for example `radish_half` and `radish_ripe`. They share one young plant.

**Animals (4):** `cow_holstein`, `cow_jersey`, `sheep_merino`, `sheep_suffolk`

**Buildings and places (9):** `dairy`, `kitchen`, `breeding_barn`, `cow_shed`, `sheep_shed`, `order_board` (empty board), `mailbox`, `dock`, `banyan_tree` (large, with unlit lanterns)

**Goods (13):** `icon_milk`, `icon_wool`, `icon_livestock_feed`, `icon_herd_feed`, `icon_rabbit_feed`, `icon_simple_bait`, `icon_carrot_cake`, `icon_strawberry_tart`, `icon_butter`, `icon_cheese`, `icon_cream`, `icon_strawberry_yogurt`, `icon_tomato_soup`

**Fish (2):** `icon_puti`, `icon_tilapia`

**Materials and signs (8):** `icon_plank`, `icon_nail`, `icon_brick`, `icon_hammer`, `icon_trophy`, `icon_letter`, `icon_truck_order`, `icon_lantern` (lit)

**Land to clear (4):** `weeds`, `tree_stump`, `boulder`, `logs`

## Jointed characters: first test received (9 pictures)

Originals are in `tools/source`: `farmer_man` and `hen_white` (front and back sheets), `basket`, `watering_can`, `grass`, `path`, `soil`. `tools/cut_figures.py` cuts the sheets, and `content/figures.json` holds the joints. Later also `farmer_woman`, `hen_brown` (front and back), `rooster_chick` (front) and `turned_parts` (turned heads and bodies, rooster and chick from behind).

Straight-on sheets of `farmer_man` and `hen_white` are now used for turning.

Received after that: `grip_arms` (forearms with closed hands), `woman_straight` (head and body of the farmer woman) and `rooster_heads`, each from the front and from behind.

## Set C: received, for the 36 breeds (35 pictures)

The sheets are in `tools/source` (`cow_breeds`, `sheep_breeds`, `goat_breeds`, `horse_breeds`, `rabbit_breeds`, `chicken_breeds`, `animal_homes`, `animal_goods`). `tools/cut_sheets.py` cuts them out and finds the legs.

In use: all breeds of cow, sheep, goat, horse and chicken, the three homes and the three icons.

**Received later:** `angora_breeds` (Giant, English and French Angora, now in use), a newer `animal_homes` (now in use) and the Holstein cow in parts, `cow_holstein_front` and `cow_holstein_back`. A Holland Lop on the first rabbit sheet is not a breed of this game.

### Jointed animals: all six cows work

All cows walk, turn and graze in all directions. `tools/cut_beasts.py` cuts the sheets (`cow_<breed>_parts`, and front and back for the Holstein) and `content/beasts.json` holds the joints. The far legs are the near legs in the shade, and body, tail and legs are used for both views.

### Still open: one sheet for each breed of sheep, goat and horse (18)

Like the cow sheets, plain bright blue background, looking to the left, all parts in the same scale and not touching. Only **6 parts**, a rump is not needed:

1. `body`: from the left side, turned a little to the player, with neck stump, **without** head, legs and tail
2. `head_front`: head with neck, seen from the front left
3. `head_back`: head with neck, seen from the back left, no cut surface at the neck
4. `tail`
5. `front_leg`: one single left front leg, shoulder to hoof
6. `hind_leg`: one single left hind leg, hip to hoof

- Sheep: `sheep_merino`, `sheep_suffolk`, `sheep_dorset`, `sheep_texel`, `sheep_jacob`, `sheep_valais_blacknose`
- Goats: `goat_saanen`, `goat_alpine`, `goat_nubian`, `goat_boer`, `goat_black_bengal`, `goat_nigerian_dwarf`
- Horses: `horse_quarter_horse`, `horse_morgan`, `horse_appaloosa`, `horse_clydesdale`, `horse_friesian`, `horse_akhal_teke` (the mane belongs to the head with neck)

Rabbits hop and do not need it. The four chicken breeds need the same sheets as `hen_white`, front and back.

### Optional

`icon_collection` (book with a hoof print), `icon_breeding` (two small hearts), and later six decorations as the prize for finding all breeds of a type, one each for chicken, cow, sheep, goat, horse and rabbit.

## Not needed

Bars, buttons, windows, the level badge, the LEVEL UP ribbon and stars, water, smoke and confetti are drawn by the scripts in `tools`.
