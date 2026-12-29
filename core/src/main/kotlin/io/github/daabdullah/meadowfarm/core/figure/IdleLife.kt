package io.github.daabdullah.meadowfarm.core.figure

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Where the picture of a kind of animal bends, see idle.json. Points are shares of the width and of the height from the top.
 * The angles are for a head that is all the way down, in radians.
 */
@Serializable
class IdleSpec(
    val bird: Boolean = false,
    val neck: List<Float>,
    val head: List<Float>,
    val hip: List<Float>,
    /** Between these heights the body goes over into the legs, which stay still. */
    val legs: List<Float>,
    val body: Float,
    val bend: Float,
    val nod: Float,
    /** Root of the tail and how far it swings. */
    val tail: List<Float> = emptyList(),
) {
    companion object {
        fun load(read: (String) -> String): Map<String, IdleSpec> = Json.decodeFromString(read("idle.json"))
    }
}

/** A value that follows its goal like something with weight: it starts slowly and settles softly. */
class Spring(private val speed: Float, private val damping: Float = 1f) {
    var value = 0f
    var goal = 0f
    private var velocity = 0f

    fun update(delta: Float) {
        // Small steps keep fast springs steady when the phone is slow.
        var left = minOf(delta, 0.25f)
        while (left > 0f) {
            val step = minOf(left, 1f / 120f)
            velocity += ((goal - value) * speed * speed - 2f * damping * speed * velocity) * step
            value += velocity * step
            left -= step
        }
    }

    fun push(force: Float) {
        velocity += force
    }
}

/** Hungry animals wait and ask for food, content ones eat and look around, and proud ones have something to collect. */
enum class Mood { HUNGRY, CONTENT, PROUD }

/**
 * What an animal does while it stays in its place: it looks around, eats for a while, rests, swings its tail and shifts
 * its weight. Birds move in quick jerks with pauses, big animals slowly. Creates no objects after it is built.
 */
class IdleLife(private val bird: Boolean, private val random: Random) {
    private val neckSpring = if (bird) Spring(15f, 0.85f) else Spring(2.6f)
    private val headSpring = if (bird) Spring(19f, 0.8f) else Spring(3.6f, 0.8f)
    private val lookSpring = if (bird) Spring(18f, 0.9f) else Spring(3f)
    private val shiftSpring = Spring(1.6f)
    private val tailSpring = Spring(6f, 0.18f)
    private val jumpSpring = Spring(13f, 0.35f)

    /** 0 is upright, 1 has the mouth at the ground. The head follows the neck a little later. */
    val neck get() = neckSpring.value
    val head get() = headSpring.value

    /** Looks from -1 to 1. */
    val look get() = lookSpring.value

    /** Leans to one side, -1 to 1. */
    val shift get() = shiftSpring.value
    val tail get() = tailSpring.value

    /** Above 0 it stretches up, below it is pressed together. */
    val jump get() = jumpSpring.value

    /** Ruffles the feathers, 0 to 1. */
    var ruffle = 0f
        private set
    val breath get() = sin(seconds * if (bird) 3.1f else 1.5f)

    /** Small bites while the head is down. */
    val chew get() = if (bird) 0f else sin(seconds * 6.5f) * chewing

    var mood = Mood.CONTENT
        set(value) {
            if (field == value) return
            field = value
            // The change can be seen at once.
            if (value != Mood.CONTENT) eating = false
            stateLeft = minOf(stateLeft, random.between(0.3f, 1.5f))
            askLeft = random.between(0.5f, 3f)
        }

    var eating = false
        private set
    private var askLeft = 1f
    private var nods = 0
    private var seconds = random.nextFloat() * 60f
    private var chewing = 0f
    private var stateLeft = random.between(0.5f, 6f)
    private var beatLeft = 0f
    private var biting = false
    private var tailLeft = random.between(1f, 6f)
    private var shiftLeft = random.between(2f, 8f)
    private var ruffleLeft = 0f

