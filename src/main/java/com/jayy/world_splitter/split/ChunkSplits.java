package com.jayy.world_splitter.split;

import com.jayy.world_splitter.index.Attachments;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;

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
            Long2ByteOpenHashMap map = chunk.getData(Attachments.SPLIT_MAP_ATTACHMENT.get());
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

}
