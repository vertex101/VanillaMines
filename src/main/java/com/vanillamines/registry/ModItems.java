package com.vanillamines.registry;

import com.vanillamines.VanillaMines;
import com.vanillamines.item.StaircaseKitItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VanillaMines.MOD_ID);

    public static final DeferredItem<StaircaseKitItem> STAIRCASE_KIT = ITEMS.registerItem("staircase_kit", StaircaseKitItem::new);

    private ModItems() {}

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(ModItems::addToCreativeTabs);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(STAIRCASE_KIT.get());
        }
    }
}
