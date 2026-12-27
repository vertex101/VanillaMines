package com.vanillamines;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings in config/vanillamines-local.toml. On a server, the server's file counts. */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue FLAT_BEDROCK = BUILDER
            .comment("Make bedrock one flat layer in newly generated chunks of the Overworld and the Nether. Chunks that already exist are never changed.")
            .define("flatBedrock", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
