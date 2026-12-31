# Contributing

- One thing per pull request, and say what it is good for.
- What can be worked out without the game belongs into `core` and gets a test.
- Other mods' code and pictures stay out. Reading files another map mod has written is fine, changing them is not.
- `gradle build` has to pass (`gradle everywhere -Pgames=1.21.11` for a single version). If you could try it in the game, say so, and with which other map mods.

Good places to start:

- caves and the floors of tall buildings as layers
- saving the picture as a file
- newer versions of the game: a line in `tool/families.txt`, and a folder under `game` for what they call differently
- translations
