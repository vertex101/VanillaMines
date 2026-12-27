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
import net.minecraft.world.level.block.WallTorchBlock;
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

/** Drives the gallery run: uses a kit in a normal world, takes the pictures for the mod's store pages, and quits. */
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
            case 240 -> onServer(minecraft, GalleryShots::dig);
            case 290 -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player));
            case 300 -> shoot(minecraft, "ores_come_to_you");
            case 301 -> minecraft.gui.screen().onClose();
            case 302 -> onServer(minecraft, GalleryShots::openCraftingTable);
            case 320 -> shoot(minecraft, "recipe");
            case 321 -> minecraft.gui.screen().onClose();
            case 322 -> onServer(minecraft, GalleryShots::prepareCamera);
            case 323 -> look(minecraft, 2.8, 3.2, -4.5, 26, 25);
            case 370 -> shoot(minecraft, "entrance");
            case 371 -> look(minecraft, 0.5, -10, 11.5, 0, 38);
            case 410 -> shoot(minecraft, "going_down");
            case 411 -> look(minecraft, 0.5, -17, 18.5, 180, -38);
            case 450 -> shoot(minecraft, "looking_up");
            case 451 -> onServer(minecraft, GalleryShots::digRoom);
            case 452 -> look(minecraft, 2.6, 2.8 - steps, steps + 9, 166, 12);
            case 500 -> shoot(minecraft, "flat_bedrock");
            case 501 -> {
                // Otherwise the game skips drawing land it still takes for hidden.
                minecraft.smartCull = false;
                onServer(minecraft, GalleryShots::cutOpen);
            }
            case 502 -> look(minecraft, 27, -13, 17, 90, 5);
            case 680 -> shoot(minecraft, "cutaway");
            case 690 -> minecraft.stop();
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

    private static void openCraftingTable(ServerPlayer player) {
        BlockPos table = player.blockPosition().west(2);
        player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        player.openMenu(player.level().getBlockState(table).getMenuProvider(player.level(), table));
        Item[] recipe = {
                Items.TORCH, Items.STONE_PICKAXE, Items.TORCH,
                Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE,
                Items.COBBLESTONE, Items.COBBLESTONE, Items.COBBLESTONE};
        for (int slot = 0; slot < recipe.length; slot++) {
            // Slot 0 is the result.
            player.containerMenu.getSlot(slot + 1).set(new ItemStack(recipe[slot]));
        }
    }

    private static void prepareCamera(ServerPlayer player) {
        player.level().setBlockAndUpdate(player.blockPosition().west(2), Blocks.AIR.defaultBlockState());
        player.setGameMode(GameType.SPECTATOR);
    }

    /** A small mined-out room at the bottom, to show the bedrock floor. */
    private static void digRoom(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos corner = start.south(steps).below(steps - 1);
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-6, 0, -1), corner.offset(6, 4, 10))) {
            boolean wall = Math.abs(pos.getX() - corner.getX()) == 6 || pos.getY() == corner.getY() + 4 || pos.getZ() == corner.getZ() + 10;
            if (pos.getZ() < corner.getZ()) {
                continue;
            }
            if (!wall) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            } else if (!level.getBlockState(pos).isSolidRender()) {
                level.setBlockAndUpdate(pos, Blocks.DEEPSLATE.defaultBlockState());
            }
        }
        for (int z : new int[] {2, 7}) {
            level.setBlockAndUpdate(corner.offset(-5, 2, z), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(corner.offset(5, 2, z), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST));
        }
        for (int x : new int[] {-3, 3}) {
            level.setBlockAndUpdate(corner.offset(x, 2, 0), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH));
        }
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
