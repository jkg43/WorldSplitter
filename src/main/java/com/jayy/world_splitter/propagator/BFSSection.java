package com.jayy.world_splitter.propagator;

import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import static com.jayy.world_splitter.propagator.BFSTools.*;
import static com.jayy.world_splitter.section.SectionData.*;
import static net.minecraft.core.Direction.Axis.*;
import static net.minecraft.core.Direction.AxisDirection.NEGATIVE;
import static net.minecraft.core.Direction.AxisDirection.POSITIVE;

import java.util.function.BiConsumer;

import com.jayy.world_splitter.section.SectionData;

import static net.minecraft.core.Direction.fromAxisAndDirection;


public class BFSSection
{
    public long getActiveClusters() {return activeClusters;}
    public long getStoppedClusters() {return stoppedClusters;}
    public void clearStoppedClusters(){stoppedClusters = 0;}

    private long activeClusters;
    // null if the section is in an unloaded chunk
    private final SectionData sectionData;
    // blocks which are part of the propagation
    // 2 64 long sections to alternate the original data and updated data
    public final long[] blocks = new long[128];
    // bitmask keeping track of clusters that can't progress any more on their own
    private long stoppedClusters = 0;

    public final BFSSupersection supersection;
    public final BFSFrontier frontier;
    public final BFSPropagator propagator;

    public BFSSection(BFSSupersection supersection,SectionData sectionData)
    {
        activeClusters = 0;
        this.sectionData = sectionData;
        this.supersection = supersection;
        this.frontier = supersection.frontier;
        this.propagator = frontier.propagator;
    }

    public void addSeed(int clusterIndex, long blockData)
    {
        if (sectionData == null)
        {
//                        LOGGER.info("Couldn't add seed data to cluster {} because it is unloaded",clusterIndex);
            return;
        }
        activeClusters |= (1L << clusterIndex);
        blocks[clusterIndex] |= blockData;
//                    LOGGER.info("Added seed data to cluster {}",clusterIndex);
    }

