package com.jayy.world_splitter;

import org.slf4j.Logger;

import com.jayy.world_splitter.connectivity.TreeType;
import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.index.WSItems;
import com.mojang.logging.LogUtils;

import dev.ryanhcode.sable.SableConfig;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

@Mod(WorldSplitter.MOD_ID)
public class WorldSplitter
{
    public static final String MOD_ID = "world_splitter";

    public static final Logger LOGGER = LogUtils.getLogger();

    public WorldSplitter(IEventBus modEventBus, ModContainer modContainer)
    {
        WSAttachments.ATTACHMENT_TYPES.register(modEventBus);

        WSItems.ITEMS_REGISTER.register(modEventBus);

        modEventBus.addListener(this::registerTreeTypes);
        modEventBus.addListener(this::setup);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    public static final ResourceKey<Registry<TreeType>> TREE_TYPE_REGISTRY_KEY = 
        ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, "trees"));

    @SubscribeEvent
    public void registerTreeTypes(DataPackRegistryEvent.NewRegistry event)
    {
        event.dataPackRegistry(TREE_TYPE_REGISTRY_KEY,TreeType.CODEC);
    }

    @SubscribeEvent
    public void setup(FMLCommonSetupEvent event)
    {
        if (SableConfig.SUB_LEVEL_SPLITTING.get())
        {
            SableConfig.SUB_LEVEL_SPLITTING.set(false);
            SableConfig.SUB_LEVEL_SPLITTING.save();
        }
    }


}
