# Settings Reworked 0.0.4

Fixes dropdowns and sliders showing stale values.

The GUI scale dropdown showed "Auto" even after selecting 3: controls captured their starting value once when the screen was built, and changing GUI scale rebuilds the widgets, so the recreated dropdown displayed the old captured value while the real scale had already changed. The same stale-capture bug affected the Particles, Clouds and Narrator dropdowns and every slider after switching category or searching.

Controls now read the current vanilla option value every time they are created, so what is shown always matches what is saved in options.txt.

## Requirements

- Minecraft 26.4.1
- Fabric Loader 0.20.1 or newer
- Fabric API

Replace the 0.0.3 jar with this one. Do not keep both.
