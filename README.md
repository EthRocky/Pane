# Pane

Pane is a GUI library for Fabric and NeoForge. It gives you a set of widgets,
plus a markup layer if you'd rather write your UI in something close to HTML and
CSS. Everything is drawn through Minecraft's own render pipeline. It doesn't
bundle native libraries or a separate renderer, so it won't conflict with other
UI mods.

Download it from [Modrinth](https://modrinth.com/mod/pane). The
[Pane wiki](https://ethrocky.net/projects/pane/wiki) covers getting started, the
widget catalog and data binding, and has the PML/PSS markup reference.

Luminary, my scenic lighting mod, uses Pane for its whole editor. The tool
windows, keyframe timeline and painting canvas all run live on top of the game.

## Repo layout

A single source tree builds Fabric and NeoForge jars for every Minecraft version
from 1.21 to 26.3, 30 targets in all. NeoForge 21.2 only reached beta, so the
1.21.2 NeoForge jar is built against 21.2.1-beta. The build is set up with
[Stonecutter](https://codeberg.org/stonecutter/stonecutter) and the CC0
[multiloader template](https://codeberg.org/stonecutter/template-multiloader).

- `src/main/java/net/ethrocky/pane/`
  - `core/`, `widget/` and `markup/` are the version-independent part of Pane.
    Nothing in them imports Minecraft, so Stonecutter leaves them alone.
  - Everything else is the runtime glue. It's written for 26.2 in Mojang
    mappings, and Stonecutter comments handle the other versions.
    Loader-specific code sits behind `//? if fabric` / `//? if neoforge` guards
    on the entry points.
- `stonecutter.properties.toml` has the dependency pins for every Minecraft version.
- `build.fabric.gradle.kts` and `build.neoforge.gradle.kts` have the build logic
  for each loader.

Version checks in the source:

- `>=1.21.9`: input records (`MouseButtonInfo`/`KeyEvent`/`CharacterEvent`),
  keybind `Category`, `HudElementRegistry` (older versions use `HudRenderCallback`).
- `>=1.21.11`: official mappings renamed `ResourceLocation` to `Identifier`.
- `>=26.1`: `GuiGraphics` -> `GuiGraphicsExtractor` + `extractRenderState`,
  `Window.handle()`, scaled mouse coords, Fabric's `KeyMappingHelper`.
- `>=26.2`: `Minecraft.screen` moved behind `gui.screen()`.
- `>=26.3`: GLFW is gone (SDL3). Pane keeps GLFW key numbers and translates the
  game's input in `pane/sdl`.

## Keys

Pane has one key bind, Toggle Pane overlay, which frees the mouse to click in
Pane windows or locks it back to the game. It starts on Z, which no game bind and
no Luminary bind uses on any of the 30 targets. Earlier Pane versions started it
on P, the game's Social Interactions key. A key the game has already saved in
`options.txt` stays as it is, so a game folder that ran an earlier Pane keeps P
until the bind is reset in Controls. With Ctrl held the key frees the mouse but
never locks it back, so Ctrl+Z stays an undo in a window, and the key still works
while the player sprints with Ctrl. `toggleKey=false` in `config/pane.properties`
leaves the bind out.

## Building

```
./gradlew chiseledBuild                             # every version + loader
./gradlew :1.21.1-fabric:build                      # one target
./gradlew "Set active project to 1.21.1-neoforge"   # switch the IDE-visible version
./gradlew :1.21.1-neoforge:runClient                # run one target
```

## License

MIT.
