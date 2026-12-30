package com.vanillamines.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-player preferences, in config/vanillamines-client.toml. */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SHOW_PREVIEW = BUILDER
            .comment("While holding a kit, outline what it would dig.")
            .define("showPreview", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}
}
