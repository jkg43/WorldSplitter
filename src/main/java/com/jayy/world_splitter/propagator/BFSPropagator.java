package com.jayy.world_splitter.propagator;

import static com.jayy.world_splitter.propagator.BFSTools.get4x4x4PosFromIndex;
import static com.jayy.world_splitter.propagator.BFSTools.supersectionHorizontalPosAsLong;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.apache.commons.lang3.mutable.MutableDouble;
import org.joml.Vector3i;
import org.slf4j.Logger;

import com.jayy.world_splitter.Config;
import com.jayy.world_splitter.connectivity.Connectivity;
import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.networking.SplitSyncPacket;
import com.jayy.world_splitter.section.SectionData;
import com.jayy.world_splitter.split.ChunkSplits;
import com.jayy.world_splitter.split.Split;
import com.mojang.logging.LogUtils;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import it.unimi.dsi.fastutil.longs.Long2ByteMap.Entry;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.network.PacketDistributor;

public class BFSPropagator
{
    
    public static final Logger LOGGER = LogUtils.getLogger();
    private final Level level;
    private List<BFSFrontier> propagationFrontiers;
    private List<BFSFrontier> breakSeedFrontiers;
    public final Map<Integer,SeedGroup> seedGroups;
    private final Long2ObjectMap<SupersectionChunkConnectivity> connectivities;
    private final BFSFrontier brokenBlocksFrontier;
    public final int MIN_SUPERSECTION_Y;
    public final int MAX_SUPERSECTION_Y;
    private int nextSeedID = 0;
    private int nextFrontierID = 0;
    private int numTerminatedSeeds;

    public BFSPropagator(Level level)
    {
        this.level = level;
        this.propagationFrontiers = new ArrayList<>();
        this.breakSeedFrontiers = new ArrayList<>();
        this.connectivities = new Long2ObjectOpenHashMap<>();
        seedGroups = new HashMap<>();
        brokenBlocksFrontier = createFrontier(-1);
        MIN_SUPERSECTION_Y = level.getMinBuildHeight() >> 6;
        MAX_SUPERSECTION_Y = (level.getMaxBuildHeight() >> 6) - 1;
        numTerminatedSeeds = 0;
    }

    public BFSFrontier createFrontier(int seedID)
    {
        BFSFrontier newFrontier = new BFSFrontier(this,seedID,nextFrontierID);
        nextFrontierID++;
        return newFrontier;
    }
    
    public Vec3i getSupersectionPos(ChunkPos chunkPos, int chunkSectionIndex)
    {
        return new Vec3i(chunkPos.x >> 2, (chunkSectionIndex >> 2) + MIN_SUPERSECTION_Y, chunkPos.z >> 2);
    }

    public SupersectionChunkConnectivity getConnectivity(Vec3i supersectionPos)
    {
        return connectivities.computeIfAbsent(supersectionHorizontalPosAsLong(supersectionPos),
            k -> new SupersectionChunkConnectivity(level,supersectionPos));
    }

    public class SeedGroup
    {
        public int seedID;
        public int numFrontiers;
        public int minFrontierSize;
        public SeedGroup(int seedID, int numFrontiers)
        {
            this.seedID = seedID;
            this.numFrontiers = numFrontiers;
            this.minFrontierSize = 32;
        }
        public void removeFrontier()
        {
            if (numFrontiers > 1)
            {
                numFrontiers--;
                if (numFrontiers == 1)
                {
                    numTerminatedSeeds++;
                }
            }
        }
    }

