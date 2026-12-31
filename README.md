<img src="docs/logo.png" width="112" align="right" alt="A fork standing in a small piece of country">

# Forkioama

A relief map for Minecraft: the ground you have seen, as a model on a table. Turn it, tilt it, look behind the hills. One jar for Forge, NeoForge and Fabric, from Minecraft 1.18.2 to 26.4.1.

![The relief engine drawing made-up country](docs/photo.png)

*Drawn by the mod's relief engine from made-up country, not a screenshot of the game.*

Questions, ideas, pictures of your own world: [Discord](https://discord.gg/43WDT2afFk).

**Status: beta (0.13).** The build looks up everything the mod uses in all 32 versions of the game, but it has hardly been played with yet, least of all with the oldest and the newest. If something is off, please [say so](https://github.com/benbiradam/forkioama/issues) or come to the Discord, with your `latest.log`.

## What it does

- Shows the ground around you as a solid piece with hills, water, height lines and shadows. Works without any other map mod.
- Remembers where you have been, for every world and dimension, in the folder `forkioama` of the game.
- Blocks have the colour of their own pictures, so those of other mods and of your resource pack look right, too.
- Animals, monsters, players, vehicles and whatever other mods add stand on it as small figures, each drawn by its own renderer and as large as the ground it stands on. From far away they are dots: red for those who mean harm, yellow for your own side.
- Goes out until a whole landscape of sixteen kilometres lies on the table, and in until one sees single blocks.
- Works together with **JourneyMap** and **Xaero's** mods, see below.
- In single player it also shows the ground that is saved with the world.
- Pins of your own, the ground between you and a place from the side, and whether you could see it from where you stand.
- Client side. A server does not need it and does not mind it.

## Beside other map mods

| | what Forkioama takes from it | read from |
|---|---|---|
| JourneyMap 5 and 6 | waypoints; the day map where nothing better is known; it has no heights, so they are carried on from the ground about it and marked with ~ | `journeymap/data` |
| Xaero's Minimap | waypoints, with their colours and the places where you died | `xaero/minimap` |
| Xaero's World Map | the ground with its real heights, water and biomes, on servers | `xaero/world-map` |

A **3D** button on the map screens of JourneyMap and Xaero's World Map opens the same place in relief, **2D** goes back to where you have come to.

Their files are only read, never changed, and none of these mods has to be there. Ground you have seen with Forkioama itself comes first, then Xaero's, then the saved world, then JourneyMap's picture. Each of them can be switched off in the settings.

## Install

Take `forkioama-<version>.jar` from the [releases](https://github.com/benbiradam/forkioama/releases) and put it into `mods`. It is the same file for every game:

| | Minecraft |
|---|---|
| Fabric, Quilt | 1.18.2 to 26.4.1, with [Fabric API](https://modrinth.com/mod/fabric-api) |
| Forge | 1.18.2 to 26.4.1, wherever there is a Forge |
| NeoForge | 1.20.1 to 26.4.1 |

Snapshots are left out. On Forge from 1.21.6 on, animals and vehicles are dots instead of figures.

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
// pins of your own; the dimension is minecraft:overworld and the like
ForkioamaApi.addPins(dimension -> List.of(new Pin("Base", 120, 71, -340, 0x4AA8E0, "My mod")));

// a screen of your own on top of the map
class TargetScreen extends DioramaScreen {
    @Override protected boolean onGround(int x, int y, int z, int button) { ... }
    @Override protected void drawOver(Pen pen, int mouseX, int mouseY, float partial) {
        double[] at = screenAt(x, y, z); // a place in the world on the screen
    }
}
```

```java
// draw the ground near by in a way of your own, on top of the relief: with its real blocks, for example
DioramaScreen.setGroundPainter((map, pen, partial) -> { ...; return true; });
```

`api` is the same for every game. The screens are in `io.github.benbiradam.forkioama.client` for Forge 1.20.1, and for the others in a package of their own, such as `io.github.benbiradam.forkioama.on.fabric_1_21_1.client`: the file `builds.txt` in the jar tells which is which.

The mod may be packed into another one (jar-in-jar: `META-INF/jarjar/metadata.json`, group `io.github.benbiradam`, artifact `forkioama`). When a player also has it on its own, the newer one of the two is loaded, once. What is in `api`, and the `protected` and `public` parts of `DioramaScreen`, are meant to stay as they are from 1.0 on.

## How it is drawn

`core/Relief` draws the picture on the CPU, column by column, away from the viewer. Every point remembers which cell it shows, so finding the block under the mouse is a lookup. There are no Minecraft classes in `core`, and the tests run without the game.

## Build

Gradle 8.14 with JDK 21: `gradle build`. The first time it fetches 32 versions of the game from Mojang and the tables of names from Fabric and Forge (about 1.6 GB, kept in `.games`); after that the jar takes under a minute. `gradle everywhere -Pgames=1.20.1` makes one for a single version, `gradle test` needs no game at all.

| folder | what is in it |
|---|---|
| `src` | nearly everything: `core` (no Minecraft in it), `api`, `client` |
| `game/<version>` | the few things that are called differently, only what has changed since the version before |
| `loader` | how Forge, NeoForge and Fabric start it, and what tells them about the mod |
| `tool` | makes the jar: compiles the sources for each line of `families.txt`, looks for everything they use in all versions of the game, and writes each build with the names its loader needs |

Every push is also built on GitHub, see *Actions*. The pictures in `docs` come out of the engine as well: `gradle pictures`.

## Help is welcome

Bugs and ideas go into the [issues](https://github.com/benbiradam/forkioama/issues) or onto the [Discord](https://discord.gg/43WDT2afFk). For a change, see [CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

[MIT](LICENSE)
