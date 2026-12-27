package com.vanillamines.item;

import com.vanillamines.mine.Staircase;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Digs a {@link Staircase} from the clicked block, going the way the player is looking. Used up in survival. */
public class StaircaseKitItem extends Item {
    public StaircaseKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        BlockPos ground = context.getClickedPos();
        // Grass, flowers and thin snow: start in the ground below them.
        while (level.getBlockState(ground).canBeReplaced() && ground.getY() > level.getMinY()) {
            ground = ground.below();
        }

        Staircase staircase = Staircase.plan(level, ground, context.getHorizontalDirection());
        if (staircase.steps() == 0) {
            player.sendOverlayMessage(Component.translatable("item.vanillamines.staircase_kit.nothing_to_dig"));
            return InteractionResult.FAIL;
        }
        if (!staircase.mayDig(player)) {
            player.sendOverlayMessage(Component.translatable("item.vanillamines.staircase_kit.not_allowed"));
            return InteractionResult.FAIL;
        }

        staircase.dig(player.position());
        level.playSound(null, ground, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6F, 0.8F);
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS;
    }
}
