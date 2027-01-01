package com.vanillamines.mine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/**
 * A track down to bedrock with stairs on both sides. It has a station at each end: a block with a button on it, and next to
 * that a powered rail. Without power the rail stops an arriving minecart, and with power it pushes it away from the block.
 */
public final class MinecartShaft {
    /** Blocks on each side of the track. */
    private static final int SIDE = 1;
    private static final int HEADROOM = 4;
    private static final int TORCH_HEIGHT = 3;
    /**
     * Level blocks before the slope: the button's block and the powered rail. With the slope right after that, a minecart
     * that an animal blocks at the start can be sent off again with the button, or rolls on by itself.
     */
    public static final int TOP_STATION = 2;
    /** After the slope: the boosters, a normal rail, the powered rail, the button's block, and space to walk around it. */
    public static final int BOTTOM_STATION = 6;
    /**
     * Rails at the foot of the slope that always have power. Bedrock leaves no room for torches under the lowest part of
     * the slope, so a minecart going up needs enough speed to get past that.
     */
    private static final int BOOSTERS = 2;
    /** At most every second rail has power: just enough to keep a minecart with a rider at full speed all the way up. */
    private static final int MIN_SLOPE = 8;

    private MinecartShaft() {}

    /** The start block is the ground under the button. The length is that of the slope. */
    public static Excavation plan(Level level, BlockPos start, Direction direction) {
        Excavation shaft = new Excavation(level);
        Direction right = direction.getClockWise();
        BlockPos slopeStart = start.relative(direction, TOP_STATION);

        int slope = 0;
        while (canDig(level, shaft, slopeStep(slopeStart, direction, slope), right, HEADROOM + 1)) {
            slope++;
        }
        while (slope > 0 && !bottomFits(level, shaft, slopeStart, direction, slope)) {
            slope--;
        }
        shaft.length(slope);

        List<BlockPos> middle = new ArrayList<>();
        for (int step = 0; step < TOP_STATION; step++) {
            middle.add(start.relative(direction, step).above());
            levelStep(shaft, middle.getLast(), right);
        }
        boolean powered = false;
        for (int step = 0; step < slope; step++) {
            BlockPos rail = slopeStep(slopeStart, direction, step);
            middle.add(rail);
            // The first one would pass its power on to the station.
            powered = step > 0 && !powered && canPower(shaft, rail);
            slopeStep(shaft, rail, direction, right, powered);
        }
        BlockPos bottom = slopeStep(slopeStart, direction, Math.max(0, slope - 1)).relative(direction);
        for (int step = 0; step < BOTTOM_STATION; step++) {
            middle.add(bottom.relative(direction, step));
            levelStep(shaft, middle.getLast(), right);
        }

        BlockPos topBrake = start.relative(direction).above();
        station(shaft, topBrake.relative(direction, -1), topBrake, direction);
        for (int step = 0; step < BOOSTERS; step++) {
            shaft.fixture(bottom.relative(direction, step), rail(Blocks.POWERED_RAIL, levelShape(direction), true));
        }
        shaft.support(bottom.relative(right).below());
        shaft.fixture(bottom.relative(right), Blocks.REDSTONE_TORCH.defaultBlockState());
        BlockPos bottomRail = bottom.relative(direction, BOOSTERS);
        shaft.fixture(bottomRail, rail(Blocks.RAIL, levelShape(direction), false));
        station(shaft, bottomRail.relative(direction, 2), bottomRail.relative(direction), direction);
        shaft.minecart(topBrake);

        shaft.torchLine(middle.stream().map(pos -> pos.relative(right, SIDE).above(TORCH_HEIGHT)).toList(), right);
        shaft.torchLine(middle.stream().map(pos -> pos.relative(right, -SIDE).above(TORCH_HEIGHT)).toList(), right.getOpposite());

        Vec3 ahead = Vec3.atLowerCornerOf(direction.getUnitVec3i());
        Vec3 front = Vec3.atCenterOf(start).add(ahead.scale(-0.5)).add(0, 0.5, 0);
        Vec3 slopeTop = front.add(ahead.scale(TOP_STATION));
        Vec3 slopeEnd = slopeTop.add(ahead.scale(slope)).add(0, -slope, 0);
        shaft.outlineAlong(List.of(front, slopeTop, slopeEnd, slopeEnd.add(ahead.scale(BOTTOM_STATION))), right, SIDE + 0.5, HEADROOM);
        return slope < MIN_SLOPE ? shaft.problem("bedrock") : shaft;
    }

