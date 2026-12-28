# CLAUDE.md

The game design is in `docs/GAME_PLAN.md`. The rules below override that plan's technology section.

## Game
- Original offline 2D isometric farming game for Android.
- Never use FarmVille names, characters or art.
- Everything works in airplane mode.
- Crops and animals never die.

## Technology
- Kotlin + libGDX 1.14.2. No KTX, no React Native, no Godot.
- The user does not have Android Studio. APKs are built by GitHub Actions.

## Modules
- `core`: pure Kotlin game rules. No libGDX or Android.
- `game`: libGDX drawing, input, menus.
- `android`: launcher, saves, reminders.

## Data
- Crops, animals, breeds and recipes live in JSON files.

## Performance
- Target: 2-3 GB RAM phones with 720p screens.
- No object creation in the render loop.

## Security
- The repo is public: never commit signing keys, passwords or paid art.

## Workflow
- Write tests for all core rules.
- Commit after each finished step.
