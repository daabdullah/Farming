package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A picture that is shown in another [size] while the real one is still missing. */
@Serializable
class StandIn(val picture: String, val size: Float) {
    companion object {
        /** By the name of the missing picture. */
        fun load(read: (String) -> String): Map<String, StandIn> = Json.decodeFromString(read("stand_ins.json"))
    }
}
