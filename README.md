# Settings Reworked

A cleaner, prettier settings menu for Minecraft. Search any setting, spot
keybind conflicts instantly, and tweak everything from one modern screen.

Built with AI by [AI Workshop](https://modrinth.com/organization/ai-workshop).
We make mods, plugins and packs with AI to prove a point: AI code is not the
problem, bad prompts are.

## Features (0.0.7)

- Sidebar categories: General, Video, Audio, Controls, Keybinds, Accessibility
- Live search across every setting and keybind
- Real vanilla options, applied and saved instantly: FOV, render/simulation
  distance, max FPS, brightness, particles, clouds, entity shadows, GUI
  scale, fullscreen, VSync, every sound volume, mouse sensitivity, toggles
  for sprint/sneak/attack/use, subtitles, narrator, high contrast and more
- Sliders show exact values (chunks, percent, FPS)
- Keybinds page: click to rebind (keyboard or mouse), Esc cancels,
  Delete unbinds, per-key reset, conflicts highlighted red
- Themed language picker: search by name or code, current language
  highlighted, click applies immediately; vanilla language screen is
  replaced wherever it opens, Font settings reachable from the picker
- Themed resource pack screen: Available and Selected columns with
  search and pack icons, drag and drop packs between columns to
  enable/disable and within Selected to reorder priority (top is
  highest), plus enable/move/disable buttons; incompatible packs ask
  first, dropping pack files into the window adds them, vanilla pack
  screen is replaced wherever it opens
- Dark loading screen in the same theme: charcoal background and green
  progress bar instead of the red Mojang splash (logo unchanged), on
  initial load and every resource reload
- Vanilla settings screen stays one click away

## Requirements

- Minecraft Java 26.4.1
- Fabric Loader 0.20.1+ and Fabric API
- Java 25

Drop the jar into your `mods` folder and open Options.

## Building

```sh
./gradlew build
```

The jar lands in `build/libs/`. Versions live in `gradle.properties`
(Minecraft 26.4.1, Loader 0.20.1, Loom 1.20.2, Fabric API 0.170.1+26.4.1).
Minecraft 26.x ships unobfuscated, so the code uses Mojang's own names and
there are no mappings to configure.

## License

MIT
