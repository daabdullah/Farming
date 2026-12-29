package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.utils.Align
import io.github.daabdullah.meadowfarm.core.farm.AnimalStatus
import io.github.daabdullah.meadowfarm.core.farm.AnimalType
import io.github.daabdullah.meadowfarm.core.farm.Breed
import io.github.daabdullah.meadowfarm.core.farm.Cost
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.Rarity
import io.github.daabdullah.meadowfarm.core.farm.formatTimeLeft
import java.util.Locale

// The windows for animals, breeding, the storage pasture and the collection book.

private const val WIDTH = 1010f
private const val HEIGHT = 620f
private const val HOME_PAGE = 12

private fun pictureOf(type: AnimalType, breed: Breed) = "${type.id}_${breed.id}"

private val Rarity.label: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** "1h" instead of "1h 0m". */
private fun short(millis: Long) = formatTimeLeft(millis).removeSuffix(" 0s").removeSuffix(" 0m")

/** 12.5 becomes "12.5%" and 70.0 becomes "70%". */
private fun percent(chance: Double): String {
    val tenths = Math.round(chance * 1000)
    return if (tenths % 10 == 0L) "${tenths / 10}%" else String.format(Locale.US, "%.1f%%", tenths / 10.0)
}

private fun FarmUi.livestockFrame(layer: UiLayer, type: String?, chosen: Int): Pair<Float, Float> = with(layer) {
    val (x, y) = frame("Animals", WIDTH, HEIGHT)
    val kept = type ?: "chicken"
    tabs(x + 28f, y + HEIGHT - 104f, listOf(
        Triple("Animals", chosen == 0, Window.Animals(kept)),
        Triple("Breeding", chosen == 1, Window.Breeding(kept)),
        Triple("Pasture", chosen == 2, Window.Pasture),
        Triple("Collection", chosen == 3, Window.Collection(kept)),
    ))
    x to y
}

/** One button for each type of animal. Those that are still closed are dark. */
private fun FarmUi.typeRow(layer: UiLayer, x: Float, y: Float, chosen: String, target: (String) -> Window) = with(layer) {
    game.content.animals.values.forEachIndexed { index, type ->
        val slotX = x + index * 92f
        box(if (type.id == chosen) "ui_slot_on" else "ui_slot", slotX, y, 84f, 80f)
        icon(pictureOf(type, type.breeds[0]), slotX + 42f, y + 41f, 62f, if (game.livestock.isOpen(type.id)) 1f else 0.3f)
        touchArea(slotX, y, 88f, 84f) {
            page = 0
            open(target(type.id))
        }
    }
}

/** Says how a type opens, if it is still closed. */
private fun FarmUi.closedText(type: AnimalType): String {
    val area = type.homes.firstNotNullOfOrNull { game.content.areaOf(it) } ?: return "Opens at level ${type.level}."
    return if (game.state.level < type.level) "${area.name} opens at level ${type.level}." else "Open ${area.name} and repair the ${game.content.name(area.building)} first."
}

