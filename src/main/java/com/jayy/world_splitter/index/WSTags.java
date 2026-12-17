package com.jayy.world_splitter.index;

import com.jayy.world_splitter.WorldSplitter;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public class WSTags
{
    public static final TagKey<Block> STATIC = TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID, "static")
    );

    public static final TagKey<Block> CONNECT_ALL_SIDES = TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID, "connect_all_sides")
    );

    public static final TagKey<Block> CONNECT_FACING = TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID, "connect_facing")
    );

    public static final TagKey<Block> CONNECT_FACING_SIDES = TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID, "connect_facing_sides")
    );

    public static final TagKey<Block> DISCONNECT_HORIZONTAL_SIDES = TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID, "disconnect_horizontal_sides")
    );
    
    
}
