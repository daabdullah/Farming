package io.github.daabdullah.meadowfarm.core.speedtest

enum class SpriteKind { CROP, TREE, ANIMAL, BUILDING }

/**
 * Placeholder sprites. Sizes are in world units and must match
 * tools/generate_placeholder_art.py. [anchorY] is the height of the
 * ground point above the bottom edge of the image.
 */
enum class FarmSprite(
    val kind: SpriteKind,
    val regionName: String,
    val width: Float,
    val height: Float,
    val anchorY: Float,
    val frameCount: Int = 1,
) {
    WHEAT(SpriteKind.CROP, "crop_wheat", 64f, 64f, 16f),
    CORN(SpriteKind.CROP, "crop_corn", 64f, 64f, 16f),
    CARROT(SpriteKind.CROP, "crop_carrot", 64f, 64f, 16f),
    TOMATO(SpriteKind.CROP, "crop_tomato", 64f, 64f, 16f),
    CABBAGE(SpriteKind.CROP, "crop_cabbage", 64f, 64f, 16f),
    PUMPKIN(SpriteKind.CROP, "crop_pumpkin", 64f, 64f, 16f),
    APPLE_TREE(SpriteKind.TREE, "tree_apple", 112f, 144f, 16f),
    ORANGE_TREE(SpriteKind.TREE, "tree_orange", 112f, 144f, 16f),
    PINE_TREE(SpriteKind.TREE, "tree_pine", 112f, 144f, 16f),
    CHICKEN(SpriteKind.ANIMAL, "animal_chicken", 64f, 56f, 12f, 4),
    COW(SpriteKind.ANIMAL, "animal_cow", 64f, 56f, 12f, 4),
    SHEEP(SpriteKind.ANIMAL, "animal_sheep", 64f, 56f, 12f, 4),
    BARN(SpriteKind.BUILDING, "building_barn", 128f, 144f, 32f),
    COTTAGE(SpriteKind.BUILDING, "building_cottage", 128f, 144f, 32f),
    SILO(SpriteKind.BUILDING, "building_silo", 128f, 144f, 32f),
}
