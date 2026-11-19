package com.jayy.world_splitter.client;

import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.networking.SplitSyncPacket;
import com.jayy.world_splitter.split.ChunkSplits;
import com.jayy.world_splitter.split.Split;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientPayloadHandler
{
    public static final Map<ChunkPos, List<SplitSyncPacket>> PENDING_SPLITS = new ConcurrentHashMap<>();
    private static final long MAX_PENDING_SPLITS = 10000;

    public static void handleSplitSync(final SplitSyncPacket data, final IPayloadContext context)
    {
        context.enqueueWork(() -> {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null)
            {
                return;
            }

            Split split = new Split(data.pos(),data.bitmask());

            BlockPos pos = BlockPos.of(data.pos());

            ChunkPos cPos = new ChunkPos(pos);
            ChunkAccess chunk = level.getChunkSource().getChunkNow(cPos.x, cPos.z);
            if (chunk == null || !level.dimension().equals(data.dimension()))
            {
                if (PENDING_SPLITS.size() < MAX_PENDING_SPLITS)
                {
                    PENDING_SPLITS.computeIfAbsent(cPos, k -> new ArrayList<>()).add(data);
                }
            }
            else
            {
                Long2ByteOpenHashMap map = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());

                if (data.isRemovalMarked())
                {
                    ChunkSplits.removeSplit(map,split);
                }
                else
                {
                    ChunkSplits.addSplit(map,split);
                }
            }


        });
    }
}
