package com.vanillamines.test;

import com.mojang.logging.LogUtils;
import com.vanillamines.VanillaMines;
import com.vanillamines.mine.MinecartShaft;
import com.vanillamines.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Drives the shaftCheck run: a player rides a minecart shaft to bedrock and back in a normal world, while armor stands do
 * the same in other shafts nearby, to cover more kinds of ground. Does nothing in other runs.
 */
@EventBusSubscriber(modid = VanillaMines.MOD_ID, value = Dist.CLIENT)
public final class ShaftCheck {
    private static final boolean ENABLED = Boolean.getBoolean("vanillamines.shaftCheck");
    private static final int TIMEOUT = 1000;

    private enum Phase { PREPARE, DOWN, UP, DONE }

    private static final int OTHER_SHAFTS = 9;

    /** A shaft with an armor stand in its minecart. */
    private static final class Ride {
        private final BlockPos start;
        private final BlockPos bottom;
        private final Minecart cart;
        private boolean down = true;
        private boolean done;
        private int ticks;
        private int still;
        private double highest = -100;
        private boolean fellBack;
        private Vec3 last = Vec3.ZERO;

        private Ride(BlockPos start, BlockPos bottom, Minecart cart) {
            this.start = start;
            this.bottom = bottom;
            this.cart = cart;
        }

        private void tick(ServerLevel level) {
            if (done) {
                return;
            }
            ticks++;
            Vec3 position = cart.position();
            still = position.distanceTo(last) < 0.001 ? still + 1 : 0;
            last = position;
            // Going up, the first moment it goes down again tells where the trouble is.
            highest = down ? -100 : Math.max(highest, position.y);
            if (!down && !fellBack && position.y < highest - 1) {
                fellBack = true;
                LogUtils.getLogger().info("VISUAL CHECK shaft at x {} turned back at height {}, {}, near {}", start.getX(), highest, position,
                        level.getEntities(cart, cart.getBoundingBox().inflate(4), entity -> !entity.isPassengerOfSameVehicle(cart)));
            }
            if (still < 40) {
                return;
            }
            boolean there = cart.blockPosition().equals(down ? bottom : start.south().above());
            VisualCheck.report("shaft at x " + start.getX() + (down ? " down, " : " up, ") + ticks + " ticks", there);
            if (!there) {
                describe(level, start, bottom, position);
                done = true;
            } else if (down) {
                down = false;
                ticks = 0;
                still = 0;
                press(level, bottom.south().above());
            } else {
                done = true;
            }
        }
    }

    private static final List<Ride> RIDES = new ArrayList<>();
    private static boolean worldRequested;
    private static int ticks;
    private static BlockPos start;
    private static BlockPos bottom;
    private static volatile Phase phase = Phase.PREPARE;
    private static volatile boolean arrived;
    /** Ticks for which the minecart has not moved. */
    private static volatile int stalled;
    private static Vec3 lastPosition = Vec3.ZERO;

