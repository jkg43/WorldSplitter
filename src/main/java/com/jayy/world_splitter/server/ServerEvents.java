package com.jayy.world_splitter.server;

import org.slf4j.Logger;

import com.jayy.world_splitter.Attachments;
import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.section.SectionManager;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = WorldSplitter.MOD_ID)
public class ServerEvents
{
    public static final Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event)
    {
        if (!(event.getLevel() instanceof ServerLevel serverLevel))
        {
            return;
        }
        ChunkAccess chunk = event.getChunk();

        if (!chunk.hasData(Attachments.CHUNK_SECTION_DATA.get()))
        {
            SectionManager.markChunkForInitialization(serverLevel,chunk.getPos());
        }
        else
        {
            chunk.getData(Attachments.CHUNK_SECTION_DATA.get()).setChunkPos(chunk.getPos());
        }
    }

    @SubscribeEvent
    public static void onPostLevelTick(LevelTickEvent.Post event)
    {
        if (!(event.getLevel() instanceof ServerLevel serverLevel))
        {
            return;
        }

        SectionManager.postLevelTick(serverLevel);
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
    @SubscribeEvent
    public static void onBlockMultiPlace(BlockEvent.EntityMultiPlaceEvent event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
    @SubscribeEvent
    public static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
    @SubscribeEvent
    public static void onPortalSpawn(BlockEvent.PortalSpawnEvent event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            for (BlockPos pos : event.getAffectedBlocks())
            {
                SectionManager.markSectionDirty(serverLevel,pos);
            }

        }
    }
    @SubscribeEvent
    public static void onPistonStop(PistonEvent.Post event)
    {
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            SectionManager.markSectionDirty(serverLevel,event.getPos());
        }
    }
}