    public void step(int sectionIndex)
    {
        step(sectionIndex,null);
    }
    public void step(int sectionIndex, BFSFrontier within)
    {
        if (sectionData == null)
        {
            // frontier.isStatic = true;
            // WorldSplitter.LOGGER.info("Marking frontier {} as static due to unloaded section {} at {}",
            //     frontier.frontierID,sectionIndex,get4x4x4PosFromIndex(sectionIndex));
            return;
        }
        if (activeClusters == 0 || sectionData.hasOnlyAir())
        {
            return;
        }
        long active = activeClusters & ~stoppedClusters;
        long[] data = sectionData.getData();


        Vec3i sectionPos = get4x4x4PosFromIndex(sectionIndex);

        long[] withinBlocks = null;
        BFSSupersection withinSupersection = null;
        BFSSection withinSection = null;
        if (within != null)
        {
            withinSupersection = within.getSupersection(supersection.getSupersectionPos());
            if (withinSupersection != null)
            {
                withinSection = withinSupersection.getSection(sectionPos);
                withinBlocks = withinSection.blocks;
            }
        }

        // only get neighboring sections if there are blocks on that face
        BFSSection posXSection = (activeClusters & POS_X_FACE_MASK) != 0 ?
            supersection.getNeighborSection(sectionPos, fromAxisAndDirection(X, POSITIVE)) : null;
        BFSSection posYSection = (activeClusters & POS_Y_FACE_MASK) != 0 ?
            supersection.getNeighborSection(sectionPos, fromAxisAndDirection(Y, POSITIVE)) : null;
        BFSSection posZSection = (activeClusters & POS_Z_FACE_MASK) != 0 ?
            supersection.getNeighborSection(sectionPos, fromAxisAndDirection(Z, POSITIVE)) : null;
        BFSSection negXSection = (activeClusters & NEG_X_FACE_MASK) != 0 ?
            supersection.getNeighborSection(sectionPos, fromAxisAndDirection(X, NEGATIVE)) : null;
        BFSSection negYSection = (activeClusters & NEG_Y_FACE_MASK) != 0 ?
            supersection.getNeighborSection(sectionPos, fromAxisAndDirection(Y, NEGATIVE)) : null;
        BFSSection negZSection = (activeClusters & NEG_Z_FACE_MASK) != 0 ?
            supersection.getNeighborSection(sectionPos, fromAxisAndDirection(Z, NEGATIVE)) : null;


        BFSSection withinPosX, withinPosY, withinPosZ, withinNegX, withinNegY, withinNegZ;
        withinPosX = withinPosY = withinPosZ = withinNegX = withinNegY = withinNegZ = null;

        if (withinSupersection != null)
        {
            withinPosX = (activeClusters & POS_X_FACE_MASK) != 0 ?
                withinSupersection.getNeighborSection(sectionPos, fromAxisAndDirection(X, POSITIVE)) : null;
            withinPosY = (activeClusters & POS_Y_FACE_MASK) != 0 ?
                withinSupersection.getNeighborSection(sectionPos, fromAxisAndDirection(Y, POSITIVE)) : null;
            withinPosZ = (activeClusters & POS_Z_FACE_MASK) != 0 ?
                withinSupersection.getNeighborSection(sectionPos, fromAxisAndDirection(Z, POSITIVE)) : null;
            withinNegX = (activeClusters & NEG_X_FACE_MASK) != 0 ?
                withinSupersection.getNeighborSection(sectionPos, fromAxisAndDirection(X, NEGATIVE)) : null;
            withinNegY = (activeClusters & NEG_Y_FACE_MASK) != 0 ?
                withinSupersection.getNeighborSection(sectionPos, fromAxisAndDirection(Y, NEGATIVE)) : null;
            withinNegZ = (activeClusters & NEG_Z_FACE_MASK) != 0 ?
                withinSupersection.getNeighborSection(sectionPos, fromAxisAndDirection(Z, NEGATIVE)) : null;
        }


        while (active != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(active);
            long clusterMask = 1L << clusterIndex;
            Vec3i clusterPos = get4x4x4PosFromIndex(clusterIndex);

            long initialBlocks = blocks[clusterIndex + frontier.getActiveOffset()];
            int clusterOffset = LONGS_PER_CLUSTER * clusterIndex;
            if (initialBlocks != 0)
            {

                long newBlocks = initialBlocks;
                long xCon = data[clusterOffset + X_CON_OFFSET];
                long yCon = data[clusterOffset + Y_CON_OFFSET];
                long zCon = data[clusterOffset + Z_CON_OFFSET];
                // pos x step, except for pos x face
                newBlocks |= (initialBlocks & ~POS_X_FACE_MASK & xCon) << 1;
                // pos y step, except for pos y face
                newBlocks |= (initialBlocks & ~POS_Y_FACE_MASK & yCon) << 4 * 4;
                // pos z step, except for pos z face
                newBlocks |= (initialBlocks & ~POS_Z_FACE_MASK & zCon) << 4;
                // neg x step, except for neg x face
                // shift pos connectivity data by pos 1 to overlap with block data
                newBlocks |= (initialBlocks & ~NEG_X_FACE_MASK & ((xCon & ~POS_X_FACE_MASK) << 1)) >>> 1;
                // neg y step, except for neg y face
                newBlocks |= (initialBlocks & ~NEG_Y_FACE_MASK & ((yCon & ~POS_Y_FACE_MASK) << 4*4)) >>> 4*4;
                // neg z step, except for neg z face
                newBlocks |= (initialBlocks & ~NEG_Z_FACE_MASK & ((zCon & ~POS_Z_FACE_MASK) << 4)) >>> 4;

                if (withinBlocks != null)
                {
                    newBlocks &= withinBlocks[within.getActiveOffset() + clusterIndex];
                }

                blocks[frontier.getInactiveOffset() + clusterIndex] |= newBlocks;




                overflow(posXSection,clusterPos,fromAxisAndDirection(X,POSITIVE),newBlocks,xCon,withinSection,withinPosX);
                overflow(posYSection,clusterPos,fromAxisAndDirection(Y,POSITIVE),newBlocks,yCon,withinSection,withinPosY);
                overflow(posZSection,clusterPos,fromAxisAndDirection(Z,POSITIVE),newBlocks,zCon,withinSection,withinPosZ);
                overflow(negXSection,clusterPos,fromAxisAndDirection(X,NEGATIVE),newBlocks,xCon,withinSection,withinNegX);
                overflow(negYSection,clusterPos,fromAxisAndDirection(Y,NEGATIVE),newBlocks,yCon,withinSection,withinNegY);
                overflow(negZSection,clusterPos,fromAxisAndDirection(Z,NEGATIVE),newBlocks,zCon,withinSection,withinNegZ);


                if (blocks[frontier.getActiveOffset()+clusterIndex] != blocks[frontier.getInactiveOffset()+clusterIndex])
                {
                    if (!frontier.anyChangesOnCurrentStep)
                    {
                        frontier.anyChangesOnCurrentStep = true;
                    }
                }
                else
                {
                    stoppedClusters |= clusterMask;
                }

                if (!frontier.isStatic && sectionData.hasStatic())
                {
                    long staticBlocks = sectionData.getStaticBlocks(clusterIndex);
                    if ((blocks[frontier.getInactiveOffset() + clusterIndex] & staticBlocks) != 0)
                    {
                        frontier.isStatic = true;
//                                    LOGGER.info("Marking frontier {} as static due to static blocks",frontierID);
                    }
                }
            }
            else if (blocks[clusterIndex + frontier.getInactiveOffset()] == 0)
            {
                stoppedClusters |= clusterMask;
            }


            active &= ~clusterMask;
        }
    }

