<img src="docs/logo.png" width="112" align="right" alt="A fork standing in a small piece of country">

# Forkioama

A relief map for Minecraft: the ground you have seen, as a model on a table. Turn it, tilt it, look behind the hills. For Forge, NeoForge and Fabric.

![The relief engine drawing made-up country](docs/photo.png)

*Drawn by the mod's relief engine from made-up country, not a screenshot of the game.*

Questions, ideas, pictures of your own world: [Discord](https://discord.gg/43WDT2afFk).

**Status: beta (0.11).** Every jar is built and the tests run on every push, but it has hardly been played with yet: least of all on Fabric, on NeoForge and on 1.21. If something is off, please [say so](https://github.com/benbiradam/forkioama/issues), with your `latest.log`.

## What it does

- Shows the ground around you as a solid piece with hills, water, height lines and shadows. Works without any other map mod.
- Remembers where you have been, for every world and dimension, in the folder `forkioama` of the game.
- Blocks have the colour of their own pictures, so those of other mods and of your resource pack look right, too.
- Animals, monsters, players, vehicles and whatever other mods add stand on it as small figures, each drawn by its own renderer.
- Works together with **JourneyMap** and **Xaero's** mods, see below.
- In single player it also shows the ground that is saved with the world.
- Pins of your own, the ground between you and a place from the side, and whether you could see it from where you stand.
- Client side. A server does not need it and does not mind it.

## Beside other map mods

| | what Forkioama takes from it | read from |
|---|---|---|
| JourneyMap 5 and 6 | waypoints; the day map, laid flat because it has no heights, where nothing better is known | `journeymap/data` |
| Xaero's Minimap | waypoints, with their colours and the places where you died | `xaero/minimap` |
| Xaero's World Map | the ground with its real heights, water and biomes, on servers | `xaero/world-map` |

A **3D** button on the map screens of JourneyMap and Xaero's World Map opens the same place in relief, **2D** goes back to where you have come to.

Their files are only read, never changed, and none of these mods has to be there. Ground you have seen with Forkioama itself comes first, then Xaero's, then the saved world, then JourneyMap's picture. Each of them can be switched off in the settings.

## Install

Take the jar for your game from the [releases](https://github.com/benbiradam/forkioama/releases) and put it into `mods`.

| Minecraft | Forge | NeoForge | Fabric |
|---|---|---|---|
| 1.20.1 | `forge-1.20.1` (47 or newer) | `forge-1.20.1`, the same jar | `fabric-1.20.1` |
| 1.21.1 | `forge-1.21.1` (52 or newer) | `neoforge-1.21.1` (21.1) | `fabric-1.21.1` |
| 1.21.2 | there is no Forge for 1.21.2 | `neoforge-1.21.2` (21.2) | `fabric-1.21.2` |

Fabric also needs [Fabric API](https://modrinth.com/mod/fabric-api).

## Keys

| | |
|---|---|
| `F9` | open and close (change it under Controls) |
| Drag, `W` `A` `S` `D`, arrows | move |
| Right drag | turn and tilt |
| Wheel | see more or less |
| Click | put a pin there |
| `Del` over a pin | take it away |
| `Tab` | the next pin or waypoint, the nearest first; with `Shift` back |
| `E` | animals, vehicles and the rest on or off |
| `P` | pins on or off |
| `H` | the ground between you and the mouse, from the side |
| `C` | copy the coordinates under the mouse |
| `R` / `Space` | north up / back to yourself |
| `F1` | shows or hides the list of keys |

Settings are in `config/forkioama.properties`.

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

The mod may be packed into another one (jar-in-jar: `META-INF/jarjar/metadata.json`, group `io.github.benbiradam`, artifact `forkioama`). When a player also has it on its own, the newer one of the two is loaded, once. What is in `api`, and the `protected` and `public` methods of `DioramaScreen`, keep working within 1.x.

## How it is drawn

`core/Relief` draws the picture on the CPU, column by column, away from the viewer. Every point remembers which cell it shows, so finding the block under the mouse is a lookup. There are no Minecraft classes in `core`, and the tests run without the game.

## Build

Gradle 8.14 with JDK 17 and 21, then:

```
gradle jars                                    all of them, into build/jars
gradle :fabric-1.21.1:toJars -Ponly=fabric-1.21.1   just one, which is much quicker
gradle :core:test -Ponly=core                  the tests, without the game
```

| folder | what is in it |
|---|---|
| `shared` | nearly everything: `core` (no Minecraft in it), `api`, `client` |
| `game/<version>` | the few things that are called differently from version to version |
| `loader/<loader>` | how Forge, NeoForge and Fabric start it, and how its jar is built |
| `targets/<loader>-<version>` | one for each jar, with its version numbers |

Every push is also built on GitHub, see *Actions*. The pictures in `docs` come out of the engine as well: `gradle :core:pictures -Ponly=core`.

## Help is welcome

Bugs and ideas go into the [issues](https://github.com/benbiradam/forkioama/issues) or onto the [Discord](https://discord.gg/43WDT2afFk). For a change, see [CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

[MIT](LICENSE)
