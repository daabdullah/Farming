package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.BitmapFontCache
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.utils.Align

/**
 * A list of boxes, icons, texts and buttons. It is rebuilt when something
 * changes, so drawing it every frame creates no objects.
 */
class UiLayer(private val images: FarmImages) {
    private abstract class Piece {
        abstract fun draw(batch: Batch)
    }

    private class Box(val patch: NinePatch, val x: Float, val y: Float, val w: Float, val h: Float) : Piece() {
        override fun draw(batch: Batch) = patch.draw(batch, x, y, w, h)
    }

    private class Icon(val image: FarmImage, val x: Float, val y: Float, val size: Float, val light: Float) : Piece() {
        override fun draw(batch: Batch) {
            batch.setColor(light, light, light, 1f)
            image.drawIcon(batch, x, y, size)
            batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    /** Darkens the farm so the window stands out. */
    private class Shade(val image: FarmImage, val w: Float, val h: Float) : Piece() {
        override fun draw(batch: Batch) {
            batch.setColor(0.02f, 0.04f, 0.01f, 0.5f)
            image.drawStretched(batch, 0f, 0f, w / image.width, h / image.height)
            batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    private class Text(val cache: BitmapFontCache) : Piece() {
        override fun draw(batch: Batch) = cache.draw(batch)
    }

    private class Button(val x: Float, val y: Float, val w: Float, val h: Float, val action: () -> Unit) {
        fun contains(px: Float, py: Float) = px >= x && px <= x + w && py >= y && py <= y + h
    }

    private val pieces = ArrayList<Piece>()
    private val buttons = ArrayList<Button>()

    fun clear() {
        pieces.clear()
        buttons.clear()
    }

    fun box(name: String, x: Float, y: Float, w: Float, h: Float) {
        pieces += Box(images.patch(name, CORNERS.getValue(name)), x, y, w, h)
    }

    fun shade(w: Float, h: Float) {
        pieces += Shade(images["white"], w, h)
    }

    /** With a [light] below 1 the picture is darker. */
    fun icon(name: String, centerX: Float, centerY: Float, size: Float, light: Float = 1f) {
        pieces += Icon(images[name], centerX, centerY, size, light)
    }

    /** Text centred on the line [centerY]. With [width] it is aligned inside that space and wrapped if [wrap] is set. */
    fun text(
        text: String,
        x: Float,
        centerY: Float,
        scale: Float = 0.6f,
        width: Float = 0f,
        align: Int = Align.left,
        color: Color = INK,
        outlined: Boolean = false,
        wrap: Boolean = false,
    ) {
        val font = if (outlined) images.title else images.text
        font.data.setScale(scale)
        val cache = BitmapFontCache(font)
        cache.color = if (outlined) Color.WHITE else color
        cache.setText(text, x, centerY + font.capHeight / 2f, width, align, wrap)
        font.data.setScale(1f)
        pieces += Text(cache)
    }

    /** The width of a text in one line. */
    fun widthOf(text: String, scale: Float, outlined: Boolean = false): Float {
        val font = if (outlined) images.title else images.text
        font.data.setScale(scale)
        val width = GlyphLayout(font, text).width
        font.data.setScale(1f)
        return width
    }

    fun touchArea(x: Float, y: Float, w: Float, h: Float, action: () -> Unit) {
        buttons += Button(x, y, w, h, action)
    }

    /** A green button, or a grey one that does nothing when [enabled] is false. */
    fun button(label: String, x: Float, y: Float, w: Float, h: Float, enabled: Boolean = true, style: String = "ui_green", action: () -> Unit) {
        box(if (enabled) style else "ui_grey", x, y, w, h)
        text(label, x, y + h / 2f, 0.72f, w, Align.center, outlined = true)
        if (enabled) touchArea(x, y, w, h, action)
    }

    /** Runs the button under this point and returns true if there was one. */
    fun touch(x: Float, y: Float): Boolean {
        val button = buttons.lastOrNull { it.contains(x, y) } ?: return false
        button.action()
        return true
    }

    // Called every frame: do not create objects here.
    fun draw(batch: Batch) {
        for (index in 0 until pieces.size) pieces[index].draw(batch)
    }

    companion object {
        val INK = Color(0.36f, 0.21f, 0.11f, 1f)
        val SOFT_INK = Color(0.55f, 0.38f, 0.24f, 1f)
        val WARNING = Color(0.76f, 0.24f, 0.15f, 1f)
        private val CORNERS = mapOf(
            "ui_glass" to 19, "ui_bar" to 15, "ui_fill" to 13, "ui_paper" to 32, "ui_title" to 20,
            "ui_card" to 14, "ui_card_gold" to 14, "ui_card_violet" to 14, "ui_slot" to 18, "ui_slot_on" to 18,
            "ui_green" to 20, "ui_grey" to 20, "ui_red" to 20,
        )
    }
}
