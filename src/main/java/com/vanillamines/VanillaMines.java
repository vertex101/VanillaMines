package com.vanillamines;

import com.vanillamines.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(VanillaMines.MOD_ID)
public class VanillaMines {
    // Must match mod_id in gradle.properties.
    public static final String MOD_ID = "vanillamines";

    public VanillaMines(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.LOCAL, Config.SPEC);
        ModItems.register(modEventBus);
    }
}
