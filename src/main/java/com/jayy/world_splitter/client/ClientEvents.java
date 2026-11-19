package com.jayy.world_splitter.client;

import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.index.WSItems;
import com.jayy.world_splitter.networking.SplitRequestPacket;
import com.jayy.world_splitter.networking.SplitSyncPacket;
import com.jayy.world_splitter.split.ChunkSplits;
import com.jayy.world_splitter.split.Split;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

@EventBusSubscriber(modid = WorldSplitter.MOD_ID,value = Dist.CLIENT)
public class ClientEvents
{


    @SubscribeEvent
    public static void onRenderBlockHighlight(RenderHighlightEvent.Block event)
    {
        SplitHighlightRenderer.onRenderBlockHighlight(event);

    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event)
    {
        SplitWorldRenderer.onRenderLevelStage(event);
    }

    @SubscribeEvent
    public static void addItemsToCreativeTabs(BuildCreativeModeTabContentsEvent event)
    {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
        {
            event.accept(WSItems.SPLITTING_AXE.get());
        }
    }

    @SubscribeEvent
    public static void onClientChunkLoad(ChunkEvent.Load event)
    {
        if (!event.getLevel().isClientSide()) return;

        ChunkPos pos = event.getChunk().getPos();
        List<SplitSyncPacket> pending = ClientPayloadHandler.PENDING_SPLITS.remove(pos);

        if (pending != null)
        {
            Long2ByteOpenHashMap map = event.getChunk().getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());
            ResourceKey<Level> dimension = event.getChunk().getLevel().dimension();
            for (SplitSyncPacket s : pending)
            {
                if (s.dimension().equals(dimension))
                {
                    if (s.isRemovalMarked())
                    {
                        ChunkSplits.removeSplit(map,new Split(s.pos(),s.bitmask()));
                    }
                    else
                    {
                        ChunkSplits.addSplit(map,new Split(s.pos(),s.bitmask()));
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event)
    {
        if (event.getEntity() instanceof LocalPlayer localPlayer)
        {
            ItemStack itemStack = event.getItemStack();

            if (itemStack.is(WSItems.SPLITTING_AXE))
            {
                if (SplitHighlightRenderer.splitHovered() && !SplitHighlightRenderer.existingSplitHighlighted(localPlayer.level()))
                {
                    Split split = Split.from(SplitHighlightRenderer.splitPos(), SplitHighlightRenderer.splitDirection());
                    PacketDistributor.sendToServer(SplitRequestPacket.from(split,false));

                }
                event.setCanceled(true);
            }
        }
    }


}