# A livelier farm: design

**Why:** the owner finds the game faded, and characters slide sideways without real movement. "Close to real" is enough; exact motion capture is not wanted.

## Goals
- Characters face the way they walk, in four directions, and a foot on the ground never slides.
- Knees, elbows, head, body and wings move. Farmers also water, pick and carry.
- The ground uses the owner's grass, path and soil pictures. No smeared shadows baked into it.
- Harvests pop and fly to storage; Coins count up.

## Rules
- The owner supplies all art. Tools may cut, scale and tile it, but never draw new objects.
- 2-3 GB phones: a few extra sprites per character, no objects created while drawing.
- First test: one farmer (`farmer_man`) and the white hen (`leghorn`). The others keep their old pictures until the owner approves the test.

## Approaches
1. **Jointed picture parts, moved by code (chosen).** Keeps the painted style, small, smooth at any speed.
2. Frames made from 3D models: more lifelike turning, but needs rigged models.
3. Motion from video: dropped by the owner as not needed.

## How it works
- `tools/cut_figures.py` cuts `tools/source` sheets into parts.
- `content/figures.json` holds joints, in pixels of the sheets.
- `core/figure` works out where each part goes. It is pure Kotlin and tested.
- `game/farm/Figure.kt` draws it. Pictures look left and are mirrored for right.
