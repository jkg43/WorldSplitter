package com.jayy.world_splitter;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config
{
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue BROADCAST_DEBUG_MESSAGES = BUILDER
        .comment("Whether or not to broadcast debug messages to players")
        .define("broadcastDebugMessages",false);

    public static final ModConfigSpec.IntValue MAX_NEW_CHUNKS_PROCESSED_PER_TICK = BUILDER
        .comment("Number of new chunks to compute section data for per tick")
        .defineInRange("maxChunksPerTick",16,1,1024);

    public static final ModConfigSpec.IntValue MAX_BLOCKS_ASSEMBLED = BUILDER
        .comment("Maximum number of blocks allowed to be assembled at once")
        .defineInRange("maxBlocksAssembled",100000,1,10000000);



    static final ModConfigSpec SPEC = BUILDER.build();

}
