# Settings Reworked 0.0.3

Fixes the crash when opening Options in 0.0.2: `IllegalStateException: Can only blur once per frame`.

The screen drew the blurred background itself, but vanilla 26.4.1 already draws and blurs the background before the screen renders, so the second blur crashed the game. 0.0.3 follows the vanilla screen contract and lets vanilla handle the background.

## Requirements

- Minecraft 26.4.1
- Fabric Loader 0.20.1 or newer
- Fabric API

Replace the 0.0.2 jar with this one. Do not keep both.

Also in 0.0.3: the layout now adapts to GUI scale (including tiny scaled sizes like 213x120 at scale 4, where Done and the GUI scale dropdown stay reachable), and click-to-change options (GUI scale, Particles, Clouds, Narrator) are dropdowns instead of click-to-cycle. Toggles stay toggles, sliders stay sliders.
