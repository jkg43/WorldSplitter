package com.jayy.world_splitter.split;

import com.jayy.world_splitter.connectivity.Connectivity;
import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.networking.SplitSyncPacket;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.network.PacketDistributor;

public class ChunkSplits
{
    // Splits are stored as a map from long to byte
    // the long is a BlockPos.toLong() position
    // the byte is a bitmap representing which positive directions have splits
    // only positive directions are stored for a given block
    // the bits are in the same position as the Direction enum values
    //  UP(+y) at bit 1, SOUTH(+z) at bit 3, EAST(+x) at bit 5



    public static boolean hasSplit(Long2ByteOpenHashMap map, Split split)
    {
        return (map.get(split.pos()) & split.bitmask()) != 0;
    }

    public static boolean hasSplit(Long2ByteOpenHashMap map, long pos, byte bitmask)
    {
        return (map.get(pos) & bitmask) != 0;
    }

    // slower than hasSplit, don't use in loops
    public static boolean levelHasSplit(Level level, Split split)
    {
        ChunkPos cPos = new ChunkPos(BlockPos.of(split.pos()));
        ChunkAccess chunk = level.getChunkSource().getChunkNow(cPos.x, cPos.z);
        if (chunk != null)
        {
            Long2ByteOpenHashMap map = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());
            return ChunkSplits.hasSplit(map,split);
        }
        return false;
    }

    public static void addSplit(Long2ByteOpenHashMap map, Split split)
    {
        byte currentVal = map.get(split.pos()); // defaults to 0 if not present
        map.put(split.pos(),(byte)(currentVal | split.bitmask()));
    }

    public static void removeSplit(Long2ByteOpenHashMap map, Split split)
    {
        byte currentVal = map.get(split.pos());
        if (currentVal != 0)
        {
            // this removes the bit 0 removal indicator from the split packet
            byte newVal = (byte)(currentVal & ~split.bitmask());
            if (newVal == 0)
            {
                map.remove(split.pos());
            }
            else
            {
                map.put(split.pos(),newVal);
            }

        }
    }

    public static void removeInvalidSplits(Level level,BlockPos blockPos)
    {
        ChunkPos chunkPos = SectionPos.of(blockPos).chunk();
        ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
        if (chunk != null && chunk.hasData(WSAttachments.SPLIT_MAP_ATTACHMENT.get()))
        {
            Long2ByteOpenHashMap splitMap = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());

            long pos = blockPos.asLong();

            if (splitMap.containsKey(pos))
            {
                byte bitmask = splitMap.get(pos);
                for (Direction.Axis axis : Direction.Axis.VALUES)
                {
                    Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
                    int bit = dir.get3DDataValue();
                    if (((1 << bit) & bitmask) != 0)
                    {
                        removeInvalidSplit(level, splitMap, blockPos, dir, chunkPos, chunk);
                    }
                }
            }

            if (blockPos.getY() > level.getMinBuildHeight())
            {
                BlockPos negYBlockPos = blockPos.offset(0, -1, 0);
                long negYPos = negYBlockPos.asLong();
                
                if (splitMap.containsKey(negYPos) && Split.containsAxis(splitMap.get(negYPos),Direction.Axis.Y))
                {
                    removeInvalidSplit(level, splitMap, negYBlockPos, Direction.UP, chunkPos, chunk);
                }
    
            }
        }


        ChunkAccess negXChunk = (blockPos.getX() % 16 == 0) ? level.getChunkSource().getChunkNow(chunkPos.x-1, chunkPos.z) : chunk;
        ChunkAccess negZChunk = (blockPos.getZ() % 16 == 0) ? level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z-1) : chunk;

        if (negXChunk != null && negXChunk.hasData(WSAttachments.SPLIT_MAP_ATTACHMENT.get()))
        {
            Long2ByteOpenHashMap splitMap = negXChunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());
            BlockPos negXBlockPos = blockPos.offset(-1, 0, 0);
            long negXPos = negXBlockPos.asLong();
            
            if (splitMap.containsKey(negXPos) && Split.containsAxis(splitMap.get(negXPos),Direction.Axis.X))
            {
                removeInvalidSplit(level, splitMap, negXBlockPos, Direction.EAST, chunkPos, chunk);
            }
        }

        if (negZChunk != null && negZChunk.hasData(WSAttachments.SPLIT_MAP_ATTACHMENT.get()))
        {
            Long2ByteOpenHashMap splitMap = negZChunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());
            BlockPos negZBlockPos = blockPos.offset(0, 0, -1);
            long negZPos = negZBlockPos.asLong();
            
            if (splitMap.containsKey(negZPos) && Split.containsAxis(splitMap.get(negZPos),Direction.Axis.Z))
            {
                removeInvalidSplit(level, splitMap, negZBlockPos, Direction.SOUTH, chunkPos, chunk);
            }
        }

    }

    private static void removeInvalidSplit(Level level, Long2ByteOpenHashMap splitMap, BlockPos blockPos, Direction dir,
            ChunkPos chunkPos,ChunkAccess chunk)
    {
        if (!Connectivity.areAdjacentHitboxesTouchingForSplit(level, blockPos, dir))
        {
            Split split = new Split(blockPos.asLong(), (byte)(1 << dir.get3DDataValue()));

            ChunkSplits.removeSplit(splitMap, split);
            chunk.setUnsaved(true);

            SplitSyncPacket syncPacket = new SplitSyncPacket(split.pos(),(byte)(split.bitmask() | 1),level.dimension());
            PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level,
                chunkPos,
                syncPacket
            );
        }
    }

}
