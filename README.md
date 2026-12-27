# Vanilla Mines

A NeoForge mod for Minecraft 26.3. Right-click the ground with a Staircase Kit to dig a staircase to bedrock.

- 3 wide, with 4 open blocks above every stair, going the way you are looking
- Water and lava next to it are walled off, and loose sand or gravel in the ceiling is replaced
- Torches on both walls
- Ores in the way drop at your feet, and so do chests and other containers with their contents. Other blocks are not dropped
- One use per kit in survival
- Crafted from a stone pickaxe (a worn one works) in the top middle, a torch on each side of it, and 6 cobblestone below

## Flat bedrock
Bedrock is one flat layer in the Overworld and on the floor and roof of the Nether. Only newly generated chunks are affected, and superflat worlds are left alone. Turn it off with `flatBedrock` in `config/vanillamines-local.toml`, or with the Config button in the Mods menu.

## Commands
- `gradlew runClient`: start the game with the mod
- `gradlew runGameTestServer`: run the in-game tests
- `gradlew runVisualCheck`: dig a staircase in a normal world and save screenshots to `run/visual/screenshots`
- `gradlew runGallery`: use a kit in a normal world and save pictures for the store pages to `run/gallery/screenshots`
- `gradlew build`: build the jar into `build/libs`

## License
[MIT](LICENSE)
