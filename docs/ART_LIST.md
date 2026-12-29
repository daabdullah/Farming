# Art list

Pictures the game needs, in the style of the four new design pictures. Sets A and B have arrived. **Set C is needed now.** The list for the other parts of levels 11 to 20 comes next.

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

## Set C: needed now, for the 36 breeds

The game is complete without these pictures. Until they arrive it shows another breed, or another animal, with the right name below it.

### C1. One picture for each breed (30 pictures)

Same style, size and pose as `cow_holstein` and `sheep_suffolk`: whole animal, standing on four straight legs, seen from the front left (it looks to the lower left), all four legs visible with a gap between them, mouth closed, tail visible, nothing else in the picture. A sheet with the breeds of one type in this order is best, not touching each other, all in exactly the same pose and size.

| File | What it looks like |
|---|---|
| `cow_brown_swiss` | plain grey-brown, pale ring around a dark nose, big soft ears |
| `cow_ayrshire` | white with red-brown patches with ragged edges |
| `cow_red_chittagong` | small and slim, red all over, small hump, pinkish nose |
| `cow_highland` | long shaggy ginger hair over the eyes, very long horns |
| `sheep_dorset` | white wool, white face, pink nose, no horns |
| `sheep_texel` | very broad and muscular, white, bare white face, black nose |
| `sheep_jacob` | white with black-brown patches, four horns |
| `sheep_valais_blacknose` | long curly white wool, black face, black knees |
| `goat_saanen` | white, short hair, upright ears |
| `goat_alpine` | brown-grey with black legs and a black stripe on the back |
| `goat_nubian` | brown, long hanging ears, rounded nose |
| `goat_boer` | white body, red-brown head, hanging ears, strong |
| `goat_black_bengal` | small, shiny black, short legs |
| `goat_nigerian_dwarf` | very small and round, brown, white and black patches, blue eyes |
| `horse_quarter_horse` | chestnut, strong hind legs, short mane |
| `horse_morgan` | dark bay, high neck, full black mane |
| `horse_appaloosa` | brown front, white hindquarters with dark spots |
| `horse_clydesdale` | very large, bay, white face, long white hair at the hooves |
| `horse_friesian` | shiny black, very long wavy mane and tail |
| `horse_akhal_teke` | slim, golden coat with a metal shine |
| `rabbit_english_angora` | white ball of wool, wool on the face and ear tips |
| `rabbit_french_angora` | grey, woolly body, smooth face and ears |
| `rabbit_satin_angora` | copper red, shiny wool |
| `rabbit_german_angora` | white, very thick wool, tufts on the ears |
| `rabbit_giant_angora` | very large, white, wool on the whole body |
| `rabbit_jersey_wooly` | small and round, soft grey, short ears, wool cap |
| `chicken_plymouth_rock` | black and white stripes, red comb |
| `chicken_sussex` | white, black neck and tail feathers |
| `chicken_silkie` | fluffy white like fur, round crest, dark face |
| `chicken_ayam_cemani` | completely black, also comb, beak and legs |

Rabbits sit on all four paws. Chickens stand like `hen_white`.

### C2. Buildings (3 pictures, 1024 x 1024)

Same view and size as `sheep_shed`, front side to the lower left.

- `goat_house`: wooden hut with a ramp and a flat roof the goats can climb on, some rocks beside it
- `stable`: long wooden stable with two half doors, a hay rack and a horseshoe above the door
- `rabbit_hutch`: raised hutch with wire doors, a small ramp and a sloping roof

### C3. Icons (3 pictures, 512 x 512)

- `icon_goat_milk`: a small milk churn or bottle with a goat on the label, clearly different from `icon_milk`
- `icon_horsehair`: a bundle of long brown hair, tied with a ribbon
- `icon_angora_wool`: a very fluffy pale pink ball of wool, clearly different from `icon_wool`

### C4. Jointed test sheet: one cow first

With C1 the animals walk, but only sideways. To turn like the hens they need separate parts. Please send **only the Holstein cow** first, so that the layout can be tested before the others are made.

Two sheets, `cow_holstein_front` (seen from the front left) and `cow_holstein_back` (seen from the back left), at least 1536 x 1536, plain #FF00FF background, parts not touching, all in the same scale. On each sheet 11 parts:

1. body with neck stump, without head, legs and tail
2. head with neck, horns and ears
3. tail
4. to 7. four upper legs, from the hip or shoulder to the knee
8. to 11. four lower legs, from the knee to the hoof

Upper ends of the legs and the lower end of the neck are round and a little longer than visible, so that no gap opens when they bend. The four chicken breeds need the same sheets as `hen_white`, front and back.

### C5. Optional

`icon_collection` (book with a hoof print), `icon_breeding` (two small hearts), and later six decorations as the prize for finding all breeds of a type, one each for chicken, cow, sheep, goat, horse and rabbit.

## Not needed

Bars, buttons, windows, the level badge, the LEVEL UP ribbon and stars, water, smoke and confetti are drawn by the scripts in `tools`.
