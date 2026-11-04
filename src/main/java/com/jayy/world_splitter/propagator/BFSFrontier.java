package com.jayy.world_splitter.propagator;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;

import com.jayy.world_splitter.propagator.BFSPropagator.SeedGroup;
import com.mojang.logging.LogUtils;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import static com.jayy.world_splitter.propagator.BFSTools.*;

public class BFSFrontier
{
    public static final Logger LOGGER = LogUtils.getLogger();
    public final Long2ObjectMap<BFSSupersection> supersections;
    // offsets either 0 or 64 based on which section is the active one
    // declare here to synchronize across all Sections in the frontier
    private int activeOffset = 0;
    private int inactiveOffset = 64;
    public int seedID;
    public int frontierID;
    public boolean isStatic = false;
    public boolean stopped = false;
    public boolean disconnected = false;
    public boolean anyChangesOnCurrentStep = false;

    public int getActiveOffset() {return activeOffset;}
    public int getInactiveOffset() {return inactiveOffset;}

    public final BFSPropagator propagator;

    public BFSFrontier(BFSPropagator propagator,int seedID, int frontierID)
    {
        supersections = new Long2ObjectOpenHashMap<>();
        this.seedID = seedID;
        this.frontierID = frontierID;
        this.propagator = propagator;
    }

    public void addSeed(ChunkPos chunkPos, int chunkSectionIndex, int clusterIndex, long blockData)
    {
        Vec3i supersectionPos = propagator.getSupersectionPos(chunkPos,chunkSectionIndex);
        BFSSupersection supersection = getSupersection(supersectionPos);
        if (supersection != null)
        {
            supersection.addSeed(chunkPos,chunkSectionIndex,clusterIndex,blockData);
        }
    }

    public void addSeed(Vec3i supersectionPos, int sectionIndex, int clusterIndex, long blockData)
    {
        BFSSupersection supersection = getSupersection(supersectionPos);
        if (supersection != null)
        {
            supersection.addSeed(sectionIndex, clusterIndex, blockData);
        }
    }

    public BFSSupersection getSupersection(Vec3i supersectionPos)
    {
        if (supersectionPos.getY() > propagator.MAX_SUPERSECTION_Y || supersectionPos.getY() < propagator.MIN_SUPERSECTION_Y)
        {
            return null;
        }
        long posLong = supersectionPosAsLong(supersectionPos);
        return supersections.computeIfAbsent(posLong,
            k -> new BFSSupersection(this,propagator.getConnectivity(supersectionPos),supersectionPos));
    }
    private BFSSupersection getSupersectionIfPresent(Vec3i supersectionPos)
    {
        if (supersectionPos.getY() > propagator.MAX_SUPERSECTION_Y || supersectionPos.getY() < propagator.MIN_SUPERSECTION_Y)
        {
            return null;
        }
        long posLong = supersectionPosAsLong(supersectionPos);
        return supersections.get(posLong);
    }

    public void step(boolean updateSeeds)
    {
        if (stopped)
        {
            return;
        }

//            int initialSize = numBlocks();

        anyChangesOnCurrentStep = false;
        for (BFSSupersection supersection : supersections.values())
        {
            supersection.step();
        }

        if (activeOffset == 0)
        {
            activeOffset = 64;
            inactiveOffset = 0;
        }
        else
        {
            activeOffset = 0;
            inactiveOffset = 64;
        }

//            LOGGER.info("Stepped frontier {} of seed {}, Sizes: Initial: {}, After, {}",
//                frontierID,seedID,initialSize,numBlocks());

        if (!anyChangesOnCurrentStep)
        {
            stopped = true;
            if (updateSeeds)
            {
                if (propagator.seedGroups.get(seedID).numFrontiers > 1)
                {
                    disconnected = true;
                }
                propagator.seedGroups.get(seedID).removeFrontier();
//                    LOGGER.info("Frontier {} in seed {} stopped",frontierID,seedID);
            }
        }


    }

    public void stepWithin(BFSFrontier other)
    {
        if (stopped)
        {
            return;
        }

//            int initialSize = numBlocks();

        anyChangesOnCurrentStep = false;
        for (BFSSupersection supersection : supersections.values())
        {
            supersection.stepWithin(other);
        }

        if (!anyChangesOnCurrentStep)
        {
            stopped = true;
        }

        if (activeOffset == 0)
        {
            activeOffset = 64;
            inactiveOffset = 0;
        }
        else
        {
            activeOffset = 0;
            inactiveOffset = 64;
        }
//            LOGGER.info("Stepped frontier {} of seed {} within frontier {}, Sizes: Initial: {}, After, {}",
//                frontierID,seedID,other.seedID,initialSize,numBlocks());
    }

