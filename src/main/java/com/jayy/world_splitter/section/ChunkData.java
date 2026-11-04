package com.jayy.world_splitter.section;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.slf4j.Logger;

import java.util.Arrays;

public class ChunkData
{
    public static final Logger LOGGER = LogUtils.getLogger();


    public ChunkPos chunkPos = null;

    public double[] initTimes;
    private SectionData[] sections;
    public static Codec<ChunkData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            SectionData.CODEC.listOf().fieldOf("chunk_section_clusters").forGetter(c ->
                Arrays.asList(c.getAllSectionClusters()))
        ).apply(instance, list -> new ChunkData(list.toArray(new SectionData[0])))
    );

    public ChunkData(ChunkPos chunkPos)
    {
        this.chunkPos = chunkPos;
    }
    public ChunkData(SectionData[] sectionClusters)
    {
        this.sections = sectionClusters;
    }
    public void setChunkPos(ChunkPos chunkPos) { this.chunkPos = chunkPos; }

    public void computeInitialData(ServerLevel level)
    {
        ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
        if (chunk != null)
        {
            int numSections = chunk.getSectionsCount();
            sections = new SectionData[numSections];
            initTimes = new double[numSections];

            for (int i = 0; i < numSections; i++)
            {
                LevelChunkSection section = chunk.getSection(i);
                SectionPos sectionPos = SectionPos.of(chunkPos,chunk.getSectionYFromSectionIndex(i));
                sections[i] = new SectionData(level,chunk,section,sectionPos,section.hasOnlyAir());
            }
        }
        else
        {
            LOGGER.warn("Attempting to compute cluster data for unavailable chunk {},{}",
                chunkPos.x,chunkPos.z);
        }
    }

    /**
     * @return the previous section clusters data
     */
    public SectionData recomputeSection(ServerLevel level, int chunkSectionIndex)
    {
        if (chunkPos != null)
        {
            ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
            if (chunk != null)
            {
                LevelChunkSection section = chunk.getSection(chunkSectionIndex);
                SectionPos sectionPos = SectionPos.of(chunkPos,chunk.getSectionYFromSectionIndex(chunkSectionIndex));

                SectionData oldClusters = sections[chunkSectionIndex];
                SectionData newClusters = new SectionData(level,chunk,section,sectionPos,section.hasOnlyAir());

                sections[chunkSectionIndex] = newClusters;
                return oldClusters;
            }
            else
            {
                LOGGER.warn("Could not access chunk {},{} to recompute section {}",chunkPos.x,chunkPos.z,chunkSectionIndex);
            }
        }
        else
        {
            LOGGER.warn("Chunk pos was not set!");
        }
        return null;
    }

    public SectionData getSectionClusters(int index)
    {
        if (index < 0 || index >= sections.length)
        {
            return null;
        }
        return sections[index];
    }
    public SectionData[] getAllSectionClusters()
    {
        return sections;
    }

}
