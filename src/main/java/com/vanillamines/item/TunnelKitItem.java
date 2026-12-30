package com.vanillamines.item;

import com.vanillamines.mine.Excavation;
import com.vanillamines.mine.Tunnel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Digs a {@link Tunnel} straight into the clicked wall. */
public class TunnelKitItem extends KitItem {
    public TunnelKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable Excavation plan(Level level, Player player, BlockPos clicked, Direction face) {
        return face.getAxis().isVertical() ? null
                : Tunnel.plan(level, entrance(level, player, clicked, Tunnel.HEIGHT), face.getOpposite());
    }
}