internal fun FarmUi.buildAnimals(typeId: String) = with(windowLayer) {
    val type = game.content.animal(typeId)
    val livestock = game.livestock
    val (x, y) = livestockFrame(this, typeId, 0)
    typeRow(this, x + 28f, y + HEIGHT - 196f, typeId) { Window.Animals(it) }
    text(type.name, x + 596f, y + HEIGHT - 134f, 0.76f)
    if (!livestock.isOpen(typeId)) {
        icon(pictureOf(type, type.breeds[0]), x + WIDTH / 2f, y + 270f, 190f, 0.25f)
        text(closedText(type), x, y + 120f, 0.68f, WIDTH, Align.center)
        return@with
    }
    val content = game.content
    text("${content.item(type.feed).name}  >  ${content.item(type.product).name} in ${short(type.productSeconds * 1000L)}", x + 596f, y + HEIGHT - 166f, 0.46f, color = UiLayer.SOFT_INK)
    val next = livestock.nextHomeLevel(typeId)
    val home = "Home: ${livestock.atHome(typeId)} of ${livestock.homeSize(typeId)} places"
    text(if (next == null) home else "$home.  ${livestock.homeSize(typeId, next)} places at level $next.", x + 32f, y + HEIGHT - 216f, 0.52f, color = UiLayer.SOFT_INK)

    val here = game.state.animals.indices.filter { game.state.animals[it].let { a -> a.type == typeId && !a.resting } }
    val pages = maxOf(1, (here.size + HOME_PAGE - 1) / HOME_PAGE)
    page = page.coerceIn(0, pages - 1)
    pager(x, y, WIDTH, HEIGHT, pages)
    if (here.isEmpty()) text("Nobody lives here yet.", x, y + 280f, 0.68f, WIDTH, Align.center, UiLayer.SOFT_INK)
    here.drop(page * HOME_PAGE).take(HOME_PAGE).forEachIndexed { place, index ->
        animalSlot(this, index, x + 28f + place % 6 * 160f, y + 272f - place / 6 * 118f, statusText(index))
    }

    // The two breeds that can be bought
    content.soldBreeds(type).forEachIndexed { index, (breed, level) ->
        val cardX = x + 28f + index * 480f
        box("ui_card", cardX, y + 34f, 472f, 108f)
        icon(pictureOf(type, breed), cardX + 56f, y + 88f, 82f)
        text(breed.name, cardX + 104f, y + 110f, 0.52f)
        text(breed.rarity.label, cardX + 104f, y + 78f, 0.46f, color = UiLayer.SOFT_INK)
        when {
            game.state.level < level -> text("Level $level", cardX + 290f, y + 88f, 0.6f, 160f, Align.right)
            !livestock.hasRoom(typeId) -> text("Home is full", cardX + 270f, y + 88f, 0.56f, 180f, Align.right, UiLayer.SOFT_INK)
            else -> coinButton("BUY", livestock.price(typeId), cardX + 280f, y + 56f, 180f, 64f) {
                payOrAsk(Cost(livestock.price(typeId))) { livestock.buy(typeId, breed.id, it) }
            }
        }
    }
}

/** A small card with a picture that leads to the animal. */
private fun FarmUi.animalSlot(layer: UiLayer, index: Int, x: Float, y: Float, below: String) = with(layer) {
    val animal = game.state.animals[index]
    val type = game.content.animal(animal.type)
    val breed = type.breed(animal.breed)
    val ready = !animal.resting && game.livestock.status(index) == AnimalStatus.READY
    box(if (ready) "ui_card_gold" else "ui_card", x, y, 152f, 112f)
    icon(pictureOf(type, breed), x + 76f, y + 72f, if (game.livestock.isBaby(index)) 44f else 66f)
    text(breed.name, x, y + 31f, 0.4f, 152f, Align.center)
    text(below, x, y + 14f, 0.38f, 152f, Align.center, UiLayer.SOFT_INK)
    touchArea(x, y, 156f, 116f) { open(Window.AnimalCard(index)) }
}

private fun FarmUi.statusText(index: Int): String {
    val meals = game.state.animals[index].meals
    val status = game.livestock.status(index)
    return when {
        status == AnimalStatus.READY -> "Ready"
        status == AnimalStatus.BUSY -> short(game.millisLeft(FarmTimer.Animal(index)))
        meals != null -> "Baby, hungry"
        else -> "Hungry"
    }
}

