package com.vanillamines.mine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** A square room behind a wall, with a doorway through it. Holes in its walls, floor and ceiling are filled in. */
public final class MineRoom {
    /** Blocks on each side of the middle, so 4 makes it 9 wide. */
    public static final int SIDE = 4;
    public static final int SIZE = 2 * SIDE + 1;
    public static final int HEIGHT = 4;
    private static final int DOOR_SIDE = 1;
    public static final int DOOR_HEIGHT = 3;
    private static final int TORCH_HEIGHT = 2;

    private MineRoom() {}

    /** The doorway starts at the given block, which is the middle of its bottom row, and the room is right behind it. */
    public static Excavation plan(Level level, BlockPos door, Direction direction) {
        Excavation room = new Excavation(level);
        Direction right = direction.getClockWise();
        for (int step = 0; step <= SIZE; step++) {
            int width = step == 0 ? DOOR_SIDE : SIDE;
            int height = step == 0 ? DOOR_HEIGHT : HEIGHT;
            for (int side = -width; side <= width; side++) {
                for (int up = 0; up < height; up++) {
                    room.open(at(door, direction, right, step, side, up));
                }
            }
        }

        boolean blocked = false;
        for (BlockPos pos : room.dugBlocks()) {
            blocked |= !room.canDig(pos);
            for (Direction side : Direction.values()) {
                // The side the player comes from stays open.
                boolean entrance = side == direction.getOpposite() && isLevelWith(pos, door, direction);
                if (!entrance) {
                    room.solid(pos.relative(side));
                }
            }
        }
        room.removeDugFromSolid();

        for (int step : new int[] {3, 7}) {
            room.torch(at(door, direction, right, step, SIDE, TORCH_HEIGHT), right);
            room.torch(at(door, direction, right, step, -SIDE, TORCH_HEIGHT), right.getOpposite());
        }
        for (int side : new int[] {-2, 2}) {
            room.torch(at(door, direction, right, 1, side, TORCH_HEIGHT), direction.getOpposite());
            room.torch(at(door, direction, right, SIZE, side, TORCH_HEIGHT), direction);
        }
        room.length(SIZE + 1);
        return blocked ? room.problem("bedrock") : room;
    }

    private static BlockPos at(BlockPos door, Direction direction, Direction right, int step, int side, int up) {
        return door.relative(direction, step).relative(right, side).above(up);
    }

    private static boolean isLevelWith(BlockPos pos, BlockPos door, Direction direction) {
        return pos.get(direction.getAxis()) == door.get(direction.getAxis());
    }
}
