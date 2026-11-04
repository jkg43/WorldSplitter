package com.jayy.world_splitter;

import com.jayy.world_splitter.index.Attachments;
import com.jayy.world_splitter.index.Items;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(WorldSplitter.MOD_ID)
public class WorldSplitter
{
    public static final String MOD_ID = "world_splitter";

    public WorldSplitter(IEventBus modEventBus, ModContainer modContainer)
    {
        Attachments.ATTACHMENT_TYPES.register(modEventBus);

        Items.ITEMS_REGISTER.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

}
