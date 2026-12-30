package com.vanillamines.mine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** A straight, level tunnel with a floor to walk on all the way. */
public final class Tunnel {
    public static final int LENGTH = 64;
    public static final int HEIGHT = 3;
    /** Blocks on each side of the middle, so 1 makes it 3 wide. */
    private static final int SIDE = 1;
    /** If bedrock stops it before this, it is not worth a kit. */
    private static final int MIN_LENGTH = 8;

    private Tunnel() {}

    /** Starts at the given block, which is the middle of the entrance's bottom row. */
    public static Excavation plan(Level level, BlockPos start, Direction direction) {
        Excavation tunnel = new Excavation(level);
        Direction right = direction.getClockWise();
        List<BlockPos> rightTorches = new ArrayList<>();
        List<BlockPos> leftTorches = new ArrayList<>();
        for (int step = 0; step < LENGTH && canAddStep(tunnel, start.relative(direction, step), right); step++) {
            BlockPos middle = start.relative(direction, step);
            for (int side = -SIDE; side <= SIDE; side++) {
                BlockPos bottom = middle.relative(right, side);
                tunnel.solid(bottom.below());
                for (int up = 0; up < HEIGHT; up++) {
                    tunnel.open(bottom.above(up));
                }
            }
            rightTorches.add(middle.relative(right, SIDE).above(HEIGHT - 1));
            leftTorches.add(middle.relative(right, -SIDE).above(HEIGHT - 1));
        }
        tunnel.torchLine(rightTorches, right);
        tunnel.torchLine(leftTorches, right.getOpposite());
        tunnel.length(rightTorches.size());
        return tunnel.length() < MIN_LENGTH ? tunnel.problem("bedrock") : tunnel;
    }

    private static boolean canAddStep(Excavation tunnel, BlockPos middle, Direction right) {
        for (int side = -SIDE; side <= SIDE; side++) {
            for (int up = 0; up < HEIGHT; up++) {
                if (!tunnel.canDig(middle.relative(right, side).above(up))) {
                    return false;
                }
            }
        }
        return true;
    }
}
