# Living farm: plan

**Spec:** `docs/superpowers/specs/2026-12-29-living-farm-design.md`

- [x] 1. Cut the sheets into parts (`tools/cut_figures.py`).
- [x] 2. `core/figure/FigureSpec.kt`, `FigurePose.kt`, `Facing.kt`. Tests: a standing foot keeps its place on the ground for the whole step, limbs keep their length, all joints meet, facing changes once per turn.
- [x] 3. Atlas: figure parts at double detail, soft shadow; ground and soil from the owner's textures.
- [x] 4. `Figure.kt` and `FarmView`: farmer and hen use it; walkers speed up and slow down; watering, picking, looking around.
- [x] 5. Harvest pop, items flying to storage, Coins counting up.
- [ ] 6. Checked in a desktop preview, all tests pass. Still open: APK from GitHub Actions and the test on a phone.

**Watch for:** very slow frames (delta up to 0.1 s), standing still at start, walking straight up or down, save files unchanged, page sizes within 4096 x 2048.
