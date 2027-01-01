package com.vanillamines.mine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

/**
 * What a kit is going to dig. It is worked out first, on the server to dig it and on the client to preview it,
 * and changes nothing until {@link #dig}.
 */
public final class Excavation {
    /** Blocks from one torch to the next on the same wall. */
    public static final int TORCH_SPACING = 8;

    /** Places for torches on one wall, from the entrance to the end. */
    private record TorchLine(List<BlockPos> spots, Direction wall) {}

    /** A line of the preview. */
    public record Line(Vec3 from, Vec3 to) {}

    private final Level level;
    private final Set<BlockPos> open = new LinkedHashSet<>();
    private final Map<BlockPos, Direction> stairs = new LinkedHashMap<>();
    private final Set<BlockPos> solid = new LinkedHashSet<>();
    private final Set<BlockPos> supports = new LinkedHashSet<>();
    private final Map<BlockPos, BlockState> fixtures = new LinkedHashMap<>();
    private final List<TorchLine> torchLines = new ArrayList<>();
    private final Map<BlockPos, Direction> torches = new LinkedHashMap<>();
    private List<Line> outline = List.of();
    private @Nullable BlockPos minecart;
    private int length;
    private @Nullable String problem;

    Excavation(Level level) {
        this.level = level;
    }

    /** False for bedrock and other blocks that can't be broken. */
    boolean canDig(BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getBlockState(pos).getDestroySpeed(level, pos) >= 0;
    }

    void open(BlockPos pos) {
        open.add(pos);
    }

    /** A stair with its high side in the given direction. */
    void stair(BlockPos pos, Direction highSide) {
        stairs.put(pos, highSide);
    }

    /** Must be a block in the end: air, liquids and plants there are filled in. */
    void solid(BlockPos pos) {
        solid.add(pos);
    }

    /** Must be a whole block that carries rails and redstone power. Anything less is replaced. */
    void support(BlockPos pos) {
        supports.add(pos);
    }

    /** Placed exactly like this once everything is dug, in the order they were added. */
    void fixture(BlockPos pos, BlockState state) {
        fixtures.put(pos, state);
    }

    /** Puts a minecart on the rail there. */
    void minecart(BlockPos pos) {
        minecart = pos;
    }

    void removeDugFromSolid() {
        solid.removeAll(dugBlocks());
    }

    void torchLine(List<BlockPos> spots, Direction wall) {
        torchLines.add(new TorchLine(spots, wall));
    }

    void torch(BlockPos pos, Direction wall) {
        torches.put(pos, wall);
    }

    void length(int length) {
        this.length = length;
    }

    Excavation problem(String problem) {
        this.problem = problem;
        return this;
    }

    /**
     * Simplifies the preview to a passage along these points, which are in the middle of the floor.
     * Outlining over a hundred steps one by one would hide everything behind the lines.
     */
    void outlineAlong(List<Vec3> floor, Direction right, double halfWidth, double height) {
        Vec3 side = Vec3.atLowerCornerOf(right.getUnitVec3i()).scale(halfWidth);
        Vec3 up = new Vec3(0, height, 0);
        List<Line> lines = new ArrayList<>();
        for (int index = 0; index < floor.size(); index++) {
            Vec3 left = floor.get(index).subtract(side);
            Vec3 rightEdge = floor.get(index).add(side);
            lines.add(new Line(left, rightEdge));
            lines.add(new Line(left.add(up), rightEdge.add(up)));
            if (index == 0 || index == floor.size() - 1) {
                lines.add(new Line(left, left.add(up)));
                lines.add(new Line(rightEdge, rightEdge.add(up)));
            }
            if (index > 0) {
                Vec3 back = floor.get(index - 1).subtract(floor.get(index));
                for (Vec3 corner : List.of(left, rightEdge, left.add(up), rightEdge.add(up))) {
                    lines.add(new Line(corner.add(back), corner));
                }
            }
        }
        outline = lines;
    }

    /** A simplified shape for the preview, or empty to outline the dug blocks exactly. */
    public List<Line> outline() {
        return outline;
    }

    /** How many blocks it goes forward. */
    public int length() {
        return length;
    }

    /** Why it can't be dug, or null if it can. */
    public @Nullable Component problem() {
        return problem == null ? null : Component.translatable("message.vanillamines." + problem);
    }

    /** Every block that is dug out, including the ones that become stairs. */
    public Set<BlockPos> dugBlocks() {
        Set<BlockPos> all = new HashSet<>(open);
        all.addAll(stairs.keySet());
        return all;
    }

