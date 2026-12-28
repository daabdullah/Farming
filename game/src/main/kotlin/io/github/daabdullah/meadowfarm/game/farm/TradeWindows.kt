package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.utils.Align
import io.github.daabdullah.meadowfarm.core.farm.Cost
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.GameState
import io.github.daabdullah.meadowfarm.core.farm.Price
import io.github.daabdullah.meadowfarm.core.farm.Room
import io.github.daabdullah.meadowfarm.core.farm.formatTimeLeft

// The windows for storage, orders and selling.

private const val WIDTH = 1010f
private const val HEIGHT = 560f
private const val GATE_PAGE = 6
private const val CARDS = 4
private const val CARD_STEP = 242f
private const val GOODS_PAGE = 14

private fun FarmUi.marketTabs(layer: UiLayer, x: Float, y: Float, stall: Boolean) = with(layer) {
    tabs(x + 28f, y, listOf(Triple("Farm gate", !stall, Window.Market(false)), Triple("Stall", stall, Window.Market(true))))
}

/** Buys anything at once, for half the price. */
internal fun FarmUi.buildGate() = with(windowLayer) {
    val all = game.marketItems()
    val pages = (all.size + GATE_PAGE - 1) / GATE_PAGE
    page = page.coerceIn(0, pages - 1)
    val (x, y) = frame("Market", WIDTH, HEIGHT)
    marketTabs(this, x, y + HEIGHT - 104f, stall = false)
    text("Buys at once, for half the price.", x + 420f, y + HEIGHT - 77f, 0.56f, color = UiLayer.SOFT_INK)
    pager(x, y, WIDTH, HEIGHT, pages)
    all.drop(page * GATE_PAGE).take(GATE_PAGE).forEachIndexed { index, item ->
        val cardX = x + 28f + index % 3 * 320f
        val cardY = y + HEIGHT - 312f - index / 3 * 206f
        val owned = game.count(item.id)
        box("ui_card", cardX, cardY, 312f, 198f)
        icon("icon_${item.id}", cardX + 56f, cardY + 138f, 78f)
        text(item.name, cardX + 108f, cardY + 162f, 0.62f)
        text("You have $owned", cardX + 108f, cardY + 128f, 0.52f, color = UiLayer.SOFT_INK)
        icon("icon_coin", cardX + 120f, cardY + 96f, 28f)
        text("${game.market.gateCoins(item.id, 1)} each", cardX + 140f, cardY + 96f, 0.52f)
        button("SELL 1", cardX + 14f, cardY + 14f, 138f, 58f, owned > 0) { actions.act { game.market.sellAtGate(item.id, 1) } }
        button("SELL ALL", cardX + 160f, cardY + 14f, 138f, 58f, owned > 0) { actions.act { game.market.sellAtGate(item.id, owned) } }
    }
}

internal fun FarmUi.buildStall() = with(windowLayer) {
    val shelves = minOf(game.market.shelfCount(), game.state.shelves.size)
    val pages = maxOf(1, (shelves + CARDS - 1) / CARDS)
    page = page.coerceIn(0, pages - 1)
    val (x, y) = frame("Market", WIDTH, HEIGHT)
    marketTabs(this, x, y + HEIGHT - 104f, stall = true)
    if (shelves == 0) {
        icon("icon_lock", x + WIDTH / 2f, y + 270f, 110f)
        text("The stall opens at level ${game.market.fromLevel}. Until then, sell at the farm gate.", x, y + 170f, 0.64f, WIDTH, Align.center)
        return@with
    }
    text("Sells for more, even while you are away.", x + 420f, y + HEIGHT - 77f, 0.56f, color = UiLayer.SOFT_INK)
    pager(x, y, WIDTH, HEIGHT, pages)
    for (index in page * CARDS until minOf(shelves, (page + 1) * CARDS)) {
        shelf(this, index, x + 24f + index % CARDS * CARD_STEP, y + 50f)
    }
}