    private void overflow(BFSSection neighborSection, Vec3i clusterPos, Direction dir,
                            long initialBlocks, long originalPosCon,
                            BFSSection withinOriginalSection, BFSSection withinNeighborSection)
    {
        long faceMask = getFaceMask(dir);
        initialBlocks &= faceMask;
        if (initialBlocks == 0)
        {
            return;
        }

        Axis axis = dir.getAxis();
        boolean positive = dir.getAxisDirection() == POSITIVE;
        long oppositeFaceMask = getFaceMask(dir.getOpposite());
        int shiftValue = getShiftMultiplier(axis) * 3;
        int boundaryPos = positive ? 3 : 0;
        long withinMask = ALL_BLOCKS_MASK;
        long neighborMask;
        BFSSection overflowSection;
        BFSSection withinSection;
        Vec3i overflowClusterPos;

        if (positive)
        {
            originalPosCon &= faceMask;
            originalPosCon >>>= shiftValue;
            initialBlocks >>>= shiftValue;
        }
        else
        {
            initialBlocks <<= shiftValue;
        }

        if (clusterPos.get(axis) == boundaryPos)
        {
            if (neighborSection != null && neighborSection.sectionData != null &&
                !neighborSection.sectionData.hasOnlyAir())
            {
                neighborMask = neighborSection.sectionData.getBorderData(clusterPos,dir.getOpposite());
                if (!positive)
                {
                    originalPosCon = sectionData.getNegBorderData(clusterPos,axis) << shiftValue;
                }
                overflowSection = neighborSection;
                withinSection = withinNeighborSection;
                overflowClusterPos = clusterPos.offset(dir.getNormal().multiply(-3));
            }
            else
            {
                return;
            }
        }
        else
        {
            overflowSection = this;
            withinSection = withinOriginalSection;
            overflowClusterPos = clusterPos.offset(dir.getNormal());
            if (positive)
            {
                neighborMask = ALL_BLOCKS_MASK;
            }
            else
            {
                neighborMask = sectionData.getPosCon(overflowClusterPos,axis) & oppositeFaceMask;
                originalPosCon = ALL_BLOCKS_MASK;
            }
        }

        int overflowClusterIndex = get4x4x4Index(overflowClusterPos);

        if (withinSection != null && withinSection.sectionData != null &&
            !withinSection.sectionData.hasOnlyAir())
        {
            withinMask = withinSection.getClusterBlocks(overflowClusterIndex);
        }

        long overflow = initialBlocks & oppositeFaceMask & originalPosCon & neighborMask & withinMask;

        if (overflow != 0)
        {
//                        if (overflowSection == neighborSection)
//                        {
//                            LOGGER.info("Overflowing {} to neighboring section in cluster pos {},{},{}",
//                                overflow,overflowClusterPos.getX(),overflowClusterPos.getY(),overflowClusterPos.getZ());
//                        }
            overflowSection.addOverflow(overflowClusterIndex,overflow);
        }
    }


    public void addOverflow(int clusterIndex, long overflowData)
    {
        long previousData = blocks[frontier.getActiveOffset() + clusterIndex];
        blocks[frontier.getInactiveOffset() + clusterIndex] |= previousData | overflowData;
        if (previousData != blocks[frontier.getInactiveOffset() + clusterIndex])
        {
            stoppedClusters &= ~(1L << clusterIndex);
            activeClusters |= 1L << clusterIndex;
            if (!frontier.anyChangesOnCurrentStep)
            {
                frontier.anyChangesOnCurrentStep = true;
            }
        }
    }