    fun update(delta: Float) {
        seconds = (seconds + delta) % 3600f
        stateLeft -= delta
        beatLeft -= delta
        if (stateLeft <= 0f) {
            eating = !eating && mood == Mood.CONTENT
            stateLeft = if (bird) random.between(2f, if (eating) 4.5f else 7f) else random.between(5f, if (eating) 13f else 10f)
            beatLeft = 0f
            biting = false
            if (bird && !eating && random.nextFloat() < 0.25f) ruffleLeft = RUFFLE
        }
        if (mood != Mood.CONTENT) {
            askLeft -= delta
            if (askLeft <= 0f) ask()
        }
        if (beatLeft <= 0f) beat()
        ruffleLeft = maxOf(0f, ruffleLeft - delta)
        ruffle = sin(ruffleLeft / RUFFLE * PI.toFloat())

        tailLeft -= delta
        if (tailLeft <= 0f) {
            tailLeft = random.between(2.5f, 8f)
            tailSpring.push((if (random.nextBoolean()) 1f else -1f) * random.between(4f, 7f))
        }
        shiftLeft -= delta
        if (shiftLeft <= 0f) {
            shiftLeft = random.between(5f, 12f)
            shiftSpring.goal = random.between(-1f, 1f)
        }
        neckSpring.update(delta)
        headSpring.goal = neckSpring.value
        headSpring.update(delta)
        lookSpring.update(delta)
        shiftSpring.update(delta)
        tailSpring.update(delta)
        jumpSpring.update(delta)
        val chews = eating && biting && neckSpring.value > 0.8f
        chewing = (chewing + if (chews) delta * 3f else -delta * 3f).coerceIn(0f, 1f)
    }

    /** The next small thing: a peck, a bite, or a look to another side. */
    private fun beat() {
        if (!eating) {
            neckSpring.goal = if (bird) random.between(-0.05f, 0.08f) else 0f
            // Often it just goes on looking at the same thing.
            if (random.nextFloat() < 0.7f) lookSpring.goal = random.between(-1f, 1f)
            beatLeft = if (bird) random.between(0.5f, 2.2f) else random.between(2f, 5f)
            return
        }
        lookSpring.goal = 0f
        biting = !biting
        if (bird) {
            // Down to the grain, a little up again, and a short wait to look for the next one
            neckSpring.goal = if (biting) 1f else random.between(0.62f, 0.8f)
            beatLeft = if (biting) 0.17f else if (random.nextFloat() < 0.6f) random.between(0.16f, 0.3f) else random.between(0.5f, 1f)
        } else {
            neckSpring.goal = if (biting) 1f else 0.93f
            beatLeft = if (biting) random.between(1.5f, 3f) else random.between(0.5f, 1.3f)
        }
    }

    /** A hungry animal nods two or three times and stretches its neck, a proud one makes a small bounce. */
    private fun ask() {
        beatLeft = 1f
        lookSpring.goal = 0f
        if (mood == Mood.PROUD) {
            neckSpring.goal = -0.08f
            jumpSpring.push(if (bird) 5f else 2.5f)
            if (bird) ruffleLeft = RUFFLE
            askLeft = random.between(4f, 9f)
            return
        }
        if (nods == 0) nods = if (random.nextBoolean()) 4 else 6
        nods--
        neckSpring.goal = if (nods % 2 == 1) (if (bird) 0.22f else 0.3f) else -0.08f
        askLeft = if (nods == 0) random.between(3f, 7f) else if (bird) 0.18f else 0.6f
    }

    /** It got food and eats at once. */
    fun feed() {
        mood = Mood.CONTENT
        nods = 0
        eating = true
        biting = false
        stateLeft = if (bird) 5f else 12f
        beatLeft = 0f
        ruffleLeft = 0f
    }

    /** A small happy bounce. */
    fun cheer() {
        eating = false
        stateLeft = 3f
        beatLeft = 1f
        neckSpring.goal = -0.1f
        lookSpring.goal = 0f
        jumpSpring.push(9f)
        if (bird) ruffleLeft = RUFFLE
    }

    private companion object {
        const val RUFFLE = 0.7f
        fun Random.between(from: Float, to: Float) = from + (to - from) * nextFloat()
    }
}
