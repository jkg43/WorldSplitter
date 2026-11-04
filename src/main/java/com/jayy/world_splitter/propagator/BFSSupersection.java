package com.jayy.world_splitter.propagator;

import static com.jayy.world_splitter.propagator.BFSTools.*;

import java.util.function.BiConsumer;

import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;

public class BFSSupersection
{
    public long getActiveSections() { return activeSections; }

    // bitmask indicating which sections are active
    private long activeSections;
    public final BFSSection[] sections;
    private final SupersectionChunkConnectivity connectivity;

    public final BFSPropagator propagator;
    public final BFSFrontier frontier;

    // supersection positions are chunk positions divided by 4 or block positions divided by 64
    private final Vec3i supersectionPos;
    public BFSSupersection(BFSFrontier frontier,SupersectionChunkConnectivity connectivity, Vec3i supersectionPos)
    {
        activeSections = 0;
        this.sections = new BFSSection[64];
        this.connectivity = connectivity;
        this.supersectionPos = supersectionPos;
        this.frontier = frontier;
        this.propagator = frontier.propagator;
    }

    public void addSeed(ChunkPos chunkPos, int chunkSectionIndex, int clusterIndex, long blockData)
    {
        int sectionIndex = getSectionIndex(chunkPos,chunkSectionIndex);
        this.addSeed(sectionIndex,clusterIndex,blockData);
    }

    public void addSeed(int sectionIndex, int clusterIndex, long blockData)
    {
        int chunkIndex = getChunkIndex(sectionIndex);
        if (!connectivity.isChunkLoaded(chunkIndex))
        {
            return;
        }
        long sectionMask = 1L << sectionIndex;
        if ((activeSections & sectionMask) == 0)
        {
            activeSections |= sectionMask;
            sections[sectionIndex] =
                new BFSSection(this,connectivity.getSectionData(chunkIndex, getChunkSectionIndex(sectionIndex)));
        }
        sections[sectionIndex].addSeed(clusterIndex,blockData);
    }

    public void step()
    {
        if (activeSections == 0)
        {
            return;
        }
        long active = activeSections;
        while (active != 0)
        {
            int index = Long.numberOfTrailingZeros(active);
            sections[index].step(index);

            active &= ~(1L << index);
        }
    }

    public void stepWithin(BFSFrontier other)
    {
        if (activeSections == 0)
        {
            return;
        }
        long active = activeSections;
        while (active != 0)
        {
            int index = Long.numberOfTrailingZeros(active);
            sections[index].step(index,other);

            active &= ~(1L << index);
        }
    }

    public boolean removeUpdatedAir()
    {
        if (activeSections == 0)
        {
            return true;
        }
        long active = activeSections;
        while (active != 0)
        {
            int sectionIndex = Long.numberOfTrailingZeros(active);
            if(sections[sectionIndex].removeUpdatedAir())
            {
                activeSections &= ~(1L << sectionIndex);
                sections[sectionIndex] = null;
            }

            active &= ~(1L << sectionIndex);
        }
        return activeSections == 0;
    }

    public boolean remove(BFSSupersection other)
    {
        long overlappingSections = activeSections & other.getActiveSections();
        if (overlappingSections == 0)
        {
            return false;
        }
        while (overlappingSections != 0)
        {
            int sectionIndex = Long.numberOfTrailingZeros(overlappingSections);
            BFSSection otherSection = other.getSectionIfPresent(sectionIndex);
            if (otherSection != null)
            {
                if (sections[sectionIndex].remove(otherSection))
                {
                    activeSections &= ~(1L << sectionIndex);
                    sections[sectionIndex] = null;
                }

            }

            overlappingSections &= ~(1L << sectionIndex);
        }
        return activeSections == 0;
    }

    public boolean overlaps(BFSSupersection other)
    {
        long overlappingSections = activeSections & other.activeSections;
        if (overlappingSections == 0)
        {
            return false;
        }
        while (overlappingSections != 0)
        {
            int sectionIndex = Long.numberOfTrailingZeros(overlappingSections);
            BFSSection otherSection = other.getSectionIfPresent(sectionIndex);
            if (otherSection != null)
            {
                if (sections[sectionIndex].overlaps(otherSection))
                {
                    return true;
                }
            }

            overlappingSections &= ~(1L << sectionIndex);
        }
        return false;
    }

