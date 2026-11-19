package com.jayy.world_splitter.propagator;

import com.jayy.world_splitter.section.ChunkData;
import com.jayy.world_splitter.section.SectionData;

import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import static com.jayy.world_splitter.propagator.BFSTools.*;

import com.jayy.world_splitter.index.WSAttachments;

public class SupersectionChunkConnectivity
{
    private final ChunkData[] chunksData;
    // 4x4 bitmask indicating which chunks in the supersection are loaded, higher bits unused
    private int loadedChunks;

    // supersection positions are chunk positions divided by 4 or block positions divided by 64

    public SupersectionChunkConnectivity(Level level, Vec3i supersectionPos)
    {
        chunksData = new ChunkData[16];
        loadedChunks = 0;

        for (int x = 0; x < 4; x++)
        {
            for (int z = 0; z < 4; z++)
            {
                int index = get4x4Index(x,z);
                ChunkAccess chunk = level.getChunkSource().getChunkNow(
                    supersectionPos.getX() * 4 + x,supersectionPos.getZ() * 4 + z);

                if (chunk != null && chunk.hasData(WSAttachments.CHUNK_SECTION_DATA.get()))
                {
                    chunksData[index] = chunk.getData(WSAttachments.CHUNK_SECTION_DATA.get());
                    loadedChunks |= (1 << index);
                }
//                    else
//                    {
//                        LOGGER.info("Could not access cluster data for chunk {},{}",
//                            supersectionPos.getX() * 4 + x,supersectionPos.getZ() * 4 + z);
//                    }
            }
        }
//            LOGGER.info("Created new SupersectionChunkConnectivity at {},{}",
//                supersectionPos.getX(),supersectionPos.getZ());
    }

    public boolean isChunkLoaded(ChunkPos chunkPos)
    {
        int index = get4x4Index(chunkPos.x & 3, chunkPos.z & 3);
        return (loadedChunks & (1 << index)) != 0;
    }
    public boolean isChunkLoaded(int chunkIndex)
    {
        return (loadedChunks & (1 << chunkIndex)) != 0;
    }

    public SectionData getSectionData(ChunkPos chunkPos, int chunkSectionIndex)
    {
        return getSectionData(getChunkIndex(chunkPos),chunkSectionIndex);
    }
    public SectionData getSectionData(int chunkIndex, int chunkSectionIndex)
    {
        if ((loadedChunks & (1 << chunkIndex)) != 0)
        {
            return chunksData[chunkIndex].getSectionClusters(chunkSectionIndex);
        }
        return null;
    }
}