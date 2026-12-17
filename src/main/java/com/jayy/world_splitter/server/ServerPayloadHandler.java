package com.jayy.world_splitter.server;

import com.jayy.world_splitter.connectivity.Connectivity;
import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.index.WSItems;
import com.jayy.world_splitter.networking.SplitRequestPacket;
import com.jayy.world_splitter.networking.SplitSyncPacket;
import com.jayy.world_splitter.section.SectionManager;
import com.jayy.world_splitter.split.ChunkSplits;
import com.jayy.world_splitter.split.Split;

import dev.ryanhcode.sable.companion.SableCompanion;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ServerPayloadHandler
{

    public static void handleSplitRequest(final SplitRequestPacket data, final IPayloadContext context)
    {
        context.enqueueWork(() -> {
            Player player = context.player();
            Level level = player.level();
            ResourceKey<Level> dimension = level.dimension();
            if (!player.getMainHandItem().is(WSItems.SPLITTING_AXE.get()))
            {
                return;
            }
            
            Split split = new Split(data.pos(),data.bitmask());
            
            BlockPos pos = BlockPos.of(data.pos());
            
            // bit of anticheat just in case
            // 4 blocks of extra because I don't want false positives
            double allowed_dist = player.blockInteractionRange() + 4;
            Vec3 playerEye = player.getEyePosition();
            Vec3 target = pos.getCenter();
            if (SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, playerEye, target) > allowed_dist * allowed_dist)
            {
                return;
            }

            ChunkPos cPos = new ChunkPos(pos);
            ChunkAccess chunk = level.getChunkSource().getChunkNow(cPos.x, cPos.z);
            if (chunk == null) // ignore requests in unloaded chunks
            {
                return;
            }

            for (Direction.Axis axis : Direction.Axis.values())
            {
                if (split.containsAxis(axis))
                {
                    Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
                    if (Connectivity.areAdjacentHitboxesTouchingForSplit(level,pos,dir))
                    {
                        Long2ByteOpenHashMap map = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());

                        boolean isSplitAlreadyPresent = ChunkSplits.hasSplit(map,split);
                        boolean dataUpdated = false;

                        if (data.isRemovalMarked() && isSplitAlreadyPresent)
                        {
                            ChunkSplits.removeSplit(map,split);
                            dataUpdated = true;
                        }
                        else if (!isSplitAlreadyPresent)
                        {
                            ChunkSplits.addSplit(map,split);
                            dataUpdated = true;
                        }

                        if (dataUpdated)
                        {
                            chunk.setUnsaved(true);
                            SectionManager.markSectionDirty((ServerLevel)level, BlockPos.of(data.pos()));

                            SplitSyncPacket syncPacket = new SplitSyncPacket(data.pos(),data.bitmask(),dimension);
                            PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level,
                                cPos,
                                syncPacket
                            );
                        }

                    }

                }

            }

        });
    }
}
