# Settings Reworked 0.0.5

The Language screen gets the Settings Reworked treatment.

## What's new

- Themed language picker instead of the vanilla list: search by
  language name or code (for example "deutsch" or "de_de"), scrollable
  list, current language highlighted
- Click a language to apply it immediately, using the same mechanism
  vanilla uses (language manager + resource reload)
- The vanilla Language screen is replaced wherever it opens, including
  from the vanilla Options screen
- Font settings button in the picker opens the vanilla font screen
  and returns to the picker
- Layout adapts to GUI scale, including tiny scaled sizes

## Requirements

- Minecraft Java 26.4.1
- Fabric Loader 0.20.1+ and Fabric API
- Java 25

Drop the jar into your `mods` folder and open Options, then Language.

Built with AI by AI Workshop. AI code is not the problem, bad prompts are.
