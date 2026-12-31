<img src="docs/logo.png" width="112" align="right" alt="A fork standing in a small piece of country">

# Forkioama

A relief map for Minecraft 1.20.1 (Forge): the ground you have seen, as a model on a table. Turn it, tilt it, look behind the hills.

![The relief engine drawing made-up country](docs/photo.png)

*Drawn by the mod's relief engine from made-up country, not a screenshot of the game.*

Questions, ideas, pictures of your own world: [Discord](https://discord.gg/43WDT2afFk).

**Status: first beta (0.9).** It builds against Forge 47.3.0 and its tests pass on every push, but it has hardly been played with yet, and not at all beside every version of the other map mods. If something is off, please [say so](https://github.com/benbiradam/forkioama/issues), with your `latest.log`.

## What it does

- Shows the ground around you as a solid piece with hills, water, height lines and shadows. Works without any other map mod.
- Remembers where you have been, for every world and dimension, in the folder `forkioama` of the game.
- With **JourneyMap** it also uses the map pictures that mod has saved, and shows its waypoints. With **Xaero's Minimap** it shows those waypoints. Both are only read, nothing of theirs is changed.
- Pins of your own, the ground between you and a place from the side, and whether you could see it from where you stand.
- Client side. A server does not need it and does not mind it.

## Install

Minecraft 1.20.1 with Forge 47 or newer. Take the jar from the [releases](https://github.com/benbiradam/forkioama/releases) and put it into `mods`.

## Keys

| | |
|---|---|
| `F9` | open and close (change it under Controls) |
| Drag | move |
| Right drag | turn and tilt |
| Wheel | see more or less |
| Click | put a pin there |
| `Del` over a pin | take it away |
| `H` | the ground between you and the mouse, from the side |
| `C` | copy the coordinates under the mouse |
| `R` / `Space` | north up / back to yourself |

Settings are in `config/forkioama-client.toml`.

## For other mods

```java
// pins of your own
ForkioamaApi.addPins(dimension -> List.of(new Pin("Base", 120, 71, -340, 0x4AA8E0, "My mod")));

// a screen of your own on top of the map
class TargetScreen extends DioramaScreen {
    @Override protected boolean onGround(int x, int y, int z, int button) { ... }
    @Override protected void drawOver(GuiGraphics g, int mouseX, int mouseY, float partial) {
        double[] at = screenAt(x, y, z); // a place in the world on the screen
    }
}
```

The mod may be packed into another one (Forge's jar-in-jar: `META-INF/jarjar/metadata.json`, group `io.github.benbiradam`, artifact `forkioama`). When a player also has it on its own, Forge loads the newer one of the two, once. What is in `api`, and the `protected` and `public` methods of `DioramaScreen`, keep working within 1.x.

## How it is drawn

`core/Relief` draws the picture on the CPU, column by column, away from the viewer. Every point remembers which cell it shows, so finding the block under the mouse is a lookup. There are no Minecraft classes in `core`, and the tests run without the game.

## Build

JDK 17, then:

```
gradle build
```

The jar is in `build/libs`. Every push is also built on GitHub, see *Actions*.

The pictures in `docs` come out of the engine as well: `gradle pictures`.

## Help is welcome

Bugs and ideas go into the [issues](https://github.com/benbiradam/forkioama/issues) or onto the [Discord](https://discord.gg/43WDT2afFk). For a change, see [CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

[MIT](LICENSE)
