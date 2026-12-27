package com.vanillamines.mine;

import com.vanillamines.VanillaMines;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Moves items to one place as they drop. Containers spill their contents by themselves, so there is no list of them to ask for. */
@EventBusSubscriber(modid = VanillaMines.MOD_ID)
final class DropCollector {
    private static ServerLevel activeLevel;
    private static Vec3 target;

    private DropCollector() {}

    /** Everything that drops in the level while the action runs appears at the given place. */
    static void collect(ServerLevel level, Vec3 place, Runnable action) {
        activeLevel = level;
        target = place;
        try {
            action.run();
        } finally {
            activeLevel = null;
            target = null;
        }
    }

    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        // The client has its own thread and levels, which never match.
        if (activeLevel != null && event.getLevel() == activeLevel && event.getEntity() instanceof ItemEntity item) {
            item.setPos(target);
            item.setDeltaMovement(Vec3.ZERO);
        }
    }
}
