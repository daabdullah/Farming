# CLAUDE.md

Read docs/GAME_DESIGN.md before gameplay work. docs/content.json holds the exact numbers; load content from it and never retype numbers in code. If a prompt mentions GAME_PLAN, PROGRESSION or SYSTEMS, use GAME_DESIGN.md.

## Game
- Original offline 2D isometric farming game for Android.
- Never use FarmVille names, characters or art.
- Everything works in airplane mode.
- No ads, no internet permission, no real-money purchases.
- Crops and animals never die.
- Farmhands unlock strictly in order. There are no pigs. Special animals are befriended, not bred, and give goods. No animal is ever harmed.
- Prices stay low. A casual player should afford new land within about a day of unlocking it. Never raise a price without asking me.
- A main quest becomes active only when every feature it needs exists.

## Technology
- Kotlin + libGDX 1.14.2. No KTX, no React Native, no Godot.
- The user does not have Android Studio. APKs are built by GitHub Actions.

## Modules
- `core`: pure Kotlin game rules. No libGDX or Android.
- `game`: libGDX drawing, input, menus.
- `android`: launcher, saves, reminders.

## Data
- All game content lives in JSON files: crops, trees, animals, breeds, recipes, workshops, farmhands, quests, achievements and decorations.

## Performance
- Target: 2-3 GB RAM phones with 720p screens.
- No object creation in the render loop.

## Security
- The repo is public: never commit signing keys, passwords or paid art.

## Workflow
- Write tests for all core rules.
- Commit after each finished step.
