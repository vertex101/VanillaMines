# Vanilla Mines

One-use kits that dig a whole mine for you: a staircase or a minecart ride down to bedrock, long tunnels, and a room to set up in.

No more digging straight down or running out of torches halfway. Craft a **Staircase Kit** in your first few minutes, right-click the ground, and walk down to diamond level.

## The kits

- **Staircase Kit:** use it on the ground. Digs real stairs all the way to bedrock, 3 blocks wide, with 4 open blocks above every step so you don't hit your head.
- **Minecart Shaft Kit:** use it on the ground. Digs a sloped shaft to bedrock with a powered track already laid, stairs on both sides, and a minecart waiting at the top. Press a button to ride down, and another to ride back up.
- **Tunnel Kit:** use it on a wall. Digs a level tunnel 3 wide, 3 tall and 64 long, and puts down a floor where it crosses a cave. At the bottom of a staircase it carries on level with the last step.
- **Mine Room Kit:** use it on a wall. Digs a 9x9 room behind it, 4 tall, with a doorway. Holes in its walls, floor and ceiling are filled in, so nothing wanders in from a cave.

## Features

- **See it before you dig.** While you hold a kit, an outline shows where it will dig, even through walls. It turns red if bedrock is in the way.
- **Lit all the way.** Every kit puts torches on the walls.
- **Water and lava stay out.** Anything next to the kit's path that could flow in is walled off, and loose sand or gravel in the ceiling is replaced.
- **You get the ores.** Ores in the way drop at your feet. So do chests and other containers, with everything inside them.
- **Flat bedrock.** Newly generated chunks have one flat layer of bedrock in the Overworld, and on the floor and roof of the Nether. You can turn this off.
- **Movable budding amethyst.** Mine it with a Silk Touch pickaxe to take it home and grow crystals there.
- **Amethyst blocks turn back into shards.** Put a Block of Amethyst in a crafting grid to get its 4 shards back.

## Getting started

1. Craft a **Staircase Kit**, face the way you want to go, and right-click the ground.
2. Walk down, and use a **Tunnel Kit** on the wall at the bottom.
3. Use a **Mine Room Kit** on the side of the tunnel for your chests, furnaces and bed.
4. Once you have some iron, gold and redstone, use a **Minecart Shaft Kit** so you can ride instead of walk.

Each kit digs once. If it can't dig where you click, you keep it.

## Recipes

T = torch, P = stone pickaxe, C = cobblestone, I = iron ingot, G = gold ingot, M = minecart, R = redstone dust

| Kit | Top row | Middle row | Bottom row |
|---|---|---|---|
| Staircase Kit | T P T | C C C | C C C |
| Minecart Shaft Kit | I P I | G M G | R C R |
| Tunnel Kit | C C C | T P T | C C C |
| Mine Room Kit | T C T | C P C | T C T |

A worn pickaxe works too, and so does cobbled deepslate or blackstone instead of cobblestone.

## Flat bedrock

Only chunks that generate after you add the mod are flat. Places you've already explored are never changed, and superflat worlds and the End are left alone.

Chunks that already generated flat stay flat if you turn it off later.

## Settings

Open the Mods menu, choose Vanilla Mines and click Config, or edit the files in the `config` folder:

- `flatBedrock` in `vanillamines-local.toml`. On a server, the server's setting counts.
- `showPreview` in `vanillamines-client.toml`, for each player.

## Good to know

- The staircase and the minecart shaft go one block forward for every block down, so from the surface they're about 130 blocks long.
- The minecart shaft needs no fuel or wiring. It comes with one minecart, which stays where you leave it.
- Kits dig through anything breakable in their path, including buildings, so check the outline first.
- A Mine Room Kit also closes openings to your own tunnels, except at its doorway.
- Stone, dirt and other plain blocks are not dropped. Neither is budding amethyst, so mine that by hand with Silk Touch before you dig through a geode.
- Where a staircase, shaft or tunnel passes through a cave, its sides stay open to the cave.
- Spawn protection and the world border are respected. Land claims from other mods are not checked.

## Requirements

- Minecraft 26.3 with NeoForge 26.3.0.119 or newer
- Needed on both the client and the server

Free to use in modpacks. Licensed under MIT.
