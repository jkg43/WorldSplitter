package com.jayy.world_splitter;

import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.index.WSItems;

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
        WSAttachments.ATTACHMENT_TYPES.register(modEventBus);

        WSItems.ITEMS_REGISTER.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

}
