package com.vanillamines.item;

import com.vanillamines.mine.Excavation;
import com.vanillamines.mine.MineRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Digs a {@link MineRoom} behind the clicked wall. */
public class RoomKitItem extends KitItem {
    public RoomKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable Excavation plan(Level level, Player player, BlockPos clicked, Direction face) {
        return face.getAxis().isVertical() ? null
                : MineRoom.plan(level, entrance(level, player, clicked, MineRoom.DOOR_HEIGHT), face.getOpposite());
    }
}
