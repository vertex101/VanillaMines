package com.vanillamines.test;

import com.mojang.logging.LogUtils;
import com.vanillamines.VanillaMines;
import com.vanillamines.registry.ModItems;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Drives the gallery run: uses the kits in a normal world, takes the pictures for the mod's store pages, and quits. */
@EventBusSubscriber(modid = VanillaMines.MOD_ID, value = Dist.CLIENT)
public final class GalleryShots {
    private static final boolean ENABLED = Boolean.getBoolean("vanillamines.gallery");
    private static boolean worldRequested;
    private static int ticks;
    /** The ground block the kit is used on. The staircase goes south from here. */
    private static BlockPos start;
    private static int steps;

    private GalleryShots() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.toastManager().clear();
        if (minecraft.player == null) {
            if (!worldRequested && minecraft.gui.screen() != null && ++ticks > 20) {
                worldRequested = true;
                ticks = 0;
                minecraft.getTutorial().setStep(TutorialSteps.NONE);
                minecraft.options.gamma().set(0.8);
                createWorld(minecraft);
            }
            return;
        }

        minecraft.options.pauseOnLostFocus = false;
        // Keep the pointer in a corner, so that no slot or button is highlighted.
        ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.MouseHandler.class, minecraft.mouseHandler, 1.0, "xpos");
        ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.MouseHandler.class, minecraft.mouseHandler, 1.0, "ypos");
        switch (++ticks) {
            case 5 -> minecraft.gui.hud.toggle();
            case 20 -> onServer(minecraft, GalleryShots::findMeadow);
            // Time for the land around it to generate.
            case 225 -> onServer(minecraft, GalleryShots::holdKitOverGround);
            case 260 -> shoot(minecraft, "preview");
            case 261 -> onServer(minecraft, GalleryShots::dig);
            case 310 -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player));
            case 320 -> shoot(minecraft, "ores_come_to_you");
            case 321 -> minecraft.gui.screen().onClose();
            case 322 -> onServer(minecraft, player -> openCraftingTable(player, "TPTCCCCCC"));
            case 340 -> shoot(minecraft, "recipe_staircase");
            case 341 -> onServer(minecraft, player -> fillGrid(player, "CCCTPTCCC"));
            case 355 -> shoot(minecraft, "recipe_tunnel");
            case 356 -> onServer(minecraft, player -> fillGrid(player, "TCTCPCTCT"));
            case 370 -> shoot(minecraft, "recipe_room");
            case 371 -> minecraft.gui.screen().onClose();
            case 372 -> onServer(minecraft, GalleryShots::digTunnelAndRoom);
            case 380 -> onServer(minecraft, GalleryShots::prepareCamera);
            case 381 -> look(minecraft, 2.8, 3.2, -4.5, 26, 25);
            case 430 -> shoot(minecraft, "entrance");
            case 431 -> look(minecraft, 0.5, -10, 11.5, 0, 38);
            case 470 -> shoot(minecraft, "going_down");
            case 471 -> look(minecraft, 0.5, -17, 18.5, 180, -38);
            case 510 -> shoot(minecraft, "looking_up");
            case 511 -> look(minecraft, 0.1, 0.2 - steps + 1, steps + 0.6, 0, 6);
            case 550 -> shoot(minecraft, "tunnel");
            case 551 -> look(minecraft, 11.3, 1.2 - steps + 1, steps - 1 + 10.3, 132, 14);
            case 590 -> shoot(minecraft, "mine_room");
            case 591 -> {
                // Otherwise the game skips drawing land it still takes for hidden.
                minecraft.smartCull = false;
                onServer(minecraft, GalleryShots::cutOpen);
            }
            case 592 -> look(minecraft, 27, -13, 17, 90, 5);
            case 770 -> shoot(minecraft, "cutaway");
            case 780 -> minecraft.stop();
            default -> {}
        }
    }

    private static void createWorld(Minecraft minecraft) {
        minecraft.createWorldOpenFlows().createFreshLevel(
                "gallery_" + System.currentTimeMillis(),
                new LevelSettings("Gallery", GameType.SURVIVAL,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(1L, true, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                minecraft.gui.screen());
    }

    /** Looks for open, flat grass in the nearest plains, and brings the player there. */
    private static void findMeadow(ServerPlayer player) {
        ServerLevel level = player.level();
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(), "time set noon");
        BlockPos plains = level.findClosestBiome3d(biome -> biome.is(Biomes.PLAINS), player.blockPosition(), 3200, 32, 64).getFirst();
        for (int radius = 0; radius <= 160 && start == null; radius += 4) {
            for (int x = -radius; x <= radius && start == null; x += 4) {
                for (int z = -radius; z <= radius && start == null; z += 4) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == radius && isMeadow(level, ground(level, plains.offset(x, 0, z)))) {
                        start = ground(level, plains.offset(x, 0, z));
                    }
                }
            }
        }
        LogUtils.getLogger().info("GALLERY plains {}, start {}", plains, start);
        player.teleportTo(level, start.getX() + 0.5, start.getY() + 1, start.getZ() - 1.5, Set.of(), 0, 30, true);
    }

    private static BlockPos ground(ServerLevel level, BlockPos pos) {
        // Heights are only known in loaded chunks.
        level.getChunk(pos);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos).below();
    }

    private static boolean isMeadow(ServerLevel level, BlockPos middle) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -5; z <= 12; z++) {
                BlockPos ground = ground(level, middle.offset(x, 0, z));
                // Flat where the entrance goes, gentle slopes around it.
                int slope = Math.abs(x) <= 2 && z >= -1 && z <= 5 ? 0 : 2;
                if (Math.abs(ground.getY() - middle.getY()) > slope || !level.getBlockState(ground).is(Blocks.GRASS_BLOCK)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void dig(ServerPlayer player) {
        ItemStack kit = new ItemStack(ModItems.STAIRCASE_KIT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        player.setYRot(0);
        kit.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(start), Direction.UP, start, false)));
        while (player.level().getBlockState(start.south(steps).below(steps)).getBlock() instanceof StairBlock) {
            steps++;
        }
        LogUtils.getLogger().info("GALLERY dug {} steps", steps);
    }

    private static void holdKitOverGround(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAIRCASE_KIT.get()));
        player.teleportTo(player.level(), start.getX() + 0.5, start.getY() + 1, start.getZ() - 2.6, Set.of(), 0, 27, true);
    }

    /** The recipe's grid from left to right and top to bottom: Torch, stone Pickaxe or Cobblestone. */
    private static void openCraftingTable(ServerPlayer player, String recipe) {
        BlockPos table = player.blockPosition().west(2);
        player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        player.openMenu(player.level().getBlockState(table).getMenuProvider(player.level(), table));
        fillGrid(player, recipe);
    }

    private static void fillGrid(ServerPlayer player, String recipe) {
        for (int slot = 0; slot < recipe.length(); slot++) {
            Item item = switch (recipe.charAt(slot)) {
                case 'T' -> Items.TORCH;
                case 'P' -> Items.STONE_PICKAXE;
                default -> Items.COBBLESTONE;
            };
            // Slot 0 is the result.
            player.containerMenu.getSlot(slot + 1).set(new ItemStack(item));
        }
    }

    /** Carries on from the last stair with the other two kits. */
    private static void digTunnelAndRoom(ServerPlayer player) {
        player.level().setBlockAndUpdate(player.blockPosition().west(2), Blocks.AIR.defaultBlockState());
        BlockPos bottom = start.south(steps - 1).below(steps - 1);
        useOnWall(player, ModItems.TUNNEL_KIT.get(), bottom, 0.5, bottom.south().above(), Direction.NORTH);
        useOnWall(player, ModItems.ROOM_KIT.get(), bottom.south(6), 0, bottom.offset(2, 1, 6), Direction.WEST);
    }

    private static void useOnWall(ServerPlayer player, Item kit, BlockPos from, double height, BlockPos wall, Direction face) {
        player.teleportTo(player.level(), from.getX() + 0.5, from.getY() + height, from.getZ() + 0.75, Set.of(), face.getOpposite().toYRot(), 0, true);
        ItemStack stack = new ItemStack(kit);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.OFF_HAND, new BlockHitResult(Vec3.atCenterOf(wall), face, wall, false)));
    }

    private static void prepareCamera(ServerPlayer player) {
        player.setGameMode(GameType.SPECTATOR);
    }

    /** Takes away the land on the east side, up to the staircase, to show it from the side. */
    private static void cutOpen(ServerPlayer player) {
        ServerLevel level = player.level();
        // Without updates, so that nothing flows or falls into view.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (BlockPos pos : BlockPos.betweenClosed(start.offset(1, -48, -36), start.offset(36, 16, 64))) {
            boolean stairs = pos.getX() == start.getX() + 1 && level.getBlockState(pos).getBlock() instanceof StairBlock;
            boolean belowStairs = pos.getX() == start.getX() + 1 && (pos.getZ() < start.getZ() || start.getY() - pos.getY() > pos.getZ() - start.getZ());
            boolean landAbove = pos.getX() == start.getX() + 1 && start.getY() - pos.getY() < pos.getZ() - start.getZ() - 4;
            if (!stairs && !belowStairs && !landAbove && !level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
            }
        }
    }

    /** Moves the camera to a place relative to the start; yaw 0 looks down the staircase. */
    private static void look(Minecraft minecraft, double x, double y, double z, float yaw, float pitch) {
        onServer(minecraft, player -> player.teleportTo(player.level(), start.getX() + x, start.getY() + y, start.getZ() + z,
                Set.of(), yaw, pitch, true));
    }

    private static void onServer(Minecraft minecraft, Consumer<ServerPlayer> action) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void shoot(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }
}
