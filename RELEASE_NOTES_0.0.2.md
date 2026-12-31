# Settings Reworked 0.0.2

Fix release: the settings screen actually opens now.

0.0.1 loaded fine but never replaced the vanilla Options screen. It intercepted `Minecraft#setScreenAndShow`, but in 26.4.1 the title and pause screens open Options through `Gui#setScreen`, so the interception never triggered and every settings page stayed vanilla. 0.0.2 intercepts `Gui#setScreen` instead.

## Requirements

- Minecraft 26.4.1
- Fabric Loader 0.20.1 or newer
- Fabric API
- Java 25

## Features

- Search any setting or keybind from one screen
- Sidebar categories: General, Video, Audio, Controls, Keybinds, Accessibility
- Keybind conflicts highlighted, click to rebind, Esc cancels, Delete unbinds
- Sliders with exact values, pill toggles, changes save immediately
- Vanilla settings stay reachable through the "Vanilla settings" button

Built with AI by AI Workshop. AI code is not the problem, bad prompts are.
