# Vanilla Mines

A NeoForge mod for Minecraft 26.3 with one-use kits that dig a whole mine for you.

| Kit | Use it on | Digs | Recipe |
|---|---|---|---|
| Staircase Kit | The ground | Stairs to bedrock, 3 wide with 4 open blocks above, the way you are looking | `TPT` / `CCC` / `CCC` |
| Minecart Shaft Kit | The ground | A minecart track to bedrock with stairs on both sides, the way you are looking | `IPI` / `GMG` / `RCR` |
| Tunnel Kit | A wall | A level tunnel, 3 wide, 3 tall and 64 long | `CCC` / `TPT` / `CCC` |
| Mine Room Kit | A wall | A closed 9x9 room, 4 tall, with a doorway | `TCT` / `CPC` / `TCT` |

Recipe letters: T torch, P stone pickaxe, C cobblestone, I iron ingot, G gold ingot, M minecart, R redstone dust.

- While you hold a kit, an outline shows where it will dig. Turn it off with `showPreview` in `config/vanillamines-client.toml`
- Water and lava next to it are walled off, and loose sand or gravel in the ceiling is replaced
- Torches on the walls
- Ores in the way drop at your feet, and so do chests and other containers with their contents. Other blocks are not dropped
- One use per kit in survival. A worn pickaxe works in the recipes

## Riding the minecart shaft
A minecart waits at the top. Get in and press the button behind it to ride down. It stops at the bottom by itself, and the button there sends you back up. The powered rails get their power from redstone torches, so there is nothing to wire or fuel.

If the kit says bedrock is in the way, start higher up: the track needs room for a slope.

## Flat bedrock
Bedrock is one flat layer in the Overworld and on the floor and roof of the Nether. Only newly generated chunks are affected, and superflat worlds are left alone. Turn it off with `flatBedrock` in `config/vanillamines-local.toml`, or with the Config button in the Mods menu.

## Amethyst
A pickaxe with Silk Touch drops budding amethyst, so you can move it and grow crystals at home. Without Silk Touch it drops nothing, as in vanilla. The kits don't collect it.

A Block of Amethyst can be crafted back into 4 amethyst shards.

## Commands
- `gradlew runClient`: start the game with the mod
- `gradlew runGameTestServer`: run the in-game tests
- `gradlew runVisualCheck`: dig a mine in a normal world, check it, and save screenshots to `run/visual/screenshots`
- `gradlew runShaftCheck`: dig ten minecart shafts in a normal world and ride them down and up, with screenshots in `run/shaft/screenshots`
- `gradlew runGallery`: use a kit in a normal world and save pictures for the store pages to `run/gallery/screenshots`
- `gradlew build`: build the jar into `build/libs`

`runVisualCheck`, `runShaftCheck` and `runGallery` open a game window that can take over the mouse until they finish.

## License
[MIT](LICENSE)
