# Settings Reworked 0.0.7

The Resource packs screen gets the Settings Reworked treatment,
with drag and drop.

## What's new

- Themed resource pack screen instead of the vanilla one: Available
  and Selected columns, search, pack icons, names and descriptions
- Drag and drop: drag a pack from Available to Selected to enable it
  at that position, Selected to Available to disable, and within
  Selected to reorder priority (top is highest). Drag ghost and drop
  highlight included, Esc cancels a drag
- Buttons too: + to enable, up/down to reorder, x to disable
- Incompatible packs are marked and ask for confirmation before
  enabling, like vanilla; required packs cannot be disabled
- Dropping pack files (zip or folder with pack.mcmeta) into the
  window copies them into the pack folder after a confirmation
- Open pack folder button; Done applies through the same vanilla
  mechanism as before
- The vanilla Resource packs screen is replaced wherever it opens,
  including from the vanilla Options screen
- Layout adapts to GUI scale, including tiny scaled sizes

## Requirements

- Minecraft Java 26.4.1
- Fabric Loader 0.20.1+ and Fabric API
- Java 25

Drop the jar into your `mods` folder and open Options, then
Resource packs.

Built with AI by AI Workshop. AI code is not the problem, bad prompts are.