    public void removeUpdatedAir()
    {
        List<Long> supersectionsToRemove = new ArrayList<>();
        for (BFSSupersection supersection : supersections.values())
        {
            if (supersection.removeUpdatedAir())
            {
                supersectionsToRemove.add(supersectionPosAsLong(supersection.getSupersectionPos()));
            }
        }
        for (long supersectionLong : supersectionsToRemove)
        {
            supersections.remove(supersectionLong);
        }
    }

    public void remove(BFSFrontier other)
    {
        List<Long> supersectionsToRemove = new ArrayList<>();
        for (BFSSupersection supersection : supersections.values())
        {
            BFSSupersection otherSupersection = other.getSupersectionIfPresent(supersection.getSupersectionPos());
            if (otherSupersection != null)
            {
                if (supersection.remove(otherSupersection))
                {
                    supersectionsToRemove.add(supersectionPosAsLong(supersection.getSupersectionPos()));
                }
            }
        }
        for (long supersectionLong : supersectionsToRemove)
        {
            supersections.remove(supersectionLong);
        }
    }

    public boolean overlaps(BFSFrontier other)
    {
        for (BFSSupersection supersection : supersections.values())
        {
            BFSSupersection otherSupersection = other.getSupersectionIfPresent(supersection.getSupersectionPos());
            if (otherSupersection != null)
            {
                if (supersection.overlaps(otherSupersection))
                {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean hasAnyBlocks()
    {
        for (BFSSupersection supersection : supersections.values())
        {
            if (supersection.hasAnyBlocks())
            {
                return true;
            }
        }
        return false;
    }

    public int numBlocks()
    {
        int count = 0;

        for (BFSSupersection supersection : supersections.values())
        {
            count += supersection.numBlocks();
        }

        return count;
    }

    public void clearStoppedClusters()
    {
        for (BFSSupersection supersection : supersections.values())
        {
            supersection.clearStoppedClusters();
        }
    }

    public BFSFrontier getAndRemoveConnectedSection(int newSeedID)
    {
        BFSFrontier newFrontier = propagator.createFrontier(newSeedID);
        boolean foundSeed = false;
        for (BFSSupersection supersection : supersections.values())
        {
            if (supersection.getActiveSections() != 0)
            {
                long activeSections = supersection.getActiveSections();
                Vec3i supersectionPos = supersection.getSupersectionPos();
                while (activeSections != 0 && !foundSeed)
                {
                    int sectionIndex = Long.numberOfTrailingZeros(activeSections);
                    BFSSection section = supersection.sections[sectionIndex];

                    long activeClusters = section.getActiveClusters();
                    while (activeClusters != 0 && !foundSeed)
                    {
                        int clusterIndex = Long.numberOfTrailingZeros(activeClusters);
                        long cluster = section.blocks[activeOffset + clusterIndex];
                        if (cluster != 0)
                        {
                            int blockIndex = Long.numberOfTrailingZeros(cluster);
                            long seedMask = 1L << blockIndex;

                            newFrontier.addSeed(supersectionPos,sectionIndex,clusterIndex,seedMask);

                            foundSeed = true;
                        }

                        activeClusters &= ~(1L << clusterIndex);
                    }

                    activeSections &= ~(1L << sectionIndex);
                }
            }
            if (foundSeed)
            {
                break;
            }
        }
        int num = 0;
        while (!newFrontier.stopped)
        {
            newFrontier.stepWithin(this);
            num++;
            if (num > 512)
            {
                LOGGER.warn("Too many steps within, stopping");
                break;
            }
        }
        newFrontier.stopped = false;
        newFrontier.clearStoppedClusters();
        this.remove(newFrontier);

        return newFrontier;
    }

    public void merge(List<BFSFrontier> others,boolean mergeSeeds)
    {
//            LOGGER.info("Merging frontier {} of seed {} with frontiers {}",
//                frontierID,seedID,others.stream().map(f -> Integer.toString(f.frontierID)).collect(Collectors.joining(", ")));

        for (BFSFrontier other : others)
        {
            for (BFSSupersection otherSupersection : other.supersections.values())
            {
                BFSSupersection supersection = getSupersection(otherSupersection.getSupersectionPos());
                if (supersection != null)
                {
                    supersection.merge(otherSupersection);
                }
            }

            if (other.isStatic)
            {
                isStatic = true;
            }
            if (mergeSeeds)
            {
                SeedGroup otherSeedGroup = propagator.seedGroups.get(other.seedID);
                otherSeedGroup.removeFrontier();
            }
        }

//            LOGGER.info("Frontier {} of seed {} has {} blocks after merge",
//                frontierID,seedID,numBlocks());
    }
}