    public boolean removeUpdatedAir()
    {
        if (sectionData == null || activeClusters == 0)
        {
            return true;
        }
        long active = activeClusters;
        while (active != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(active);
            long clusterMask = 1L << clusterIndex;
            if (sectionData.hasOnlyAir())
            {
                blocks[frontier.getActiveOffset() + clusterIndex] = 0;
                activeClusters &= ~(1L << clusterIndex);
            }
            else
            {
                long newNonAir = sectionData.getNonAir(clusterIndex);
                blocks[frontier.getActiveOffset() + clusterIndex] &= newNonAir;
                if (blocks[frontier.getActiveOffset() + clusterIndex] == 0)
                {
                    activeClusters &= ~(1L << clusterIndex);
                }
            }

            active &= ~clusterMask;
        }
        return activeClusters == 0;
    }

    public boolean remove(BFSSection other)
    {
        if (sectionData == null || activeClusters == 0 || sectionData.hasOnlyAir())
        {
            return true;
        }
        long overlappingClusters = activeClusters & other.getActiveClusters();
        if (overlappingClusters == 0)
        {
            return false;
        }
        while (overlappingClusters != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(overlappingClusters);

            blocks[frontier.getActiveOffset() + clusterIndex] &= ~other.getClusterBlocks(clusterIndex);

            if (blocks[frontier.getActiveOffset() + clusterIndex] == 0)
            {
                activeClusters &= ~(1L << clusterIndex);
            }

            overlappingClusters &= ~(1L << clusterIndex);
        }
        return activeClusters == 0;
    }

    public boolean overlaps(BFSSection other)
    {
        if (sectionData == null || sectionData.hasOnlyAir())
        {
            return false;
        }
        long overlappingClusters = activeClusters & other.getActiveClusters();
        if (overlappingClusters == 0)
        {
            return false;
        }
        while (overlappingClusters != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(overlappingClusters);

            if ((blocks[frontier.getActiveOffset() + clusterIndex] &
                other.getClusterBlocks(clusterIndex)) != 0)
            {
                return true;
            }

            overlappingClusters &= ~(1L << clusterIndex);
        }
        return false;
    }

    public void merge(BFSSection other)
    {
        if (sectionData == null || other.sectionData == null || other.sectionData.hasOnlyAir())
        {
            return;
        }

        long otherActive = other.activeClusters;

        if (otherActive == 0)
        {
            return;
        }

        activeClusters |= otherActive;
        stoppedClusters = 0;

        while (otherActive != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(otherActive);

            blocks[frontier.getActiveOffset() + clusterIndex] |= other.getClusterBlocks(clusterIndex);

            otherActive &= ~(1L << clusterIndex);
        }
    }

    public long getClusterBlocks(int clusterIndex)
    {
        if (sectionData == null || sectionData.hasOnlyAir())
        {
            return 0;
        }
        return blocks[frontier.getActiveOffset() + clusterIndex];
    }


    public int numBlocks()
    {
        if (sectionData == null || activeClusters == 0 || sectionData.hasOnlyAir())
        {
            return 0;
        }
        int count = 0;
        long active = activeClusters;
        while (active != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(active);
            long clusterMask = 1L << clusterIndex;

            count += Long.bitCount(blocks[frontier.getActiveOffset() + clusterIndex]);


            active &= ~clusterMask;
        }

        return count;
    }

    public void forEachSectionBlockAndIndex(BiConsumer<MutableBlockPos,Integer> action)
    {
        if (sectionData == null || activeClusters == 0 || sectionData.hasOnlyAir())
        {
            return;
        }
        MutableBlockPos pos = new MutableBlockPos();
        long active = activeClusters;
        while (active != 0)
        {
            int clusterIndex = Long.numberOfTrailingZeros(active);
            long cluster = blocks[frontier.getActiveOffset() + clusterIndex];

            int clusterX = getXFrom4x4x4Index(clusterIndex) << 2;
            int clusterY = getYFrom4x4x4Index(clusterIndex) << 2;
            int clusterZ = getZFrom4x4x4Index(clusterIndex) << 2;
            while (cluster != 0)
            {
                int blockIndex = Long.numberOfTrailingZeros(cluster);
                long blockMask = 1L << blockIndex;
                int blockX = getXFrom4x4x4Index(blockIndex) + clusterX;
                int blockY = getYFrom4x4x4Index(blockIndex) + clusterY;
                int blockZ = getZFrom4x4x4Index(blockIndex) + clusterZ;

                int blockSectionIndex = get16x16x16Index(blockX,blockY,blockZ);

                action.accept(pos.set(blockX,blockY,blockZ),blockSectionIndex);

                cluster &= ~blockMask;
            }

            active &= ~(1L << clusterIndex);
        }
    }


}