        public void addUpdatedSection(ChunkPos chunkPos, int chunkSectionIndex, SectionData newSectionData)
    {
        Vec3i supersectionPos = getSupersectionPos(chunkPos,chunkSectionIndex);

        SupersectionChunkConnectivity connectivity = getConnectivity(supersectionPos);

//        LOGGER.info("Starting section update in propagator");

        if (connectivity.isChunkLoaded(chunkPos))
        {
//            LOGGER.info("Chunk is loaded");
            SectionData oldSectionData = connectivity.getSectionData(chunkPos,chunkSectionIndex);

            boolean oldOnlyAir = oldSectionData.hasOnlyAir();
            boolean newOnlyAir = newSectionData.hasOnlyAir();

            for (int clusterIndex = 0; clusterIndex < 64; clusterIndex++)
            {
                long oldNonAir = oldOnlyAir ? 0 : oldSectionData.getNonAir(clusterIndex);
                long newNonAir = newOnlyAir ? 0 : newSectionData.getNonAir(clusterIndex);
                long oldXCon = oldOnlyAir ? 0 : oldSectionData.getXCon(clusterIndex);
                long newXCon = newOnlyAir ? 0 : newSectionData.getXCon(clusterIndex);
                long oldYCon = oldOnlyAir ? 0 : oldSectionData.getYCon(clusterIndex);
                long newYCon = newOnlyAir ? 0 : newSectionData.getYCon(clusterIndex);
                long oldZCon = oldOnlyAir ? 0 : oldSectionData.getZCon(clusterIndex);
                long newZCon = newOnlyAir ? 0 : newSectionData.getZCon(clusterIndex);


//                LOGGER.info("Cluster index: {}, Old non air: {}, New non air: {}",clusterIndex,oldNonAir,newNonAir);


                // also keeps track of any blocks where a connection was removed
                long brokenBlocks = ((oldNonAir ^ newNonAir) & oldNonAir) |
                                    ((oldXCon ^ newXCon) & oldXCon) |
                                    ((oldYCon ^ newYCon) & oldYCon) |
                                    ((oldZCon ^ newZCon) & oldZCon);

//                LOGGER.info("Added seed has broken blocks: {}",brokenBlocks);
                if (brokenBlocks != 0)
                {
                    brokenBlocksFrontier.addSeed(chunkPos,chunkSectionIndex,clusterIndex,brokenBlocks);
//                    LOGGER.info("Adding propagation seed in cluster {} of section {} of chunk {},{}",
//                        clusterIndex,chunkSectionIndex,chunkPos.x,chunkPos.z);
                }
            }
        }
    }

    /**
     * call before updating section clusters
     */
    public void computeSeedGroupsPreUpdate()
    {
        int num = 0;
//        LOGGER.info("Starting seed generation with {} broken blocks",brokenBlocksFrontier.numBlocks());
        while (brokenBlocksFrontier.hasAnyBlocks())
        {
            BFSFrontier nextSeed = brokenBlocksFrontier.getAndRemoveConnectedSection(nextSeedID);

            nextSeedID++;
            breakSeedFrontiers.add(nextSeed);

//            LOGGER.info("Created break seed with ID {} and {} blocks, {} blocks remaining",
//                nextSeed.seedID,nextSeed.numBlocks(),brokenBlocksFrontier.numBlocks());


            nextSeed.step(false);
            nextSeed.step(false);

//            LOGGER.info("Break seed {} has {} blocks after stepping",nextSeed.seedID,nextSeed.numBlocks());

            num++;
            if (num > 512)
            {
                LOGGER.warn("Too many seeds, stopping");
                break;
            }
        }



        breakSeedFrontiers = mergeFrontiers(breakSeedFrontiers,false);
    }


    /**
     * call after updating section clusters
     */
    public void computeSeedGroupsPostUpdate()
    {

        for (BFSFrontier seed : breakSeedFrontiers)
        {
            seed.removeUpdatedAir();
//            LOGGER.info("Break seed {} has {} blocks after removing updated air",seed.seedID,seed.numBlocks());
        }


        for (BFSFrontier seedFrontier : breakSeedFrontiers)
        {
            List<BFSFrontier> seedFrontiers = new ArrayList<>();
            int num = 0;
            while (seedFrontier.hasAnyBlocks())
            {
                BFSFrontier boundaryGroup = seedFrontier.getAndRemoveConnectedSection(seedFrontier.seedID);
                seedFrontiers.add(boundaryGroup);

                num++;
                if (num > 256)
                {
                    LOGGER.warn("Too many boundary groups, stopping");
                    break;
                }
            }
            // only continue if there are 2 or more boundary groups - potential split
            if (seedFrontiers.size() > 1)
            {
                propagationFrontiers.addAll(seedFrontiers);
                seedGroups.put(seedFrontier.seedID,new SeedGroup(seedFrontier.seedID,seedFrontiers.size()));
//                LOGGER.info("Adding seed group {} with frontiers {}",seedFrontier.seedID,
//                    seedFrontiers.stream().map(f -> Integer.toString(f.frontierID)).collect(Collectors.joining(", ")));
            }
//            else
//            {
//                LOGGER.info("Seed {} has only {} frontier, discarding",seedFrontier.seedID,seedFrontiers.size());
//            }
        }
    }

