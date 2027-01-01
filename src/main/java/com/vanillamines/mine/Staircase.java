package com.vanillamines.mine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A straight staircase that goes one block down for every block forward, until it reaches bedrock. */
public final class Staircase {
    /** Blocks on each side of the middle, so 1 makes it 3 wide. */
    private static final int SIDE = 1;
    /** Open blocks above every stair. */
    public static final int HEADROOM = 4;
    /** Blocks above the stair, so torches are out of the way of the player's view. */
    public static final int TORCH_HEIGHT = 3;

    private Staircase() {}

    /** The first step replaces the start block. */
    public static Excavation plan(Level level, BlockPos start, Direction direction) {
        Excavation staircase = new Excavation(level);
        Direction right = direction.getClockWise();
        List<BlockPos> rightTorches = new ArrayList<>();
        List<BlockPos> leftTorches = new ArrayList<>();
        BlockPos middle = start;
        while (canAddStep(staircase, middle, right)) {
            for (int side = -SIDE; side <= SIDE; side++) {
                BlockPos stair = middle.relative(right, side);
                // The high side is back towards the entrance.
                staircase.stair(stair, direction.getOpposite());
                for (int up = 1; up <= HEADROOM; up++) {
                    staircase.open(stair.above(up));
                }
            }
            rightTorches.add(middle.relative(right, SIDE).above(TORCH_HEIGHT));
            leftTorches.add(middle.relative(right, -SIDE).above(TORCH_HEIGHT));
            middle = middle.relative(direction).below();
        }
        staircase.torchLine(rightTorches, right);
        staircase.torchLine(leftTorches, right.getOpposite());
        staircase.length(rightTorches.size());
        // From the edge where the first stair meets the ground in front of it.
        Vec3 front = Vec3.atCenterOf(start).add(-0.5 * direction.getStepX(), 0.5, -0.5 * direction.getStepZ());
        Vec3 down = new Vec3(direction.getStepX(), -1, direction.getStepZ()).scale(staircase.length());
        staircase.outlineAlong(List.of(front, front.add(down)), right, SIDE + 0.5, HEADROOM);
        return rightTorches.isEmpty() ? staircase.problem("nothing_to_dig") : staircase;
    }

    private static boolean canAddStep(Excavation staircase, BlockPos middle, Direction right) {
        for (int side = -SIDE; side <= SIDE; side++) {
            for (int up = 0; up <= HEADROOM; up++) {
                if (!staircase.canDig(middle.relative(right, side).above(up))) {
                    return false;
                }
            }
        }
        return true;
    }
}