    public void merge(BFSSupersection other)
    {
        long otherActive = other.activeSections;
        if (otherActive == 0)
        {
            return;
        }

        while (otherActive != 0)
        {
            int sectionIndex = Long.numberOfTrailingZeros(otherActive);
            BFSSection section = getSection(sectionIndex);
            BFSSection otherSection = other.getSectionIfPresent(sectionIndex);

            if (otherSection != null)
            {
                section.merge(otherSection);
            }

            otherActive &= ~(1L << sectionIndex);
        }

        activeSections |= other.activeSections;
    }

    public boolean hasAnyBlocks()
    {
        return activeSections != 0;
    }

    public int numBlocks()
    {
        if (activeSections == 0)
        {
            return 0;
        }
        int count = 0;
        long active = activeSections;
        while (active != 0)
        {
            int index = Long.numberOfTrailingZeros(active);
            count += sections[index].numBlocks();


            active &= ~(1L << index);
        }
        return count;
    }

    public void clearStoppedClusters()
    {
        if (activeSections == 0)
        {
            return;
        }
        long active = activeSections;
        while (active != 0)
        {
            int index = Long.numberOfTrailingZeros(active);
            sections[index].clearStoppedClusters();

            active &= ~(1L << index);
        }
    }

    public BFSSection getNeighborSection(Vec3i sectionPos, Direction dir)
    {
        Vec3i offset = dir.getNormal();
        Vec3i neighborPos = sectionPos.offset(offset);
        if (neighborPos.getX() < 0 || neighborPos.getX() > 3 ||
            neighborPos.getY() < 0 || neighborPos.getY() > 3 ||
            neighborPos.getZ() < 0 || neighborPos.getZ() > 3)
        {
            BFSSupersection neighborSupersection = frontier.getSupersection(supersectionPos.offset(offset));
            if (neighborSupersection != null)
            {
                // shifts 0->3 and 3->0
                return neighborSupersection.getSection(sectionPos.offset(offset.multiply(-3)));
            }
            else
            {
                return null;
            }
        }
        return getSection(neighborPos);

    }

    public BFSSection getSection(int sectionIndex)
    {
        return getSection(get4x4x4PosFromIndex(sectionIndex));
    }
    public BFSSection getSection(Vec3i sectionPos)
    {
        int sectionIndex = getSectionIndex(sectionPos);
        long mask = 1L << sectionIndex;
        if ((activeSections & mask) == 0)
        {
            int chunkIndex = getChunkIndex(sectionPos.getX(), sectionPos.getZ());
            activeSections |= mask;
            sections[sectionIndex] = new BFSSection(this,
                connectivity.getSectionData(chunkIndex, getChunkSectionIndex(sectionIndex)));
        }
        return sections[sectionIndex];
    }

    public BFSSection getSectionIfPresent(int sectionIndex)
    {
        if ((activeSections & (1L << sectionIndex)) != 0)
        {
            return sections[sectionIndex];
        }
        return null;
    }

    public int getChunkSectionIndex(int sectionIndex)
    {
        return (supersectionPos.getY() - propagator.MIN_SUPERSECTION_Y) * 4 + ((sectionIndex >> 4) & 3);
    }

    /**
     * The SectionPos is the global section position
     */
    public void forEachSection(BiConsumer<SectionPos,BFSSection> action)
    {
        Vec3i supersectionPos = getSupersectionPos();
        SectionPos supersectionSectionPos = SectionPos.of(supersectionPos.getX()*4,
            supersectionPos.getY()*4,supersectionPos.getZ()*4);

        long active = activeSections;
        while (active != 0)
        {
            int index = Long.numberOfTrailingZeros(active);

            BFSSection section = getSectionIfPresent(index);
            if (section != null)
            {
                Vec3i localSectionPos = get4x4x4PosFromIndex(index);
                SectionPos globalSectionPos = supersectionSectionPos.offset(localSectionPos.getX(),
                    localSectionPos.getY(),localSectionPos.getZ());

                action.accept(globalSectionPos,section);

            }

            active &= ~(1L << index);
        }
    }



    public Vec3i getSupersectionPos() { return supersectionPos; }

    @Override
    public boolean equals(Object o)
    {
        if (o instanceof BFSSupersection other)
        {
            return supersectionPos.equals(other.getSupersectionPos());
        }
        return false;
    }
    @Override
    public int hashCode()
    {
        return supersectionPos.hashCode();
    }

}