    public static int propagationID = 0;
    public void runPropagation()
    {
//        LOGGER.info("Starting propagation with {} seeds and {} frontiers",seedGroups.size(),propagationFrontiers.size());
        long propagationStartTime = System.nanoTime();

        propagationID++;

        ProfilerFiller profiler = level.getProfiler();

        profiler.push("step frontiers");

        int numSteps = 0;
        while (numTerminatedSeeds != seedGroups.size())
        {
            for (SeedGroup seedGroup : seedGroups.values())
            {
                seedGroup.minFrontierSize = Integer.MAX_VALUE;
            }
            for (BFSFrontier frontier : propagationFrontiers)
            {
                if (frontier.stopped)
                {
                    continue;
                }
                int size = frontier.numBlocks();
                SeedGroup seedGroup = seedGroups.get(frontier.seedID);
                if (size < seedGroup.minFrontierSize)
                {
                    seedGroup.minFrontierSize = size;
                }
            }
            for (BFSFrontier frontier : propagationFrontiers)
            {
                
                SeedGroup seedGroup = seedGroups.get(frontier.seedID);
                if (seedGroup.numFrontiers > 1 && frontier.numBlocks() <= seedGroup.minFrontierSize * 2)
                {
                    frontier.step(true);
                }
            }
            
            
            propagationFrontiers = mergeFrontiers(propagationFrontiers,true);

            int total_block_count = 0;
            for (BFSFrontier frontier : propagationFrontiers)
            {
                total_block_count += frontier.numBlocks();
            }

            if (total_block_count > Config.MAX_BLOCKS_ASSEMBLED.getAsInt())
            {
                LOGGER.warn("Too many blocks reached during propagation, stopping");
                break;
            }

            numSteps++;
            if (numSteps > 10000)
            {
                LOGGER.warn("Too many propagation steps, stopping");
                break;
            }
        }
        if (numSteps > 1)
        {
            LOGGER.info("Completed propagation in {} steps",numSteps);
        }

        profiler.pop();

        long propagationEndTime = System.nanoTime();
        double propagationDurationMS = (propagationEndTime - propagationStartTime) / 1_000_000.0;

        // if (!ClusterManager.enableDisconnects.get())
        // {
        //     return;
        // }


        long disconnectStartTime = System.nanoTime();

        profiler.push("disconnect frontiers");
        List<Integer> disconnectedSizes = disconnectFrontiers();

        if (!disconnectedSizes.isEmpty())
        {
            long disconnectEndTime = System.nanoTime();
            double disconnectDurationMS = (disconnectEndTime - disconnectStartTime) / 1_000_000.0;
            String sizesString = disconnectedSizes.stream()
                .map(Object::toString)
                .collect(Collectors.joining(", "));
            Component message = Component.literal(String.format(
                "Disconnected %s blocks. Propagation took %.2f ms, sublevel assembly took %.2f ms",
                sizesString, propagationDurationMS, disconnectDurationMS
            ));
            LOGGER.info(message.getString());

            if (Config.BROADCAST_DEBUG_MESSAGES.get() && level instanceof ServerLevel serverLevel)
            {
                for (ServerPlayer player : serverLevel.players())
                {
                    player.sendSystemMessage(message);
                }
            }
        }
        
        profiler.pop();
    }

    private List<Integer> disconnectFrontiers()
    {
        List<Integer> disconnectedSizes = new ArrayList<>();
        for (BFSFrontier frontier : propagationFrontiers)
        {
//            LOGGER.info("Frontier {}, Seed {}: Stopped: {}, Static: {}, Size: {}, Seed count: {}",
//                frontier.frontierID, frontier.seedID, frontier.stopped, frontier.isStatic, frontier.numBlocks(),
//                    seedGroups.get(frontier.seedID).numFrontiers);

            if (frontier.disconnected && !frontier.isStatic)
            {
//                LOGGER.info("Disconnecting frontier {} with seed ID {} and {} blocks",
//                    frontier.frontierID,frontier.seedID,frontier.numBlocks());
                ServerLevel serverLevel = (ServerLevel) level;
                boolean success = disconnectFrontier(serverLevel,this,frontier);
                if (success)
                {
                    int frontierSize = frontier.numBlocks();
                    disconnectedSizes.add(frontierSize);
                }
            }
        }

        return disconnectedSizes;
    }

