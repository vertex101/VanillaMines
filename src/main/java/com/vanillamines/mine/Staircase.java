package com.vanillamines.mine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** A straight staircase that goes one block down for every block forward, until it reaches bedrock. */
public final class Staircase {
    /** Blocks on each side of the middle, so 1 makes it 3 wide. */
    private static final int SIDE = 1;
    /** Open blocks above every stair. */
    public static final int HEADROOM = 4;
    /** Steps from one torch to the next on the same wall. */
    public static final int TORCH_SPACING = 8;
    /** Blocks above the stair, so torches are out of the way of the player's view. */
    public static final int TORCH_HEIGHT = 3;

    private final ServerLevel level;
    private final Direction direction;
    private final List<BlockPos> stairs = new ArrayList<>();
    private final Set<BlockPos> open = new LinkedHashSet<>();

    private Staircase(ServerLevel level, Direction direction) {
        this.level = level;
        this.direction = direction;
    }

    /** Works out the staircase without changing the world. The first step replaces the start block. */
    public static Staircase plan(ServerLevel level, BlockPos start, Direction direction) {
        Staircase staircase = new Staircase(level, direction);
        for (BlockPos middle = start; middle.getY() >= level.getMinY(); middle = middle.relative(direction).below()) {
            if (!staircase.addStep(middle)) {
                break;
            }
        }
        return staircase;
    }

    /** Returns false, adding nothing, if bedrock or another unbreakable block is in the way. */
    private boolean addStep(BlockPos middle) {
        List<BlockPos> stepStairs = new ArrayList<>();
        List<BlockPos> stepOpen = new ArrayList<>();
        for (int side = -SIDE; side <= SIDE; side++) {
            BlockPos stair = middle.relative(direction.getClockWise(), side);
            for (int up = 0; up <= HEADROOM; up++) {
                BlockPos pos = stair.above(up);
                if (level.getBlockState(pos).getDestroySpeed(level, pos) < 0) {
                    return false;
                }
                (up == 0 ? stepStairs : stepOpen).add(pos);
            }
        }
        stairs.addAll(stepStairs);
        open.addAll(stepOpen);
        return true;
    }

    public int steps() {
        return stairs.size() / (2 * SIDE + 1);
    }

    /** False if any of it is inside spawn protection or outside the world border. */
    public boolean mayDig(Player player) {
        return stairs.stream().allMatch(pos -> level.mayInteract(player, pos));
    }

    /** Digs it out. What ores and containers drop appears at the given place, such as the player's feet. */
    public void dig(Vec3 dropsAt) {
        // Before digging, so that nothing can flow or fall in.
        sealWalls();
        open.forEach(pos -> clear(pos, dropsAt));
        for (BlockPos pos : stairs) {
            clear(pos, dropsAt);
            Block block = isDeep(pos) ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.COBBLESTONE_STAIRS;
            // Stairs face their high side, which is back towards the entrance.
            level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(StairBlock.FACING, direction.getOpposite()));
        }
        placeTorches(direction.getClockWise());
        placeTorches(direction.getCounterClockWise());
    }

    /** Lights one wall. Where a cave leaves no wall to hold a torch, it goes on the next step that has one. */
    private void placeTorches(Direction wall) {
        BlockState torch = Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, wall.getOpposite());
        BlockPos first = stairs.get(SIDE).relative(wall, SIDE).above(TORCH_HEIGHT);
        int sinceLast = TORCH_SPACING / 2;
        for (int step = 0; step < steps(); step++, sinceLast++) {
            BlockPos pos = first.relative(direction, step).below(step);
            // The bottom is always lit, unless there is a torch right before it.
            boolean lightBottom = step == steps() - 1 && sinceLast > 2;
            if ((sinceLast >= TORCH_SPACING || lightBottom) && torch.canSurvive(level, pos)) {
                level.setBlockAndUpdate(pos, torch);
                sinceLast = 0;
            }
        }
    }

    /** Replaces water, lava, and loose blocks in the ceiling that touch the staircase. */
    private void sealWalls() {
        Set<BlockPos> inside = new HashSet<>(open);
        inside.addAll(stairs);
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
                    Block block = isDeep(wall) ? Blocks.COBBLED_DEEPSLATE : Blocks.COBBLESTONE;
                    level.setBlockAndUpdate(wall, block.defaultBlockState());
                }
            }
        }
    }

    private void clear(BlockPos pos, Vec3 dropsAt) {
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
