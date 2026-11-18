package com.jayy.world_splitter.index;

import com.jayy.world_splitter.WorldSplitter;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public class Tags
{
    public static final TagKey<Block> STATIC_TAG = TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID, "static")
    );
}
