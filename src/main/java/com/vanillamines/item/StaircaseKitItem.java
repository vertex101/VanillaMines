package com.vanillamines.item;

import com.vanillamines.mine.Excavation;
import com.vanillamines.mine.Staircase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Digs a {@link Staircase} from the clicked block, going the way the player is looking. */
public class StaircaseKitItem extends KitItem {
    public StaircaseKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public Excavation plan(Level level, Player player, BlockPos clicked, Direction face) {
        BlockPos ground = clicked;
        // Grass, flowers and thin snow: start in the ground below them.
        while (level.getBlockState(ground).canBeReplaced() && ground.getY() > level.getMinY()) {
            ground = ground.below();
        }
        return Staircase.plan(level, ground, player.getDirection());
    }
}