    private static BlockPos slopeStep(BlockPos slopeStart, Direction direction, int step) {
        return slopeStart.relative(direction, step).below(step);
    }

    private static boolean bottomFits(Level level, Excavation shaft, BlockPos slopeStart, Direction direction, int slope) {
        BlockPos last = slopeStep(slopeStart, direction, slope - 1);
        for (int step = 1; step <= BOTTOM_STATION; step++) {
            if (!canDig(level, shaft, last.relative(direction, step), direction.getClockWise(), HEADROOM)) {
                return false;
            }
        }
        return true;
    }

    /** Whether there is a floor, or room for one, with diggable blocks above it. */
    private static boolean canDig(Level level, Excavation shaft, BlockPos middle, Direction right, int height) {
        for (int side = -SIDE; side <= SIDE; side++) {
            BlockPos bottom = middle.relative(right, side);
            if (level.isOutsideBuildHeight(bottom.below())) {
                return false;
            }
            for (int up = 0; up < height; up++) {
                if (!shaft.canDig(bottom.above(up))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void levelStep(Excavation shaft, BlockPos middle, Direction right) {
        for (int side = -SIDE; side <= SIDE; side++) {
            BlockPos bottom = middle.relative(right, side);
            shaft.support(bottom.below());
            for (int up = 0; up < HEADROOM; up++) {
                shaft.open(bottom.above(up));
            }
        }
    }

    private static void slopeStep(Excavation shaft, BlockPos rail, Direction direction, Direction right, boolean powered) {
        for (int side = -SIDE; side <= SIDE; side++) {
            BlockPos bottom = rail.relative(right, side);
            if (side == 0) {
                shaft.open(bottom);
            } else {
                shaft.stair(bottom, direction.getOpposite());
            }
            for (int up = 1; up <= HEADROOM; up++) {
                shaft.open(bottom.above(up));
            }
            // Also at the sides: the track would bend to join a mineshaft's old rail there.
            shaft.support(bottom.below());
        }

        // The power comes from a redstone torch hidden under the block that carries the rail.
        if (powered) {
            BlockPos torch = rail.below(2);
            shaft.support(torch.below());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                shaft.solid(torch.relative(side));
            }
            shaft.fixture(torch, Blocks.REDSTONE_TORCH.defaultBlockState());
        }
        RailShape shape = switch (direction.getOpposite()) {
            case EAST -> RailShape.ASCENDING_EAST;
            case WEST -> RailShape.ASCENDING_WEST;
            case SOUTH -> RailShape.ASCENDING_SOUTH;
            default -> RailShape.ASCENDING_NORTH;
        };
        shaft.fixture(rail, rail(powered ? Blocks.POWERED_RAIL : Blocks.RAIL, shape, powered));
    }

    private static boolean canPower(Excavation shaft, BlockPos rail) {
        return shaft.canDig(rail.below()) && shaft.canDig(rail.below(2)) && shaft.canDig(rail.below(3));
    }

    private static RailShape levelShape(Direction direction) {
        return direction.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
    }

    private static void station(Excavation shaft, BlockPos stop, BlockPos brake, Direction direction) {
        shaft.fixture(stop, Blocks.POLISHED_ANDESITE.defaultBlockState());
        shaft.fixture(stop.above(), Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.FLOOR).setValue(ButtonBlock.FACING, direction));
        shaft.fixture(brake, rail(Blocks.POWERED_RAIL, levelShape(direction), false));
    }

    private static BlockState rail(Block block, RailShape shape, boolean powered) {
        BlockState state = block.defaultBlockState();
        return block == Blocks.RAIL ? state.setValue(RailBlock.SHAPE, shape)
                : state.setValue(PoweredRailBlock.SHAPE, shape).setValue(PoweredRailBlock.POWERED, powered);
    }
}