internal fun FarmUi.buildAnimalCard(index: Int) = with(windowLayer) {
    val animal = game.state.animals[index]
    val type = game.content.animal(animal.type)
    val breed = type.breed(animal.breed)
    val livestock = game.livestock
    val meals = animal.meals
    val (x, y) = frame(breed.name, 760f, 430f)
    val picture = pictureOf(type, breed)
    icon(picture, x + 160f, y + 252f, if (meals != null) 150f else 220f)
    if (images.isStandIn(picture)) text("Its own picture comes later.", x + 30f, y + 126f, 0.4f, 260f, Align.center, UiLayer.SOFT_INK)
    text("${breed.rarity.label} ${type.name.lowercase()}", x + 310f, y + 344f, 0.7f)
    val double = game.content.livestock.doublePercent.getValue(breed.rarity)
    val product = game.content.item(type.product).name
    val rules = game.content.livestock
    text(
        when {
            meals != null -> "A baby. It grows up after ${rules.babyMeals} meals, at least ${short(rules.babyMealMinutes * 60_000L)} apart. Eaten: $meals of ${rules.babyMeals}."
            double > 0 -> "Gives $product, and two at once in $double of 100 times."
            else -> "Gives $product."
        },
        x + 310f, y + 308f, 0.54f, 410f, color = UiLayer.SOFT_INK, wrap = true,
    )
    val back = if (animal.resting) Window.Pasture else Window.Animals(type.id)
    if (animal.resting) {
        text("It rests in the storage pasture.", x + 310f, y + 200f, 0.56f)
        button("BRING HOME", x + 400f, y + 34f, 300f, 70f, livestock.hasRoom(type.id)) { actions.act { livestock.bringHome(index) } }
        if (!livestock.hasRoom(type.id)) text("Its home is full.", x + 400f, y + 124f, 0.5f, 300f, Align.center, UiLayer.WARNING)
        button("BACK", x + 50f, y + 34f, 180f, 70f, style = "ui_red") { open(back) }
        return@with
    }
    when (livestock.status(index)) {
        AnimalStatus.HUNGRY -> {
            text("Hungry", x + 310f, y + 200f, 0.62f)
            needs(mapOf(type.feed to 1), x + 480f, y + 208f, size = 54f)
            button("FEED", x + 550f, y + 170f, 160f, 64f, game.count(type.feed) > 0) { actions.act { livestock.feed(index) } }
        }
        AnimalStatus.BUSY -> {
            text(if (meals != null) "Hungry again in" else "$product in", x + 310f, y + 218f, 0.52f, color = UiLayer.SOFT_INK)
            text(short(game.millisLeft(FarmTimer.Animal(index))), x + 310f, y + 186f, 0.72f)
            gemButton(FarmTimer.Animal(index), x + 520f, y + 170f, Window.AnimalCard(index))
        }
        AnimalStatus.READY -> {
            icon("icon_${type.product}", x + 344f, y + 202f, 64f)
            button("COLLECT", x + 520f, y + 170f, 190f, 64f) {
                if (!actions.act { livestock.collect(index) > 0 }) toast("The Barn is full. The ${product.lowercase()} waits here.")
            }
        }
    }
    button("BACK", x + 50f, y + 34f, 160f, 70f, style = "ui_red") { open(back) }
    button(if (livestock.canPet(index)) "PET  +${rules.petXp} XP" else "PET TOMORROW", x + 230f, y + 34f, 240f, 70f, livestock.canPet(index)) { actions.act { livestock.pet(index) } }
    button("TO PASTURE", x + 490f, y + 34f, 220f, 70f) { actions.act { livestock.rest(index) } }
}