    /** False if any of it is inside spawn protection or outside the world border. */
    public boolean mayDig(Player player) {
        return dugBlocks().stream().allMatch(pos -> level.mayInteract(player, pos));
    }

    /** Digs it out. What ores and containers drop appears at the given place, such as the player's feet. */
    public void dig(Vec3 dropsAt) {
        ServerLevel server = (ServerLevel) level;
        // Before digging, so that nothing can flow or fall in.
        for (BlockPos pos : solid) {
            if (level.getBlockState(pos).canBeReplaced()) {
                placeStone(pos);
            }
        }
        sealWalls();
        open.forEach(pos -> clear(server, pos, dropsAt));
        stairs.forEach((pos, highSide) -> {
            clear(server, pos, dropsAt);
            Block block = isDeep(pos) ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.COBBLESTONE_STAIRS;
            level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(StairBlock.FACING, highSide));
        });
        for (BlockPos pos : supports) {
            BlockState state = level.getBlockState(pos);
            if (!state.isRedstoneConductor(level, pos) || !state.isFaceSturdy(level, pos, Direction.UP) || state.getBlock() instanceof Fallable) {
                clear(server, pos, dropsAt);
                placeStone(pos);
            }
        }
        // Without updates: rails would bend towards whatever is there while the track is only half built.
        fixtures.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE));
        if (minecart != null) {
            Minecart cart = AbstractMinecart.createMinecart(level, minecart.getX() + 0.5, minecart.getY() + 0.0625, minecart.getZ() + 0.5,
                    EntityTypes.MINECART, EntitySpawnReason.DISPENSER, new ItemStack(Items.MINECART), null);
            if (cart != null) {
                level.addFreshEntity(cart);
            }
        }
        torchLines.forEach(this::placeTorches);
        torches.forEach(this::placeTorch);
    }

    /** Where a cave leaves no wall to hold a torch, it goes on the next place that has one. */
    private void placeTorches(TorchLine line) {
        int sinceLast = TORCH_SPACING / 2;
        for (int index = 0; index < line.spots.size(); index++, sinceLast++) {
            // The end is always lit, unless there is a torch right before it.
            boolean lightEnd = index == line.spots.size() - 1 && sinceLast > 2;
            if ((sinceLast >= TORCH_SPACING || lightEnd) && placeTorch(line.spots.get(index), line.wall)) {
                sinceLast = 0;
            }
        }
    }

    private boolean placeTorch(BlockPos pos, Direction wall) {
        BlockState torch = Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, wall.getOpposite());
        return torch.canSurvive(level, pos) && level.setBlockAndUpdate(pos, torch);
    }

    /** Replaces water, lava, and loose blocks in the ceiling that touch the dug out space. */
    private void sealWalls() {
        Set<BlockPos> inside = dugBlocks();
        for (BlockPos pos : inside) {
            for (Direction side : Direction.values()) {
                BlockPos wall = pos.relative(side);
                if (inside.contains(wall) || level.isOutsideBuildHeight(wall)) {
                    continue;
                }
                BlockState state = level.getBlockState(wall);
                boolean leaks = !state.getFluidState().isEmpty();
                boolean falls = side == Direction.UP && state.getBlock() instanceof Fallable;
                if ((leaks || falls) && !state.hasBlockEntity() && state.getDestroySpeed(level, wall) >= 0) {
                    placeStone(wall);
                }
            }
        }
    }

    private void placeStone(BlockPos pos) {
        level.setBlockAndUpdate(pos, (isDeep(pos) ? Blocks.COBBLED_DEEPSLATE : Blocks.COBBLESTONE).defaultBlockState());
    }

    private static void clear(ServerLevel level, BlockPos pos, Vec3 dropsAt) {
        BlockState state = level.getBlockState(pos);
        if (state.hasBlockEntity()) {
            // Chests and the like drop themselves and their contents instead of vanishing.
            DropCollector.collect(level, dropsAt, () -> level.destroyBlock(pos, true));
        } else if (state.is(Tags.Blocks.ORES) && level.getGameRules().get(GameRules.BLOCK_DROPS)) {
            for (ItemStack drop : Block.getDrops(state, level, pos, null)) {
                // Without the usual random push, so they stay together.
                ItemEntity item = new ItemEntity(level, dropsAt.x, dropsAt.y, dropsAt.z, drop, 0, 0, 0);
                item.setDefaultPickUpDelay();
                level.addFreshEntity(item);
            }
        }
        if (!level.getBlockState(pos).isAir()) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static boolean isDeep(BlockPos pos) {
        return pos.getY() < 0;
    }
}
