package com.vanillamines.item;

import com.vanillamines.mine.Excavation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import org.jspecify.annotations.Nullable;

/** Digs something out where the player clicks. Used up in survival. */
public abstract class KitItem extends Item {
    protected KitItem(Properties properties) {
        super(properties);
    }

    /** Works out what to dig, or returns null if this side of a block is no place for it. Also used for the preview. */
    public abstract @Nullable Excavation plan(Level level, Player player, BlockPos clicked, Direction face);

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        Excavation excavation = plan(level, player, context.getClickedPos(), context.getClickedFace());
        Component problem = excavation == null ? Component.translatable("message.vanillamines.needs_wall")
                : excavation.problem() != null ? excavation.problem()
                : !excavation.mayDig(player) ? Component.translatable("message.vanillamines.not_allowed")
                : null;
        if (problem != null) {
            player.sendOverlayMessage(problem);
            return InteractionResult.FAIL;
        }

        excavation.dig(player.position());
        level.playSound(null, context.getClickedPos(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6F, 0.8F);
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS;
    }

    /** The clicked block, or the ground below it if that is grass, a flower or thin snow. */
    protected static BlockPos ground(Level level, BlockPos clicked) {
        BlockPos ground = clicked;
        while (level.getBlockState(ground).canBeReplaced() && ground.getY() > level.getMinY()) {
            ground = ground.below();
        }
        return ground;
    }

    /** The bottom of an entrance in the clicked wall: level with the floor the player is on, if the clicked block fits in that. */
    protected static BlockPos entrance(Level level, Player player, BlockPos clicked, int height) {
        BlockPos standingOn = player.getOnPos();
        // Stairs are part of the way, not of the floor: carry on from their low side.
        int floor = level.getBlockState(standingOn).getBlock() instanceof StairBlock ? standingOn.getY() : player.getBlockY();
        return clicked.atY(Math.clamp(floor, clicked.getY() - height + 1, clicked.getY()));
    }
}