    private ShaftCheck() {}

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
                VisualCheck.createWorld(minecraft);
            }
            return;
        }

        minecraft.options.pauseOnLostFocus = false;
        minecraft.mouseHandler.releaseMouse();
        ticks++;
        if (phase == Phase.PREPARE) {
            switch (ticks) {
                case 40 -> VisualCheck.onServer(minecraft, ShaftCheck::prepare);
                case 75 -> VisualCheck.shoot(minecraft, "1_preview");
                case 76 -> VisualCheck.onServer(minecraft, ShaftCheck::dig);
                case 110 -> VisualCheck.shoot(minecraft, "2_top_station");
                case 111 -> VisualCheck.onServer(minecraft, ShaftCheck::getIn);
                case 120 -> next(minecraft, Phase.DOWN, start.above(2));
                default -> {}
            }
            return;
        }

        if (minecraft.getSingleplayerServer() != null) {
            VisualCheck.onServer(minecraft, player -> RIDES.forEach(ride -> ride.tick(player.level())));
        }
        if (phase == Phase.DONE && (ticks > TIMEOUT || RIDES.stream().allMatch(ride -> ride.done))) {
            VisualCheck.report("all shafts finished", RIDES.stream().allMatch(ride -> ride.done));
            minecraft.stop();
            return;
        }
        if (phase == Phase.DOWN && ticks == 80) {
            VisualCheck.shoot(minecraft, "3_riding_down");
        }
        if (phase == Phase.UP && ticks == 250) {
            VisualCheck.shoot(minecraft, "5_riding_up");
        }
        if (phase != Phase.DONE) {
            VisualCheck.onServer(minecraft, player -> checkArrival(player, phase == Phase.DOWN ? bottom : start.south().above()));
            if (arrived || stalled > 60 || ticks > TIMEOUT) {
                VisualCheck.report("ride " + phase + " took " + ticks + " ticks", arrived);
                if (phase == Phase.DOWN) {
                    VisualCheck.shoot(minecraft, "4_bottom_station");
                    next(minecraft, Phase.UP, bottom.south().above());
                } else {
                    phase = Phase.DONE;
                    ticks = 0;
                }
            }
        }
    }

    private static void next(Minecraft minecraft, Phase next, BlockPos button) {
        phase = next;
        ticks = 0;
        arrived = false;
        stalled = 0;
        VisualCheck.onServer(minecraft, player -> {
            press(player.level(), button);
            if (next == Phase.DOWN) {
                RIDES.forEach(ride -> press(player.level(), ride.start.above(2)));
            }
        });
    }

    private static void press(ServerLevel level, BlockPos button) {
        BlockState state = level.getBlockState(button);
        ((ButtonBlock) state.getBlock()).press(state, level, button, null);
    }

    /** Logs what is around a stuck minecart, and every step whose rail is not as it should be. */
    private static void describe(ServerLevel level, BlockPos start, BlockPos bottom, Vec3 position) {
        BlockPos middle = BlockPos.containing(position);
        LogUtils.getLogger().info("VISUAL CHECK stuck at {}", position);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(middle).inflate(3))) {
            LogUtils.getLogger().info("VISUAL CHECK   entity {} at {}, riding {}", entity.getType(), entity.position(), entity.getVehicle());
        }
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(0, -3, -2), middle.offset(0, 2, 2))) {
            LogUtils.getLogger().info("VISUAL CHECK   {} {}", pos.toShortString(), level.getBlockState(pos));
        }
        for (int step = 0; start.getY() - step >= bottom.getY(); step++) {
            BlockState rail = level.getBlockState(start.south(MinecartShaft.TOP_STATION + step).below(step));
            if (!rail.toString().contains("ascending_north") || rail.toString().contains("powered=false")) {
                LogUtils.getLogger().info("VISUAL CHECK   step {} has {}", step, rail);
            }
        }
    }

    private static void prepare(ServerPlayer player) {
        ServerLevel level = player.level();
        // A place where a shaft once failed, since the seed is always the same.
        start = ground(level, new BlockPos(154, 0, 170));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SHAFT_KIT.get()));
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(level, start.getX() + 0.5, start.getY() + 1.6, start.getZ() - 1.6, Set.of(), 0, 48, true);
    }

    private static BlockPos ground(ServerLevel level, BlockPos pos) {
        level.getChunk(pos);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos).below();
        while (level.getBlockState(ground).is(BlockTags.LOGS) || level.getBlockState(ground).isAir()) {
            ground = ground.below();
        }
        return ground;
    }

    private static BlockPos bottomBrake(ServerLevel level, BlockPos start) {
        int slope = 0;
        while (level.getBlockState(start.south(MinecartShaft.TOP_STATION + slope).below(slope)).getBlock() instanceof BaseRailBlock) {
            slope++;
        }
        // The first booster is one block on from the last step, on the same level, and the brake three after that.
        return start.south(MinecartShaft.TOP_STATION + slope + 3).below(slope - 1);
    }

    private static void digOthers(ServerLevel level) {
        for (int index = 1; index <= OTHER_SHAFTS; index++) {
            BlockPos other = ground(level, start.east((index % 2 == 0 ? 1 : -1) * 12 * ((index + 1) / 2)));
            for (int z = other.getZ() >> 4; z <= other.getZ() + 150 >> 4; z++) {
                level.setChunkForced(other.getX() >> 4, z, true);
                level.setChunkForced((other.getX() >> 4) - 1, z, true);
                level.setChunkForced((other.getX() >> 4) + 1, z, true);
            }
            MinecartShaft.plan(level, other, Direction.SOUTH).dig(Vec3.atCenterOf(other.above(2)));
            Minecart cart = level.getEntitiesOfClass(Minecart.class, new AABB(other.south().above())).getFirst();
            ArmorStand rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            rider.setPos(cart.position());
            level.addFreshEntity(rider);
            rider.startRiding(cart, true, true);
            RIDES.add(new Ride(other, bottomBrake(level, other), cart));
        }
    }

    private static void dig(ServerPlayer player) {
        ServerLevel level = player.level();
        // Whoever is at the computer may have moved the mouse or changed the slot.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SHAFT_KIT.get()));
        player.setYRot(0);
        long before = System.nanoTime();
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(start), Direction.UP, start, false)));
        long millis = (System.nanoTime() - before) / 1_000_000;
        bottom = bottomBrake(level, start);
        LogUtils.getLogger().info("VISUAL CHECK shaft from {} to {} in {} ms", start, bottom, millis);
        digOthers(level);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static void getIn(ServerPlayer player) {
        Minecart cart = player.level().getEntitiesOfClass(Minecart.class, new AABB(start.south().above())).getFirst();
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.startRiding(cart, true, true);
    }

    private static void checkArrival(ServerPlayer player, BlockPos station) {
        Entity cart = player.getVehicle();
        if (ticks % 40 == 0 || stalled == 59) {
            LogUtils.getLogger().info("VISUAL CHECK player tick {} at {}, in {}, speed {}", ticks, player.position(), cart, cart == null ? null : cart.getDeltaMovement());
        }
        if (stalled == 59) {
            describe(player.level(), start, bottom, player.position());
        }
        if (cart != null && cart.blockPosition().equals(station) && cart.getDeltaMovement().horizontalDistance() < 0.001) {
            arrived = true;
        }
        Vec3 position = cart == null ? Vec3.ZERO : cart.position();
        stalled = position.distanceTo(lastPosition) < 0.001 ? stalled + 1 : 0;
        lastPosition = position;
    }
}