private fun FarmUi.shelf(layer: UiLayer, index: Int, x: Float, y: Float) = with(layer) {
    val market = game.market
    val goods = game.state.shelves[index]
    val sold = market.isSold(index)
    val back = Window.Market(true)
    box(if (sold) "ui_card_gold" else "ui_card", x, y, 234f, 380f)
    if (goods.amount == 0) {
        text("Empty shelf", x, y + 240f, 0.64f, 234f, Align.center, UiLayer.SOFT_INK)
        button("FILL", x + 22f, y + 18f, 190f, 64f) { open(Window.FillShelf(index)) }
        return@with
    }
    icon("icon_${goods.item}", x + 117f, y + 304f, 110f)
    text("${goods.amount} ${game.content.item(goods.item).name}", x, y + 230f, 0.62f, 234f, Align.center)
    icon("icon_coin", x + 88f, y + 194f, 34f)
    text(number(market.coins(index)), x + 110f, y + 194f, 0.66f)
    if (sold) {
        text("Sold!", x, y + 128f, 0.72f, 234f, Align.center)
        button("COLLECT", x + 22f, y + 18f, 190f, 64f) { actions.act { market.collect(index) > 0 } }
    } else {
        text(formatTimeLeft(market.millisLeft(index)), x, y + 158f, 0.6f, 234f, Align.center, UiLayer.SOFT_INK)
        gemButton(FarmTimer.Shelf(index), x + 22f, y + 72f, back)
        val room = game.storage.fits(goods.item, goods.amount)
        button("TAKE BACK", x + 22f, y + 10f, 190f, 54f, room, style = "ui_red") { actions.act { market.takeBack(index) } }
    }
}

/** First the goods, then the amount, then one of three prices. */
internal fun FarmUi.buildFillShelf(choice: Window.FillShelf) = with(windowLayer) {
    val (x, y) = frame("Fill the shelf", WIDTH, HEIGHT)
    val owned = game.marketItems().filter { game.count(it.id) > 0 }
    if (owned.isEmpty()) {
        text("You have nothing to sell yet. Harvest a field or collect some eggs first.", x + 100f, y + 330f, 0.68f, WIDTH - 200f, Align.center, wrap = true)
        button("BACK", x + WIDTH / 2f - 110f, y + 60f, 220f, 66f) { open(Window.Market(true)) }
        return@with
    }
    val pages = (owned.size + GOODS_PAGE - 1) / GOODS_PAGE
    page = page.coerceIn(0, pages - 1)
    pager(x, y, WIDTH, HEIGHT, pages)
    owned.drop(page * GOODS_PAGE).take(GOODS_PAGE).forEachIndexed { index, item ->
        val slotX = x + 34f + index % 7 * 136f
        val slotY = y + HEIGHT - 166f - index / 7 * 118f
        box(if (item.id == choice.item) "ui_slot_on" else "ui_slot", slotX, slotY, 126f, 110f)
        icon("icon_${item.id}", slotX + 63f, slotY + 66f, 66f)
        text("${game.count(item.id)}", slotX, slotY + 18f, 0.54f, 126f, Align.center)
        touchArea(slotX, slotY, 130f, 114f) {
            open(choice.copy(item = item.id, amount = minOf(game.market.shelfSize, game.count(item.id))))
        }
    }
    val item = choice.item
    if (item == null) {
        text("Choose what to sell.", x, y + 130f, 0.7f, WIDTH, Align.center)
        return@with
    }
    val most = minOf(game.market.shelfSize, game.count(item))
    val amount = choice.amount.coerceIn(1, maxOf(1, most))
    text(game.content.item(item).name, x + 60f, y + 226f, 0.74f)
    button("-", x + 400f, y + 194f, 70f, 64f, amount > 1) { open(choice.copy(amount = amount - 1)) }
    text(amount.toString(), x + 470f, y + 226f, 0.95f, 90f, Align.center)
    button("+", x + 560f, y + 194f, 70f, 64f, amount < most) { open(choice.copy(amount = amount + 1)) }
    val names = mapOf(Price.LOW to "Low price", Price.NORMAL to "Normal price", Price.HIGH to "High price")
    Price.entries.forEachIndexed { index, price ->
        val cardX = x + 40f + index * 316f
        box("ui_card", cardX, y + 40f, 300f, 140f)
        text(names.getValue(price), cardX + 18f, y + 152f, 0.58f)
        text(formatTimeLeft(game.market.offerMinutes(price) * 60_000L), cardX + 158f, y + 152f, 0.52f, 126f, Align.right, UiLayer.SOFT_INK)
        coinButton("SELL", game.market.offerCoins(item, amount, price), cardX + 20f, y + 54f, 260f, 66f) {
            if (actions.act { game.market.place(choice.shelf, item, amount, price) }) open(Window.Market(true))
        }
    }
}

