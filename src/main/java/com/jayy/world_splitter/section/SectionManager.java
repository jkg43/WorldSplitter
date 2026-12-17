package com.jayy.world_splitter.section;

import com.jayy.world_splitter.Config;
import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.index.WSCommands;
import com.jayy.world_splitter.propagator.BFSPropagator;
import com.jayy.world_splitter.split.ChunkSplits;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;

import dev.ryanhcode.sable.companion.SableCompanion;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class SectionManager
{
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<ResourceKey<Level>, Set<ChunkPos>> CHUNK_INITIALIZATION_MAP = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>,Map<ChunkPos, Set<Integer>>> DIRTY_SECTIONS = new ConcurrentHashMap<>();
//    private static final Map<ResourceKey<Level>,Map<ChunkPos, Map<Integer,SectionClusters>>> NEW_SECTION_CLUSTERS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>,Set<Pair<ChunkPos,Set<Pair<Integer,SectionData>>>>> NEW_SECTION_CLUSTERS = new ConcurrentHashMap<>();
    public static void markChunkForInitialization(ServerLevel level, ChunkPos chunkPos)
    {
        Set<ChunkPos> set = CHUNK_INITIALIZATION_MAP.computeIfAbsent(level.dimension(),k -> ConcurrentHashMap.newKeySet());
        set.add(chunkPos);
    }
    public static void markSectionDirty(ServerLevel level, BlockPos pos)
    {
        ChunkPos chunkPos = new ChunkPos(pos);
        ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
        if (chunk != null)
        {
            int chunkSectionIndex = chunk.getSectionIndex(pos.getY());
            markSectionDirty(level,chunkPos,chunkSectionIndex);
        }

        ChunkSplits.removeInvalidSplits(level, pos);
    }

    public static void markSectionDirty(ServerLevel level,ChunkPos chunkPos,int chunkSectionIndex)
    {
        Map<ChunkPos,Set<Integer>> map = DIRTY_SECTIONS.computeIfAbsent(level.dimension(),k -> new ConcurrentHashMap<>());
        Set<Integer> sections = map.computeIfAbsent(chunkPos, k -> new IntOpenHashSet());
        sections.add(chunkSectionIndex);
        int sectionY = level.getSectionYFromSectionIndex(chunkSectionIndex);
        SectionPos sectionPos = SectionPos.of(chunkPos,sectionY);
        ChunkSectionBitDataCache.invalidateSection(level,sectionPos);
    }
    public static void markSectionDirty(ServerLevel level, SectionPos sectionPos)
    {
        markSectionDirty(level,sectionPos.chunk(),level.getSectionIndexFromSectionY(sectionPos.y()));
    }

    public static void postLevelTick(ServerLevel level)
    {
        ProfilerFiller profiler = level.getProfiler();
        profiler.push("WS postLevelTick");

        Set<ChunkPos> newChunks = CHUNK_INITIALIZATION_MAP.computeIfAbsent(level.dimension(),k -> ConcurrentHashMap.newKeySet());

        profiler.push("WS init chunks");
        initializeChunks(level,newChunks);
        profiler.pop();

        Map<ChunkPos,Set<Integer>> dirtyMap = DIRTY_SECTIONS.computeIfAbsent(
            level.dimension(),k -> new ConcurrentHashMap<>());

        if (!dirtyMap.isEmpty())
        {
            BFSPropagator propagator = new BFSPropagator(level);
            Set<Pair<ChunkPos,Set<Pair<Integer,SectionData>>>> newSections
                = NEW_SECTION_CLUSTERS.computeIfAbsent(level.dimension(),k -> new HashSet<>());

            newSections.clear();

            profiler.push("WS compute new sections");
            computeNewDirtySectionData(level,dirtyMap,newSections);
            profiler.pop();

            dirtyMap.clear();

            if (WSCommands.enabled.booleanValue())
            {
                profiler.push("WS propagation");
                runBreakPropagation(level,newSections,propagator);
                profiler.pop();
            }

        }

        profiler.pop();
    }

    private static void initializeChunks(ServerLevel level,Set<ChunkPos> newChunks)
    {
        if (newChunks.isEmpty())
        {
            return;
        }
        Iterator<ChunkPos> iterator = newChunks.iterator();
        int numChunksEvaluated = 0;
        while (iterator.hasNext() && numChunksEvaluated < Config.MAX_NEW_CHUNKS_PROCESSED_PER_TICK.get())
        {
            ChunkPos chunkPos = iterator.next();

            ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
            if (chunk == null)
            {
                continue;
            }

            // don't compute connectivity if there is an unloaded chunk within 2 chunks
            // unless it's in a sublevel
            boolean inSublevel = SableCompanion.INSTANCE.isInPlotGrid(level, chunkPos);
            if (!inSublevel)
            {
                boolean anyChunksUnloaded = false;
                for (int x = -2; x <= 2; x++)
                {
                    for (int z = -2; z <= 2; z++)
                    {
                        if (!level.getChunkSource().hasChunk(chunkPos.x+x, chunkPos.z+z))
                        {
                            anyChunksUnloaded = true;
                            break;
                        }
                    }
                    if (anyChunksUnloaded)
                    {
                        break;
                    }
                }
                if (anyChunksUnloaded)
                {
                    continue;
                }
            }

            if (chunk.hasData(WSAttachments.CHUNK_SECTION_DATA.get()))
            {
                iterator.remove();
                continue;
            }

//            long startTime = System.nanoTime();

            ChunkData chunkSections = new ChunkData(chunkPos);
            chunkSections.computeInitialData(level);

//            long endTime = System.nanoTime();
//            double durationMS = (endTime - startTime) / 1_000_000.0;

//            LOGGER.info("Initial cluster generation for chunk {}, {} took {} ms",chunk.getPos().x,chunk.getPos().z,String.format("%.2f",durationMS));

            chunk.setData(WSAttachments.CHUNK_SECTION_DATA.get(),chunkSections);

            numChunksEvaluated++;
            chunk.setUnsaved(true);
            iterator.remove();
        }
    }

    private static void computeNewDirtySectionData(ServerLevel level,Map<ChunkPos,Set<Integer>> dirtyMap,
                                                   Set<Pair<ChunkPos,Set<Pair<Integer,SectionData>>>> newSections)
    {
        if (dirtyMap.isEmpty())
        {
            return;
        }

        Set<Entry<ChunkPos,Set<Integer>>> entries = dirtyMap.entrySet();

        for (Entry<ChunkPos,Set<Integer>> entry : entries)
        {
            if (!entry.getValue().isEmpty())
            {
                ChunkPos chunkPos = entry.getKey();
                ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
                if (chunk != null)
                {
                    Set<Pair<Integer,SectionData>> sections = new HashSet<>();
                    for (int sectionIndex : entry.getValue())
                    {
                        SectionPos sectionPos = SectionPos.of(chunkPos,chunk.getSectionYFromSectionIndex(sectionIndex));

                        LevelChunkSection section = chunk.getSection(sectionIndex);

                        SectionData newSectionClusters = new SectionData(level,chunk,section,sectionPos,section.hasOnlyAir());

                        sections.add(Pair.of(sectionIndex,newSectionClusters));
                    }
                    newSections.add(Pair.of(chunkPos,sections));
                    chunk.setUnsaved(true);
                }
            }
            entries.remove(entry);
        }
    }

    private static void runBreakPropagation(ServerLevel level,
                                            Set<Pair<ChunkPos,Set<Pair<Integer,SectionData>>>> newSections,
                                            BFSPropagator propagator)
    {
        if (newSections.isEmpty())
        {
            return;
        }

        ProfilerFiller profiler = level.getProfiler();

//        long startTime = System.nanoTime();

        // compute seed groups using the old data
        profiler.push("add updated sections");
        for (var chunkPair : newSections)
        {
            ChunkPos chunkPos = chunkPair.getFirst();
            for (var sectionPair : chunkPair.getSecond())
            {
                propagator.addUpdatedSection(chunkPos,sectionPair.getFirst(),sectionPair.getSecond());
            }
        }

        profiler.popPush("compute seed groups pre");

        propagator.computeSeedGroupsPreUpdate();

        for (var chunkPair : newSections)
        {
            ChunkPos chunkPos = chunkPair.getFirst();
            ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
            if (chunk != null)
            {
                if (chunk.hasData(WSAttachments.CHUNK_SECTION_DATA.get()))
                {
                    ChunkData chunkSections = chunk.getData(WSAttachments.CHUNK_SECTION_DATA.get());
                    for (var sectionPair : chunkPair.getSecond())
                    {
                        chunkSections.getSectionClusters(sectionPair.getFirst()).reset(sectionPair.getSecond());
                    }
                }
            }
        }

        profiler.popPush("compute seed groups post");

        propagator.computeSeedGroupsPostUpdate();

        profiler.popPush("run propagation");

        propagator.runPropagation();

        profiler.pop();

//        long endTime = System.nanoTime();
//        double durationMS = (endTime - startTime) / 1_000_000.0;
//        LOGGER.info("Propagation took {} ms",durationMS);

    }

    public static void resetChunks(ServerLevel level, BlockPos sourcePos, int radius)
    {
        ChunkPos source = new ChunkPos(sourcePos);
//        LOGGER.info("Resetting chunks within {} chunks of chunk {},{}",radius,source.x,source.z);
        for (int x = source.x - radius; x <= source.x + radius; x++)
        {
            for (int z = source.z - radius; z <= source.z + radius; z++)
            {
                ChunkAccess chunk = level.getChunkSource().getChunkNow(x,z);
                if (chunk != null)
                {
//                    LOGGER.info("Resetting chunk {},{}",x,z);
                    chunk.removeData(WSAttachments.CHUNK_SECTION_DATA.get());
                    markChunkForInitialization(level,new ChunkPos(x,z));
                }
            }
        }
    }


    public static void clearAll()
    {
        CHUNK_INITIALIZATION_MAP.clear();
        DIRTY_SECTIONS.clear();
        NEW_SECTION_CLUSTERS.clear();
    }


}