    private boolean disconnectFrontier(ServerLevel level, BFSPropagator propagator, BFSFrontier frontier)
    {

        ProfilerFiller profiler = level.getProfiler();

        profiler.push("gather blocks");

        MutableBlockPos minPos = new MutableBlockPos(Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE);
        MutableBlockPos maxPos = new MutableBlockPos(Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE);
        List<BlockPos> blocks = new ArrayList<>(frontier.numBlocks());

        MutableDouble totalMass = new MutableDouble(0.0);

        propagator.forEachFrontierBlockAndChunk(frontier,
            (blockPos,chunk) -> {
                // prevent assembling something with all air or liquid, or something with no mass
                // shouldn't have to check this but was getting issues where empty sublevels
                //   tried to assemble, so just adding a check here
                BlockState block = chunk.getBlockState(blockPos);
                if (block.isAir() || block.getBlock() instanceof LiquidBlock)
                {
                    LOGGER.warn("Attemped to assemble {} at {},{},{}",BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString(),
                        blockPos.getX(),blockPos.getY(),blockPos.getZ());
                    return;
                }
                double mass = PhysicsBlockPropertyHelper.getMass(level,blockPos,block);
                totalMass.add(mass);
                // if (mass == 0.0)
                // {
                //     LOGGER.warn("Attempted to assemble 0 mass block {} at {},{},{}",
                //         BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString(),
                //         blockPos.getX(),blockPos.getY(),blockPos.getZ());
                // }

                blocks.add(blockPos);
                if (blockPos.getX() < minPos.getX()) { minPos.setX(blockPos.getX()); }
                if (blockPos.getY() < minPos.getY()) { minPos.setY(blockPos.getY()); }
                if (blockPos.getZ() < minPos.getZ()) { minPos.setZ(blockPos.getZ()); }
                if (blockPos.getX() > maxPos.getX()) { maxPos.setX(blockPos.getX()); }
                if (blockPos.getY() > maxPos.getY()) { maxPos.setY(blockPos.getY()); }
                if (blockPos.getZ() > maxPos.getZ()) { maxPos.setZ(blockPos.getZ()); }
            }
        );

        profiler.pop();

        if (blocks.size() == 0)
        {
            LOGGER.warn("Attempted to assemble a structure with no blocks");
            return false;
        }
        if (totalMass.getValue() == 0.0)
        {
            LOGGER.warn("Attempted to assemble a no mass structure with {} blocks",blocks.size());
            return false;
        }

        profiler.push("assemble blocks");

        BoundingBox3i bounds = new BoundingBox3i(minPos,maxPos);

        Vector3i center = bounds.center(new Vector3i());
        BlockPos anchor = new BlockPos(center.x,center.y,center.z);

        if (SableCompanion.INSTANCE.isInPlotGrid(level, anchor) && SableCompanion.INSTANCE.getContaining(level, anchor) == null)
        {
            LOGGER.error("Attempted to assemble a structure within a non existent sublevel at {},{},{}",
                anchor.getX(),anchor.getY(),anchor.getZ());
            return false;
        }

        SubLevelAssemblyHelper.assembleBlocks(level,anchor,blocks,bounds);

        profiler.popPush("remove splits");


        // remove any splits that are now invalid
        Set<ChunkPos> chunksToFix = new HashSet<>();

        for (BFSSupersection supersection : frontier.supersections.values())
        {
            supersection.forEachSection((sectionPos,section) -> {
                // check bordering chunks in the negative direction, because
                //   they contain splits that connect to these chunks
                chunksToFix.add(new ChunkPos(sectionPos.x(),sectionPos.z()));
                chunksToFix.add(new ChunkPos(sectionPos.x()-1,sectionPos.z()));
                chunksToFix.add(new ChunkPos(sectionPos.x(),sectionPos.z()-1));
            });
        }

        for (ChunkPos chunkPos : chunksToFix)
        {
            ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
            if (chunk != null && chunk.hasData(WSAttachments.SPLIT_MAP_ATTACHMENT.get()))
            {
                Long2ByteOpenHashMap splitMap = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());
                List<Split> toRemove = new ArrayList<>();

                for (Entry entry: splitMap.long2ByteEntrySet())
                {
                    long pos = entry.getLongKey();
                    BlockPos blockPos = BlockPos.of(pos);
                    byte bitmask = entry.getByteValue();

                    for (Direction.Axis axis : Direction.Axis.VALUES)
                    {
                        Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
                        int bit = dir.get3DDataValue();
                        if (((1 << bit) & bitmask) != 0)
                        {
                            if (!Connectivity.areAdjacentHitboxesTouchingForSplit(level, blockPos, dir))
                            {
                                toRemove.add(new Split(pos, (byte)(1 << bit)));
                                chunk.setUnsaved(true);
                            }
                        }
                    }
                }
                for (Split split : toRemove)
                {
                    ChunkSplits.removeSplit(splitMap, split);
                    SplitSyncPacket syncPacket = new SplitSyncPacket(split.pos(),(byte)(split.bitmask() | 1),level.dimension());
                    PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level,
                        chunkPos,
                        syncPacket
                    );
                }
            }
        }

        profiler.pop();

        return true;
    }


    public void forEachFrontierBlockAndChunk(BFSFrontier frontier, BiConsumer<BlockPos,ChunkAccess> action)
    {
        for (BFSSupersection supersection : frontier.supersections.values())
        {
            if (supersection.getActiveSections() != 0)
            {
                Vec3i supersectionPos = supersection.getSupersectionPos();
                BlockPos supersectionBlockPos = new BlockPos(supersectionPos.multiply(64));
                long activeSections = supersection.getActiveSections();
                while (activeSections != 0)
                {
                    int sectionIndex = Long.numberOfTrailingZeros(activeSections);
                    Vec3i sectionPos = get4x4x4PosFromIndex(sectionIndex);
                    BFSSection section = supersection.sections[sectionIndex];
                    ChunkAccess chunk = level.getChunkSource().getChunkNow(
                        supersectionPos.getX() * 4 + sectionPos.getX(),
                        supersectionPos.getZ() * 4 + sectionPos.getZ());
                    if (chunk != null)
                    {
                        BlockPos sectionBlockPos = supersectionBlockPos.offset(sectionPos.multiply(16));

                        long activeClusters = section.getActiveClusters();
                        while (activeClusters != 0)
                        {
                            int clusterIndex = Long.numberOfTrailingZeros(activeClusters);
                            long cluster = section.blocks[frontier.getActiveOffset() + clusterIndex];
                            Vec3i clusterPos = get4x4x4PosFromIndex(clusterIndex);
                            BlockPos clusterBlockPos = sectionBlockPos.offset(clusterPos.multiply(4));
                            while (cluster != 0)
                            {
                                int blockIndex = Long.numberOfTrailingZeros(cluster);
                                long blockMask = 1L << blockIndex;
                                BlockPos blockPos = clusterBlockPos.offset(get4x4x4PosFromIndex(blockIndex));

                                action.accept(blockPos,chunk);

                                cluster &= ~blockMask;
                            }

                            activeClusters &= ~(1L << clusterIndex);
                        }
                    }

                    activeSections &= ~(1L << sectionIndex);
                }
            }
        }
    }

    public void forEachFrontierBlockHalting(BFSFrontier frontier, Predicate<BlockPos> action)
    {
        for (BFSSupersection supersection : frontier.supersections.values())
        {
            if (supersection.getActiveSections() != 0)
            {
                Vec3i supersectionPos = supersection.getSupersectionPos();
                BlockPos supersectionBlockPos = new BlockPos(supersectionPos.multiply(64));
                long activeSections = supersection.getActiveSections();
                while (activeSections != 0)
                {
                    int sectionIndex = Long.numberOfTrailingZeros(activeSections);
                    Vec3i sectionPos = get4x4x4PosFromIndex(sectionIndex);
                    BFSSection section = supersection.sections[sectionIndex];

                    BlockPos sectionBlockPos = supersectionBlockPos.offset(sectionPos.multiply(16));

                    long activeClusters = section.getActiveClusters();
                    while (activeClusters != 0)
                    {
                        int clusterIndex = Long.numberOfTrailingZeros(activeClusters);
                        long cluster = section.blocks[frontier.getActiveOffset() + clusterIndex];
                        Vec3i clusterPos = get4x4x4PosFromIndex(clusterIndex);
                        BlockPos clusterBlockPos = sectionBlockPos.offset(clusterPos.multiply(4));
                        while (cluster != 0)
                        {
                            int blockIndex = Long.numberOfTrailingZeros(cluster);
                            long blockMask = 1L << blockIndex;
                            BlockPos blockPos = clusterBlockPos.offset(get4x4x4PosFromIndex(blockIndex));

                            if (action.test(blockPos))
                            {
                                return;
                            }

                            cluster &= ~blockMask;
                        }

                        activeClusters &= ~(1L << clusterIndex);
                    }

                    activeSections &= ~(1L << sectionIndex);
                }
            }
        }
    }

    public void forEachFrontierBlock(BFSFrontier frontier, Consumer<BlockPos> blockAction)
    {
        for (BFSSupersection supersection : frontier.supersections.values())
        {
            if (supersection.getActiveSections() != 0)
            {
                Vec3i supersectionPos = supersection.getSupersectionPos();
                BlockPos supersectionBlockPos = new BlockPos(supersectionPos.multiply(64));
                long activeSections = supersection.getActiveSections();
                while (activeSections != 0)
                {
                    int sectionIndex = Long.numberOfTrailingZeros(activeSections);
                    Vec3i sectionPos = get4x4x4PosFromIndex(sectionIndex);
                    BFSSection section = supersection.sections[sectionIndex];

                    BlockPos sectionBlockPos = supersectionBlockPos.offset(sectionPos.multiply(16));

                    long activeClusters = section.getActiveClusters();
                    while (activeClusters != 0)
                    {
                        int clusterIndex = Long.numberOfTrailingZeros(activeClusters);
                        long cluster = section.blocks[frontier.getActiveOffset() + clusterIndex];
                        Vec3i clusterPos = get4x4x4PosFromIndex(clusterIndex);
                        BlockPos clusterBlockPos = sectionBlockPos.offset(clusterPos.multiply(4));
                        while (cluster != 0)
                        {
                            int blockIndex = Long.numberOfTrailingZeros(cluster);
                            long blockMask = 1L << blockIndex;
                            BlockPos blockPos = clusterBlockPos.offset(get4x4x4PosFromIndex(blockIndex));

                            blockAction.accept(blockPos);

                            cluster &= ~blockMask;
                        }

                        activeClusters &= ~(1L << clusterIndex);
                    }

                    activeSections &= ~(1L << sectionIndex);
                }
            }
        }
    }




    private List<BFSFrontier> mergeFrontiers(List<BFSFrontier> frontiers,boolean mergeSeeds)
    {
        int numFrontiers = frontiers.size();
        if (numFrontiers <= 1)
        {
            return frontiers;
        }

        int[] parent = new int[numFrontiers];
        for (int i = 0; i < numFrontiers; i++)
        {
            parent[i] = i;
        }

        for (int i = 0; i < numFrontiers; i++)
        {
            BFSFrontier frontierA = frontiers.get(i);
            for (int j = i + 1; j < numFrontiers; j++)
            {
                BFSFrontier frontierB = frontiers.get(j);

                if (frontierA.overlaps(frontierB))
                {
                    union(parent,i,j);
                }
            }
        }

        Map<Integer,List<BFSFrontier>> frontiersToMerge = new HashMap<>();

        for (int i = 0; i < numFrontiers; i++)
        {
            int root = find(parent,i);
            if (i != root)
            {
                frontiersToMerge.computeIfAbsent(root,k -> new ArrayList<>()).add(frontiers.get(i));
            }
        }

        List<BFSFrontier> mergedFrontiers = new ArrayList<>();

        for (int i = 0; i < numFrontiers; i++)
        {
            if (parent[i] == i)
            {
                BFSFrontier targetFrontier = frontiers.get(i);
                List<BFSFrontier> sourceFrontiers = frontiersToMerge.get(i);
                if (sourceFrontiers != null)
                {
                    if (mergeSeeds)
                    {
                        if (seedGroups.get(targetFrontier.seedID).numFrontiers <= 1)
                        {
                            // set target to an active frontier
                            Iterator<BFSFrontier> iterator = sourceFrontiers.iterator();
                            while (iterator.hasNext())
                            {
                                BFSFrontier next = iterator.next();
                                if (seedGroups.get(next.seedID).numFrontiers > 1)
                                {
                                    targetFrontier = next;
                                    iterator.remove();
                                    break;
                                }
                            } // if an active group isn't found, defaults to the original target, but this shouldn't happen
                        }
                    }
                    targetFrontier.merge(sourceFrontiers,mergeSeeds);
                }
                mergedFrontiers.add(targetFrontier);
            }
        }

        return mergedFrontiers;
    }
    // merge DSU functions
    private int find(int[] parent, int i)
    {
        if (parent[i] == i)
        {
            return i;
        }
        return parent[i] = find(parent,parent[i]);
    }
    private void union(int[] parent, int i, int j)
    {
        int rootI = find(parent,i);
        int rootJ = find(parent,j);
        if (rootI != rootJ)
        {
            parent[rootI] = rootJ;
        }
    }


}