internal fun FarmUi.buildStorage(tab: StorageTab) = with(windowLayer) {
    val (x, y) = frame("Storage", WIDTH, HEIGHT)
    val mail = game.state.mailbox
    val mailLabel = if (mail.isEmpty()) "Mailbox" else "Mailbox (${mail.values.sum()})"
    tabs(x + 28f, y + HEIGHT - 104f, listOf(
        Triple("Silo", tab == StorageTab.SILO, Window.Storage(StorageTab.SILO)),
        Triple("Barn", tab == StorageTab.BARN, Window.Storage(StorageTab.BARN)),
        Triple(mailLabel, tab == StorageTab.MAIL, Window.Storage(StorageTab.MAIL)),
    ))
    if (tab == StorageTab.MAIL) return@with mailbox(this, x, y)

    val storage = game.storage
    val room = if (tab == StorageTab.SILO) Room.SILO else Room.BARN
    val used = storage.used(room)
    val capacity = storage.capacity(room)
    box("ui_bar", x + 620f, y + HEIGHT - 96f, 300f, 38f)
    val share = (used.toFloat() / capacity).coerceIn(0f, 1f)
    if (share > 0f) box("ui_fill", x + 622f, y + HEIGHT - 94f, maxOf(30f, 296f * share), 34f)
    text("$used / $capacity", x + 620f, y + HEIGHT - 77f, 0.6f, 300f, Align.center, outlined = true)

    val items = game.content.items.values.filter { game.count(it.id) > 0 && storage.roomOf(it.id) == room }
    val pages = maxOf(1, (items.size + GOODS_PAGE - 1) / GOODS_PAGE)
    page = page.coerceIn(0, pages - 1)
    pager(x, y, WIDTH, HEIGHT, pages)
    if (items.isEmpty()) {
        val hint = if (room == Room.SILO) "The Silo keeps your crops. Harvest a field to fill it." else "The Barn keeps eggs, crafted goods and tools."
        text(hint, x, y + 310f, 0.64f, WIDTH, Align.center, UiLayer.SOFT_INK)
    }
    items.drop(page * GOODS_PAGE).take(GOODS_PAGE).forEachIndexed { index, item ->
        val slotX = x + 34f + index % 7 * 136f
        val slotY = y + HEIGHT - 240f - index / 7 * 128f
        box("ui_slot", slotX, slotY, 126f, 120f)
        icon("icon_${item.id}", slotX + 63f, slotY + 76f, 66f)
        text(item.name, slotX, slotY + 34f, 0.4f, 126f, Align.center, UiLayer.SOFT_INK)
        text("${game.count(item.id)}", slotX, slotY + 15f, 0.5f, 126f, Align.center)
    }

    // Upgrade
    val cost = storage.upgradeCost(room)
    box("ui_card", x + 28f, y + 40f, WIDTH - 56f, 124f)
    text("Room for ${game.content.storage.step} more", x + 52f, y + 124f, 0.64f)
    text(
        if (storage.canUpgradeAtLevel(room)) "Tools turn up while you work." else "From level ${storage.nextUpgradeLevel(room)}",
        x + 52f, y + 84f, 0.5f, color = UiLayer.SOFT_INK,
    )
    needs(cost.items, x + 470f, y + 116f, step = 104f, size = 56f)
    button("UPGRADE", x + WIDTH - 244f, y + 68f, 190f, 68f, storage.canUpgradeAtLevel(room)) {
        payOrAsk(cost) { storage.upgrade(room, it) }
    }
}

