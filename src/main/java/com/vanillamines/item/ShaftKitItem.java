package com.vanillamines.item;

import com.vanillamines.mine.Excavation;
import com.vanillamines.mine.MinecartShaft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Digs a {@link MinecartShaft} from the clicked block, going the way the player is looking. */
public class ShaftKitItem extends KitItem {
    public ShaftKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public Excavation plan(Level level, Player player, BlockPos clicked, Direction face) {
        return MinecartShaft.plan(level, ground(level, clicked), player.getDirection());
    }
}
