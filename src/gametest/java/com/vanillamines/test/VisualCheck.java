package com.vanillamines.test;

import com.mojang.logging.LogUtils;
import com.vanillamines.Config;
import com.vanillamines.VanillaMines;
import com.vanillamines.registry.ModItems;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Drives the visualCheck run: digs a staircase in a normal world, takes screenshots, and quits. Does nothing in other runs. */
@EventBusSubscriber(modid = VanillaMines.MOD_ID, value = Dist.CLIENT)
public final class VisualCheck {
    private static final boolean ENABLED = Boolean.getBoolean("vanillamines.visualCheck");
    private static boolean worldRequested;
    private static int ticks;
    private static BlockPos start;
    private static int steps;

    private VisualCheck() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            if (!worldRequested && minecraft.gui.screen() != null && ++ticks > 20) {
                worldRequested = true;
                ticks = 0;
                createWorld(minecraft);
            }
            return;
        }

        minecraft.options.pauseOnLostFocus = false;
        switch (++ticks) {
            case 60 -> onServer(minecraft, VisualCheck::dig);
            case 120 -> onServer(minecraft, player -> view(player, -4, 3.5, 25));
            case 180 -> shoot(minecraft, "1_entrance");
            case 181 -> onServer(minecraft, player -> view(player, 20, 1, 40));
            case 260 -> shoot(minecraft, "2_going_down");
            case 261 -> onServer(minecraft, player -> view(player, steps / 2, 1, 40));
            case 340 -> shoot(minecraft, "3_halfway");
            case 341 -> onServer(minecraft, player -> view(player, steps - 6, 1, 40));
            case 420 -> shoot(minecraft, "4_bottom");
            case 421 -> onServer(minecraft, VisualCheck::check);
            case 422 -> onServer(minecraft, VisualCheck::checkBedrock);
            case 440 -> onServer(minecraft, player -> minecraft.execute(minecraft::stop));
            default -> {}
        }
    }

    private static void createWorld(Minecraft minecraft) {
        minecraft.createWorldOpenFlows().createFreshLevel(
                "visual_check_" + System.currentTimeMillis(),
                new LevelSettings("Visual check", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(Long.getLong("vanillamines.seed", 1L), true, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                minecraft.gui.screen());
    }

    private static void dig(ServerPlayer player) {
        ServerLevel level = player.level();
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.setYRot(0);
        start = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition().south(2)).below();
        // Not on top of a tree.
        while (level.getBlockState(start).is(BlockTags.LOGS) || level.getBlockState(start).isAir()) {
            start = start.below();
        }
        ItemStack kit = new ItemStack(ModItems.STAIRCASE_KIT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        long before = System.nanoTime();
        kit.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(start), Direction.UP, start, false)));
        long millis = (System.nanoTime() - before) / 1_000_000;
        while (level.getBlockState(step(steps)).getBlock() instanceof StairBlock) {
            steps++;
        }
        LogUtils.getLogger().info("VISUAL CHECK dug {} steps from {} to {} in {} ms", steps, start, step(steps - 1), millis);
        LogUtils.getLogger().info("VISUAL CHECK drops: {}", level.getEntitiesOfClass(ItemEntity.class,
                AABB.encapsulatingFullBlocks(start, step(steps)).inflate(6)).stream().map(ItemEntity::getItem).toList());
    }

    private static BlockPos step(int step) {
        return start.south(step).below(step);
    }

    /** After about 18 seconds of the world running: nothing may have flowed or fallen in. */
    private static void check(ServerPlayer player) {
        LogUtils.getLogger().info("VISUAL CHECK picked up: {}", player.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).toList());
        int blocked = 0;
        int torches = 0;
        int darkest = 15;
        for (int step = 0; step < steps; step++) {
            for (int side = -1; side <= 1; side++) {
                BlockPos pos = step(step).east(side);
                blocked += player.level().getBlockState(pos).getBlock() instanceof StairBlock ? 0 : 1;
                int light = player.level().getBrightness(LightLayer.BLOCK, pos.above());
                darkest = Math.min(darkest, light);
                if (side == 0 && light < 4) {
                    LogUtils.getLogger().info("VISUAL CHECK dim step {}: torchlight {}, daylight {}", step, light,
                            player.level().getBrightness(LightLayer.SKY, pos.above()));
                }
                for (int up = 1; up <= 4; up++) {
                    if (player.level().getBlockState(pos.above(up)).is(Blocks.WALL_TORCH)) {
                        torches++;
                    } else if (!player.level().getBlockState(pos.above(up)).isAir()) {
                        blocked++;
                        LogUtils.getLogger().info("VISUAL CHECK found {} at step {}", player.level().getBlockState(pos.above(up)), step);
                    }
                }
            }
        }
        LogUtils.getLogger().info("VISUAL CHECK {} torches, darkest stair has light {}", torches, darkest);
        LogUtils.getLogger().info("VISUAL CHECK staircase clear: {}", steps > 0 && blocked == 0 ? "PASSED" : "FAILED");
    }

    private static void checkBedrock(ServerPlayer player) {
        ServerLevel overworld = player.level();
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        int chunkX = start.getX() >> 4;
        int chunkZ = start.getZ() >> 4;
        int bumps = 0;
        int holes = 0;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                LevelChunk chunk = overworld.getChunk(chunkX + x, chunkZ + z);
                bumps += bedrock(chunk, -63, -59);
                holes += 256 - bedrock(chunk, -64, -64);
            }
        }
        report("flat Overworld", bumps == 0 && holes == 0);

        LevelChunk netherChunk = nether.getChunk(0, 0);
        report("flat Nether", bedrock(netherChunk, 1, 126) == 0 && bedrock(netherChunk, 0, 0) == 256 && bedrock(netherChunk, 127, 127) == 256);

        Config.FLAT_BEDROCK.set(false);
        LevelChunk vanilla = overworld.getChunk(chunkX + 100, chunkZ);
        LevelChunk vanillaNether = nether.getChunk(100, 0);
        report("setting off", bedrock(vanilla, -63, -60) > 0 && bedrock(vanillaNether, 1, 4) > 0 && bedrock(vanillaNether, 123, 126) > 0);
        Config.FLAT_BEDROCK.set(true);

        // The same bumpy chunk, first as if loaded from disk and then as if just generated.
        int before = bedrock(vanilla, -63, -60);
        NeoForge.EVENT_BUS.post(new ChunkEvent.Load(vanilla, false));
        report("existing chunk unchanged", bedrock(vanilla, -63, -60) == before);
        NeoForge.EVENT_BUS.post(new ChunkEvent.Load(vanilla, true));
        report("new chunk flattened", bedrock(vanilla, -63, -60) == 0);
    }

    private static int bedrock(LevelChunk chunk, int fromY, int toY) {
        int count = 0;
        for (int y = fromY; y <= toY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    count += chunk.getBlockState(new BlockPos(chunk.getPos().getBlockX(x), y, chunk.getPos().getBlockZ(z))).is(Blocks.BEDROCK) ? 1 : 0;
                }
            }
        }
        return count;
    }

    private static void report(String check, boolean passed) {
        LogUtils.getLogger().info("VISUAL CHECK {}: {}", check, passed ? "PASSED" : "FAILED");
    }

    private static void view(ServerPlayer player, int step, double height, float pitch) {
        BlockPos pos = step(Math.max(step, 0));
        double back = Math.min(step, 0);
        player.teleportTo(player.level(), pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5 + back, Set.of(), 0.0F, pitch, true);
    }

    private static void onServer(Minecraft minecraft, java.util.function.Consumer<ServerPlayer> action) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void shoot(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }
}
