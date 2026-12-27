# Vanilla Mines

Right-click the ground and get a finished staircase all the way down to bedrock.

No more digging straight down or running out of torches halfway. Craft a **Staircase Kit** in your first few minutes, use it once, and walk down to diamond level.

## Features

- **A real staircase.** 3 blocks wide with proper stairs, and 4 open blocks above every step so you don't hit your head.
- **Lit all the way down.** Torches on both walls, plus a pair at the bottom where you start mining.
- **Water and lava stay out.** Anything next to the staircase that could flow in is walled off, and loose sand or gravel in the ceiling is replaced.
- **You get the ores.** Ores in the way drop at your feet. So do chests and other containers, with everything inside them.
- **Flat bedrock.** Newly generated chunks have one flat layer of bedrock in the Overworld, and on the floor and roof of the Nether. You can turn this off.

## Getting started

1. Craft a **Staircase Kit**.
2. Face the way you want the staircase to go.
3. Right-click the ground.

Each kit digs one staircase. If there's nothing to dig where you click, you keep the kit.

## Recipe

| Item | Ingredients | Makes |
|---|---|---|
| Staircase Kit | Stone pickaxe in the top middle, a torch on each side of it, 6 cobblestone below | 1 |

A worn pickaxe works too, and so does cobbled deepslate or blackstone instead of cobblestone.

## Flat bedrock

Only chunks that generate after you add the mod are flat. Places you've already explored are never changed, and superflat worlds and the End are left alone.

To turn it off, open the Mods menu, choose Vanilla Mines and click Config, or set `flatBedrock` to `false` in `config/vanillamines-local.toml`. On a server, the server's setting counts. Chunks that already generated flat stay flat.

## Good to know

- The staircase goes one block forward for every block down, so from the surface it's about 130 blocks long.
- Stone, dirt and other plain blocks it digs out are not dropped.
- If it passes through a cave, the sides stay open to the cave.
- It digs through anything breakable in its path, including buildings, so check which way you're facing.
- Spawn protection and the world border are respected. Land claims from other mods are not checked.

## Requirements

- Minecraft 26.3 with NeoForge 26.3.0.119 or newer
- Needed on both the client and the server

Free to use in modpacks. Licensed under MIT.