internal fun FarmUi.buildBreeding(choice: Window.Breeding) = with(windowLayer) {
    val content = game.content
    val breeding = game.breeding
    val type = content.animal(choice.type)
    val (x, y) = livestockFrame(this, choice.type, 1)
    if (!game.state.breedingBarn) {
        icon(content.breeding.building, x + 270f, y + 290f, 400f, 0.8f)
        text("Breeding Barn", x + 520f, y + 400f, 0.8f)
        text("Two grown animals of one type can have a baby here. It may be of a rarer breed.", x + 520f, y + 356f, 0.58f, 430f, color = UiLayer.SOFT_INK, wrap = true)
        if (breeding.canBuild()) {
            coinButton("BUILD", content.breeding.buildCost, x + 520f, y + 130f, 300f, 74f) { payOrAsk(Cost(content.breeding.buildCost)) { breeding.build(it) } }
        } else {
            text("Opens at level ${content.breeding.fromLevel}.", x + 520f, y + 166f, 0.68f)
        }
        return@with
    }
    typeRow(this, x + 28f, y + HEIGHT - 196f, choice.type) { Window.Breeding(it) }
    text("Pairs: ${game.state.pairs.size} of ${breeding.mostPairs()}", x + 596f, y + HEIGHT - 134f, 0.66f)
    content.breeding.pairs.keys.sorted().firstOrNull { it > game.state.level }?.let {
        text("${breeding.mostPairs(it)} pairs at level $it", x + 596f, y + HEIGHT - 166f, 0.46f, color = UiLayer.SOFT_INK)
    }
    pairs(this, x, y)

    // Grown animals of this type by breed. A breed with one animal can only be one of the parents.
    val grown = game.state.animals.indices.filter { game.state.animals[it].type == type.id && breeding.isAdult(it) }.groupBy { game.state.animals[it].breed }
    if (grown.values.sumOf { it.size } < 2) {
        val text = if (game.livestock.isOpen(type.id)) "You need two grown animals of this type." else closedText(type)
        text(text, x, y + 280f, 0.68f, WIDTH, Align.center, UiLayer.SOFT_INK)
        return@with
    }
    val breeds = type.breeds.filter { it.id in grown }
    val first = choice.first?.takeIf { it in grown }
    val second = choice.second?.takeIf { it in grown && (it != first || grown.getValue(it).size > 1) }
    fun parents(label: String, chosen: String?, other: String?, top: Float, pick: (String) -> Window.Breeding) {
        text(label, x + 32f, top, 0.54f, color = UiLayer.SOFT_INK)
        breeds.forEachIndexed { index, breed ->
            val free = breed.id != other || grown.getValue(breed.id).size > 1
            val slotX = x + 28f + index * 78f
            box(if (breed.id == chosen) "ui_slot_on" else "ui_slot", slotX, top - 90f, 74f, 74f)
            icon(pictureOf(type, breed), slotX + 37f, top - 53f, 56f, if (free) 1f else 0.4f)
            if (free) touchArea(slotX, top - 90f, 78f, 78f) { open(pick(breed.id)) }
        }
    }
    parents("First parent" + nameAfter(type, first), first, second, y + 402f) { choice.copy(first = it, second = second) }
    parents("Second parent" + nameAfter(type, second), second, first, y + 296f) { choice.copy(first = first, second = it) }

    val rightX = x + 516f
    if (first == null || second == null) {
        text("Choose two parents to see the chances for the baby.", rightX, y + 330f, 0.62f, 460f, Align.center, UiLayer.SOFT_INK, wrap = true)
        return@with
    }
    val left = breeding.triesUntilSure(type.id)
    // The same numbers decide about the baby.
    breeding.chances(type.id, first, second).entries.sortedBy { it.key.rarity }.forEachIndexed { row, (breed, chance) ->
        val rowY = y + 400f - row * 31f
        box("ui_card", rightX, rowY - 14f, 466f, 29f)
        icon(pictureOf(type, breed), rightX + 22f, rowY, 25f)
        text(breed.name, rightX + 44f, rowY, 0.44f)
        text(breed.rarity.label, rightX + 212f, rowY, 0.4f, color = UiLayer.SOFT_INK)
        text(short(content.breeding.hours.getValue(breed.rarity) * 3_600_000L), rightX + 312f, rowY, 0.4f, color = UiLayer.SOFT_INK)
        text(percent(chance), rightX + 370f, rowY, 0.52f, 84f, Align.right)
    }
    val epic = type.breed(first).rarity == Rarity.EPIC && type.breed(second).rarity == Rarity.EPIC
    text(
        when {
            epic -> "Nothing is rarer than epic."
            left == 0 -> "This time a rarer breed is sure!"
            else -> "Sure upgrade after $left more ${if (left == 1) "try" else "tries"} without one."
        },
        rightX, y + 212f, 0.46f, 466f, Align.center, UiLayer.SOFT_INK,
    )
    val a = grown.getValue(first)[0]
    val b = grown.getValue(second).last()
    if (game.state.pairs.size < breeding.mostPairs()) {
        coinButton("BREED", breeding.cost(type.id), rightX + 88f, y + 136f, 290f, 62f) {
            payOrAsk(Cost(breeding.cost(type.id))) { breeding.breed(a, b, it) }
        }
    } else {
        text("The barn is busy.", rightX, y + 168f, 0.58f, 466f, Align.center, UiLayer.SOFT_INK)
    }
}

private fun nameAfter(type: AnimalType, breed: String?) = if (breed == null) "" else ": ${type.breed(breed).name}"