private fun FarmUi.mailbox(layer: UiLayer, x: Float, y: Float) = with(layer) {
    val mail = game.state.mailbox
    if (mail.isEmpty()) {
        icon("icon_letter", x + WIDTH / 2f, y + 290f, 120f)
        text("The mailbox is empty. Rewards that do not fit into storage wait here.", x, y + 180f, 0.62f, WIDTH, Align.center, UiLayer.SOFT_INK)
        return@with
    }
    mail.entries.take(6).forEachIndexed { index, (id, amount) ->
        val cardX = x + 28f + index % 2 * 480f
        val cardY = y + HEIGHT - 240f - index / 2 * 124f
        box("ui_card", cardX, cardY, 470f, 114f)
        icon("icon_$id", cardX + 60f, cardY + 57f, 76f)
        text("$amount ${game.content.item(id).name}", cardX + 112f, cardY + 57f, 0.66f)
        val room = game.storage.free(game.storage.roomOf(id)) > 0
        button(if (room) "TAKE" else "FULL", cardX + 316f, cardY + 26f, 136f, 62f, room) { actions.act { game.storage.takeMail(id) > 0 } }
    }
    text("Nothing gets lost here. Sell something or upgrade to make room.", x, y + 40f, 0.54f, WIDTH, Align.center, UiLayer.SOFT_INK)
}

internal fun FarmUi.buildOrders() = with(windowLayer) {
    val orders = game.state.orders
    val pages = (orders.size + CARDS - 1) / CARDS
    page = page.coerceIn(0, maxOf(0, pages - 1))
    val (x, y) = frame("Truck orders", WIDTH, HEIGHT)
    pager(x, y, WIDTH, HEIGHT, pages)
    for (index in page * CARDS until minOf(orders.size, (page + 1) * CARDS)) {
        order(this, index, orders[index], x + 24f + index % CARDS * CARD_STEP, y + 44f)
    }
}

private fun FarmUi.order(layer: UiLayer, index: Int, order: GameState.Order, x: Float, y: Float) = with(layer) {
    val ready = game.orders.canFill(index)
    box(if (ready) "ui_card_gold" else "ui_card", x, y, 234f, 452f)
    if (order.items.isEmpty()) {
        icon("icon_truck_order", x + 117f, y + 270f, 110f, 0.75f)
        text("A new order comes in", x, y + 180f, 0.52f, 234f, Align.center, UiLayer.SOFT_INK)
        text(formatTimeLeft(game.orders.millisUntilNew(index)), x, y + 144f, 0.68f, 234f, Align.center)
        return@with
    }
    order.items.entries.forEachIndexed { row, (id, needed) ->
        val rowY = y + 408f - row * 62f
        val owned = game.count(id)
        icon("icon_$id", x + 44f, rowY, 54f)
        text(game.content.item(id).name, x + 80f, rowY + 12f, 0.48f)
        val enough = owned >= needed
        text(if (enough) "$owned/$needed  Ready" else "$owned/$needed", x + 80f, rowY - 14f, 0.52f, color = if (enough) UiLayer.INK else UiLayer.WARNING)
    }
    icon("icon_coin", x + 42f, y + 166f, 38f)
    text(order.coins.toString(), x + 66f, y + 166f, 0.66f)
    text("+${order.xp} XP", x + 134f, y + 166f, 0.6f, color = UiLayer.SOFT_INK)
    button("SEND", x + 20f, y + 76f, 194f, 64f) { payOrAsk(Cost(items = order.items)) { game.orders.fill(index, it) } }
    button("SKIP", x + 50f, y + 12f, 134f, 54f, style = "ui_red") { actions.act { game.orders.skip(index) } }
}
