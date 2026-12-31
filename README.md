# Settings Reworked

A cleaner, prettier settings menu for Minecraft. Search any setting, spot
keybind conflicts instantly, and tweak everything from one modern screen.

Built with AI by [AI Workshop](https://modrinth.com/organization/ai-workshop).
We make mods, plugins and packs with AI to prove a point: AI code is not the
problem, bad prompts are. No AI runs inside the game.

## Features (0.0.1)

- Sidebar categories: General, Video, Audio, Controls, Keybinds, Accessibility
- Live search across every setting and keybind
- Real vanilla options, applied and saved instantly: FOV, render/simulation
  distance, max FPS, brightness, particles, clouds, entity shadows, GUI
  scale, fullscreen, VSync, every sound volume, mouse sensitivity, toggles
  for sprint/sneak/attack/use, subtitles, narrator, high contrast and more
- Sliders show exact values (chunks, percent, FPS)
- Keybinds page: click to rebind (keyboard or mouse), Esc cancels,
  Delete unbinds, per-key reset, conflicts highlighted red
- Language and resource pack screens reachable from General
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
