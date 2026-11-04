package com.jayy.world_splitter.section;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

import org.antlr.v4.runtime.misc.OrderedHashSet;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.IdMap;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.BitStorage;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

public class ChunkSectionBitDataCache
{
    private static final IdMap<BlockState> registry = Block.BLOCK_STATE_REGISTRY;

    private static final Map<ResourceKey<Level>, Cache<Long,SectionBitData>> DIMENSION_CACHES = new ConcurrentHashMap<>();

    private static Cache<Long,SectionBitData> getCache(Level level)
    {
        return DIMENSION_CACHES.computeIfAbsent(level.dimension(), k -> CacheBuilder.newBuilder().maximumSize(512).build());
    }
    public static SectionBitData getSectionBitData(Level level, LevelChunkSection chunkSection, SectionPos sectionPos)
    {
        var cache = getCache(level);
        try
        {
            return cache.get(sectionPos.asLong(),() -> computeSectionBitData(chunkSection));
        }
        catch (ExecutionException e)
        {
            throw new RuntimeException(e);
        }
    }
    public static void invalidateSection(Level level, SectionPos sectionPos)
    {
        var cache = getCache(level);
        cache.invalidate(sectionPos.asLong());
    }

    // storage contains values that point directly to a state in states
    // meant to be used as a single directional palette (no id lookup based on state, just state from id)
    public record SectionBitData(BitStorage storage, BlockState[] states, PaletteType paletteType, int airIndex) {}
    public enum PaletteType
    {
        SINGLE,LINEAR_OR_HASH,GLOBAL
    }
    private static SectionBitData computeSectionBitData(LevelChunkSection chunkSection)
    {
        FriendlyByteBuf buf = getSectionData(chunkSection);
        /*
        PALETTED CONTAINER WRITE FORMAT
        First writes 1 byte indicating the number of bits
        Then writes for the palette
        Then writes the raw data as a packed long array, prefixed by the
            length of the raw long array as a VarInt

        indices are a packed (x,y,z) with y as the largest, z as the middle, and x as the smallest
        x and z get 4 bits, y has the rest, although y only takes up 4 as well
        So bits 0-3 are x, bits 4-7 are z, and bits 8+ are y
        so as you increment, you go along all x values 0-15
            then increment z and repeat
            then once you reach z=15, increment y and repeat

        PALETTE TYPE BASED ON NUMBER OF BITS
        0: SingleValuePalette
        1-4: LinearPalette
        5-8: HashMapPalette
        8+: GlobalPalette - number of bits set to fit size of registry, values are registry entries

        PALETTE WRITE FORMAT
        SingleValuePalette: writes 1 VarInt, which is the registry id of its single value

        LinearPalette: first writes 1 VarInt, which is the number of unique values it has
            then writes 1 VarInt for each unique value, which is that value's registry id

        HashMapPalette: first writes 1 VarInt, which is the number of unique values it has
            then writes 1 VarInt for each unique value, which is that value's registry id

        For Linear and HashMap, the index of the value corresponds to its value in the data buffer

        GlobalPalette: writes nothing
            get registry ids from the data buffer directly
         */

        BitStorage storage;
        PaletteType paletteType;
        BlockState[] states;
        int airIndex = -1;

        byte bits = buf.readByte();

        if (bits == 0)
        {
            paletteType = PaletteType.SINGLE;
            int registryID = buf.readVarInt();
            BlockState blockState = registry.byId(registryID);
            states = new BlockState[1];
            states[0] = blockState;
            assert blockState != null;
            if (blockState.isAir())
            {
                airIndex = 0;
            }
        }
        else if (bits >= 1 && bits <= 8)
        {
            paletteType = PaletteType.LINEAR_OR_HASH;
            int numIDs = buf.readVarInt();

            states = new BlockState[numIDs];

            for (int i = 0; i < numIDs; i++)
            {
                int registryID = buf.readVarInt();
                BlockState block = registry.byId(registryID);
                states[i] = block;
                assert block != null;
                if (block.isAir())
                {
                    airIndex = i;
                }
            }
        }
        else
        {
            paletteType = PaletteType.GLOBAL;
            states = new BlockState[0];
        }

        if (paletteType == PaletteType.SINGLE)
        {
            storage = new ZeroBitStorage(0);
        }
        else
        {
            long[] rawData = buf.readLongArray(null);
            storage = new SimpleBitStorage(bits,16*16*16, rawData);
        }

        if (paletteType == PaletteType.GLOBAL)
        {
            Set<BlockState> stateSet = new OrderedHashSet<>();
            for (int i = 0; i < 16 * 16 * 16; i++)
            {
                int registryID = storage.get(i);
                BlockState state = registry.byId(registryID);
                stateSet.add(state);
            }
            states = new BlockState[stateSet.size()];
            int i = 0;
            for(BlockState state : stateSet)
            {
                states[i] = state;
                if (state.isAir())
                {
                    airIndex = i;
                }
                i++;
            }
        }

        return new SectionBitData(storage,states,paletteType,airIndex);
    }

    public static FriendlyByteBuf getSectionData(LevelChunkSection section)
    {
        return getPalettedContainerBuffer(section.getStates());
    }

    public static FriendlyByteBuf getPalettedContainerBuffer(PalettedContainer<BlockState> states)
    {
        int size = states.getSerializedSize();
        byte[] bytes = new byte[size];
        ByteBuf byteBuf = Unpooled.wrappedBuffer(bytes);
        byteBuf.writerIndex(0);
        FriendlyByteBuf buf = new FriendlyByteBuf(byteBuf);

        states.write(buf);

        return buf;
    }
}
