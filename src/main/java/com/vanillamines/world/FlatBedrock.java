package com.vanillamines.world;

import com.vanillamines.Config;
import com.vanillamines.VanillaMines;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Turns the bumpy bedrock of new chunks into one flat layer, once they are otherwise finished. */
@EventBusSubscriber(modid = VanillaMines.MOD_ID)
public final class FlatBedrock {
    /** Vanilla mixes bedrock into this many layers. */
    private static final int BUMPY_LAYERS = 5;

    private FlatBedrock() {}

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || !Config.FLAT_BEDROCK.get()) {
            return;
        }
        Block filler;
        if (level.dimension() == Level.OVERWORLD) {
            filler = Blocks.DEEPSLATE;
        } else if (level.dimension() == Level.NETHER) {
            filler = Blocks.NETHERRACK;
        } else {
            return;
        }
        // Not in superflat worlds, where the player chose the layers.
        if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator) {
            NoiseSettings shape = generator.generatorSettings().value().noiseSettings();
            flatten(event.getChunk(), shape.minY(), shape.minY() + shape.height() - 1, filler.defaultBlockState());
        }
    }

    /** Leaves the bedrock in the bottom and top layer, and replaces what sticks out of it. */
    public static void flatten(LevelChunk chunk, int bottom, int top, BlockState filler) {
        for (int layer = 1; layer < BUMPY_LAYERS; layer++) {
            replaceBedrock(chunk, bottom + layer, filler);
            replaceBedrock(chunk, top - layer, filler);
        }
        chunk.markUnsaved();
    }

    /** Works on the chunk's data directly, since the level can't be used while the chunk is still loading. */
    private static void replaceBedrock(LevelChunk chunk, int y, BlockState filler) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                if (section.getBlockState(x, y & 15, z).is(Blocks.BEDROCK)) {
                    section.setBlockState(x, y & 15, z, filler);
                }
            }
        }
    }
}
