package io.github.daabdullah.meadowfarm.core.speedtest

enum class Quality(
    val label: String,
    val assetName: String,
    val animatedSprites: Int,
    val cloudShadows: Boolean,
) {
    LOW("Low", "1x", 20, false),
    MEDIUM("Medium", "1.5x", 40, false),
    HIGH("High", "2x", 80, true),
}
