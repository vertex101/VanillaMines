# Vanilla Mines

A NeoForge mod for Minecraft 26.3 with one-use kits that dig a whole mine for you.

| Kit | Use it on | Digs | Recipe (T torch, P stone pickaxe, C cobblestone) |
|---|---|---|---|
| Staircase Kit | The ground | Stairs to bedrock, 3 wide with 4 open blocks above, the way you are looking | `TPT` / `CCC` / `CCC` |
| Tunnel Kit | A wall | A level tunnel, 3 wide, 3 tall and 64 long | `CCC` / `TPT` / `CCC` |
| Mine Room Kit | A wall | A closed 9x9 room, 4 tall, with a doorway | `TCT` / `CPC` / `TCT` |

- While you hold a kit, an outline shows where it will dig. Turn it off with `showPreview` in `config/vanillamines-client.toml`
- Water and lava next to it are walled off, and loose sand or gravel in the ceiling is replaced
- Torches on the walls
- Ores in the way drop at your feet, and so do chests and other containers with their contents. Other blocks are not dropped
- One use per kit in survival. A worn pickaxe works in the recipes

## Flat bedrock
Bedrock is one flat layer in the Overworld and on the floor and roof of the Nether. Only newly generated chunks are affected, and superflat worlds are left alone. Turn it off with `flatBedrock` in `config/vanillamines-local.toml`, or with the Config button in the Mods menu.

## Commands
- `gradlew runClient`: start the game with the mod
- `gradlew runGameTestServer`: run the in-game tests
- `gradlew runVisualCheck`: dig a mine in a normal world, check it, and save screenshots to `run/visual/screenshots`
- `gradlew runGallery`: use a kit in a normal world and save pictures for the store pages to `run/gallery/screenshots`
- `gradlew build`: build the jar into `build/libs`

## License
[MIT](LICENSE)
