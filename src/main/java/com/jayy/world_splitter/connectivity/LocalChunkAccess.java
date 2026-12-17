package com.jayy.world_splitter.connectivity;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

// stores a 3x3 region of chunks
public  class LocalChunkAccess
{
    public final Level level;
    public final ChunkPos centerChunkPos;
    public final Map<ChunkPos,ChunkAccess> chunks;

    public LocalChunkAccess(Level level, ChunkPos centerChunk)
    {
        this.level = level;
        centerChunkPos = centerChunk;
        chunks = new HashMap<>();
        for (int x = -1; x <= 1; x++)
        {
            for (int z = -1; z <= 1; z++)
            {
                ChunkPos pos = new ChunkPos(centerChunkPos.x + x,centerChunkPos.z + z);
                ChunkAccess chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
                chunks.put(pos,chunk);
            }    
        }
    }

    public BlockState getState(BlockPos pos)
    {
        ChunkPos chunkPos = new ChunkPos(pos);
        ChunkAccess chunk = chunks.getOrDefault(chunkPos, level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z));

        if (chunk != null)
        {
            return chunk.getBlockState(pos);
        }
        else
        {
            return Blocks.AIR.defaultBlockState();
        }
    }
}