/** The places for pairs at the bottom, with the time or the finished baby. */
private fun FarmUi.pairs(layer: UiLayer, x: Float, y: Float) = with(layer) {
    val breeding = game.breeding
    for (place in 0 until maxOf(breeding.mostPairs(), game.state.pairs.size)) {
        val cardX = x + 28f + place * 320f
        val pair = game.state.pairs.getOrNull(place)
        val left = if (pair == null) 1L else breeding.millisLeft(place)
        box(if (left == 0L) "ui_card_gold" else "ui_card", cardX, y + 28f, 312f, 98f)
        if (pair == null) {
            text("Free place", cardX, y + 77f, 0.56f, 312f, Align.center, UiLayer.SOFT_INK)
            continue
        }
        val type = game.content.animal(pair.type)
        if (left > 0L) {
            // The breed stays a secret until the baby is there.
            icon(pictureOf(type, type.breeds[0]), cardX + 54f, y + 86f, 62f, 0.1f)
            text("?", cardX + 14f, y + 86f, 0.8f, 80f, Align.center, outlined = true)
            text(short(left), cardX + 4f, y + 44f, 0.42f, 100f, Align.center)
            gemButton(FarmTimer.Pair(place), cardX + 112f, y + 45f, Window.Breeding(pair.type))
        } else {
            val breed = type.breed(pair.breed)
            icon(pictureOf(type, breed), cardX + 54f, y + 86f, 62f)
            text(breed.name, cardX + 4f, y + 44f, 0.36f, 108f, Align.center)
            if (game.livestock.hasRoom(pair.type)) button("WELCOME", cardX + 122f, y + 45f, 178f, 64f) { actions.act { breeding.welcome(place) } }
            else text("Its home is full.\nIt waits here.", cardX + 122f, y + 90f, 0.46f, 178f, Align.center, UiLayer.WARNING)
        }
    }
}

internal fun FarmUi.buildPasture() = with(windowLayer) {
    val (x, y) = livestockFrame(this, null, 2)
    val resting = game.state.animals.indices.filter { game.state.animals[it].resting }
    text("Animals can rest here to make room at home. They are always safe.", x + 32f, y + HEIGHT - 134f, 0.54f, color = UiLayer.SOFT_INK)
    if (resting.isEmpty()) {
        text("Nobody is resting.\nTap an animal and choose TO PASTURE.", x, y + 320f, 0.68f, WIDTH, Align.center)
        return@with
    }
    val perPage = 18
    val pages = (resting.size + perPage - 1) / perPage
    page = page.coerceIn(0, pages - 1)
    pager(x, y, WIDTH, HEIGHT, pages)
    resting.drop(page * perPage).take(perPage).forEachIndexed { place, index ->
        animalSlot(this, index, x + 28f + place % 6 * 160f, y + 340f - place / 6 * 124f, game.content.animal(game.state.animals[index].type).name)
    }
}

internal fun FarmUi.buildCollection(typeId: String) = with(windowLayer) {
    val type = game.content.animal(typeId)
    val livestock = game.livestock
    val rules = game.content.livestock
    val (x, y) = livestockFrame(this, typeId, 3)
    typeRow(this, x + 28f, y + HEIGHT - 196f, typeId) { Window.Collection(it) }
    text("${livestock.foundCount(typeId)} of ${type.breeds.size} found", x + 596f, y + HEIGHT - 134f, 0.68f)
    text(rules.collectionGems.entries.joinToString("   ") { (count, gems) -> "$count found: $gems Gems" }, x + 596f, y + HEIGHT - 166f, 0.46f, color = UiLayer.SOFT_INK)
    type.breeds.forEachIndexed { index, breed ->
        val found = livestock.isFound(typeId, breed.id)
        val cardX = x + 28f + index % 3 * 320f
        val cardY = y + 220f - index / 3 * 190f
        box(if (found) "ui_card_gold" else "ui_card", cardX, cardY, 312f, 182f)
        icon(pictureOf(type, breed), cardX + 82f, cardY + 92f, 130f, if (found) 1f else 0.08f)
        text(if (found) breed.name else "???", cardX + 154f, cardY + 132f, 0.5f, 150f, wrap = true)
        text(breed.rarity.label, cardX + 154f, cardY + 72f, 0.48f, color = UiLayer.SOFT_INK)
        text(if (found) "Found" else "+${rules.discoveryXp.getValue(breed.rarity)} XP", cardX + 154f, cardY + 42f, 0.48f, color = UiLayer.SOFT_INK)
    }
}
