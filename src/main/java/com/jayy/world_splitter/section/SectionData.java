package com.jayy.world_splitter.section;

import java.util.Optional;
import java.util.stream.LongStream;

import com.jayy.world_splitter.index.Attachments;
import com.jayy.world_splitter.index.Tags;
import com.jayy.world_splitter.section.ChunkSectionBitDataCache.SectionBitData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.IdMapper;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.shapes.VoxelShape;

/*
Stores connectivity data for a given section (16x16x16 aligned region of blocks, aka subchunk)
*/
public class SectionData
{
    private static final int NUM_CLUSTERS = 64;
    /*
    4 longs per cluster
     - nonAir: which blocks are not air
     - xCon: if a block is connected to its neighbor in the pos X direction
     - yCon and zCon: same
     */
    private long[] data;
    public static final int NON_AIR_OFFSET = 0;
    public static final int X_CON_OFFSET = 1;
    public static final int Y_CON_OFFSET = 2;
    public static final int Z_CON_OFFSET = 3;
    public static final int LONGS_PER_CLUSTER = 4;

    /*
    Also need to store negative connectivity data on chunk borders
    store as an array of longs per side representing the bitmask
     */
    private long[] negXBorderData;
    private long[] negYBorderData;
    private long[] negZBorderData;
    public static final int NUM_BORDER_CLUSTERS_PER_SIDE = 4*4;
    // keeps track of which blocks are static (bedrock, etc)
    // only present if any blocks in the cluster are static
    private long[] staticBlocks;

    // working array, not saved or used after initial computation
    // stores if the block at a given index connects in the negative directions
    private long[] negCon;
    private static final int NEG_X_CON_OFFSET = 0;
    private static final int NEG_Y_CON_OFFSET = 1;
    private static final int NEG_Z_CON_OFFSET = 2;
    private static final int NUM_NEG_CON_LONGS = 3;

    public static final Codec<SectionData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.LONG_STREAM.optionalFieldOf("section_cluster_data").forGetter(c ->
                c.getData() == null ? Optional.empty() : Optional.of(LongStream.of(c.getData()))),
            Codec.LONG_STREAM.optionalFieldOf("neg_x_border_data").forGetter(c ->
                c.getNegXBorderData() == null ? Optional.empty() : Optional.of(LongStream.of(c.getNegXBorderData()))),
            Codec.LONG_STREAM.optionalFieldOf("neg_y_border_data").forGetter(c ->
                c.getNegYBorderData() == null ? Optional.empty() : Optional.of(LongStream.of(c.getNegYBorderData()))),
            Codec.LONG_STREAM.optionalFieldOf("neg_z_border_data").forGetter(c ->
                c.getNegZBorderData() == null ? Optional.empty() : Optional.of(LongStream.of(c.getNegZBorderData()))),
            Codec.LONG_STREAM.optionalFieldOf("static_blocks").forGetter(c ->
                c.getStaticBlocks() == null ? Optional.empty() : Optional.of(LongStream.of(c.getStaticBlocks())))
        ).apply(instance,(data,negX,negY,negZ,staticBlocks) -> new SectionData(
            data.map(LongStream::toArray).orElse(null),
            negX.map(LongStream::toArray).orElse(null),
            negY.map(LongStream::toArray).orElse(null),
            negZ.map(LongStream::toArray).orElse(null),
            staticBlocks.map(LongStream::toArray).orElse(null)
        ))
    );


    private static final IdMapper<BlockState> registry = Block.BLOCK_STATE_REGISTRY;


    /*
    represent shape connectivity with a byte
    bits 0-5 represent if the block is connected in that direction or not
    bit 6 indicates if the block is static
    bit 7 indicates if the block is not air or fully liquid
     */
    private static final int NEG_Y_BIT = 0;
    private static final int POS_Y_BIT = 1;
    private static final int NEG_Z_BIT = 2;
    private static final int POS_Z_BIT = 3;
    private static final int NEG_X_BIT = 4;
    private static final int POS_X_BIT = 5;
    private static final int STATIC_BIT = 6;
    private static final int NON_EMPTY_BIT = 7;
    private byte[] shapes = null;
    private Int2ByteOpenHashMap globalPaletteShapeMap = null;
    // masks for selecting certain blocks within a cluster
    public static final long POS_X_FACE_MASK,POS_Y_FACE_MASK,POS_Z_FACE_MASK,
        NEG_X_FACE_MASK,NEG_Y_FACE_MASK,NEG_Z_FACE_MASK;
    public static final long ALL_BLOCKS_MASK = ~0L;
    static
    {
        long posX,posY,posZ,negX,negY,negZ;
        posX = posY = posZ = negX = negY = negZ = 0L;
        for (int x = 0; x < 4; x++)
        {
            for (int y = 0; y < 4; y++)
            {
                for (int z = 0; z < 4; z++)
                {
                    int index = getIndexInCluster(x,y,z);
                    long mask = 1L << index;
                    if (x == 0)
                    {
                        negX |= mask;
                    }
                    else if (x == 3)
                    {
                        posX |= mask;
                    }
                    if (y == 0)
                    {
                        negY |= mask;
                    }
                    else if (y == 3)
                    {
                        posY |= mask;
                    }
                    if (z == 0)
                    {
                        negZ |= mask;
                    }
                    else if (z == 3)
                    {
                        posZ |= mask;
                    }
                }
            }
        }
        POS_X_FACE_MASK = posX;
        POS_Y_FACE_MASK = posY;
        POS_Z_FACE_MASK = posZ;
        NEG_X_FACE_MASK = negX;
        NEG_Y_FACE_MASK = negY;
        NEG_Z_FACE_MASK = negZ;
    }



    public SectionData(ServerLevel level,ChunkAccess chunk, LevelChunkSection chunkSection, SectionPos sectionPos, boolean hasOnlyAir)
    {
        SectionBitData sectionBitData = hasOnlyAir ? null : ChunkSectionBitDataCache.getSectionBitData(level,chunkSection,sectionPos);
        computeInitialData(level, sectionBitData, hasOnlyAir);
        if (chunk.hasData(Attachments.SPLIT_MAP_ATTACHMENT.get()))
        {
            compute(sectionBitData,chunk.getData(Attachments.SPLIT_MAP_ATTACHMENT.get()),sectionPos.origin());
        }
        else
        {
            compute(sectionBitData,null,sectionPos.origin());
        }
    }
    public SectionData(long[] data, long[] negXBorderData, long[] negYBorderData, long[] negZBorderData, long[] staticBlocks)
    {
        this.data = data;
        this.negXBorderData = negXBorderData;
        this.negYBorderData = negYBorderData;
        this.negZBorderData = negZBorderData;
        this.staticBlocks = staticBlocks;
    }


    public void computeInitialData(ServerLevel level, SectionBitData sectionBitData, boolean hasOnlyAir)
    {
        if (hasOnlyAir)
        {
            data = null;
            negCon = null;
            negXBorderData = null;
            negYBorderData = null;
            negZBorderData = null;
            staticBlocks = null;
            return;
        }
        else
        {
            data = new long[NUM_CLUSTERS * LONGS_PER_CLUSTER];
            negCon = new long[NUM_CLUSTERS * NUM_NEG_CON_LONGS];
            negXBorderData = new long[NUM_BORDER_CLUSTERS_PER_SIDE];
            negYBorderData = new long[NUM_BORDER_CLUSTERS_PER_SIDE];
            negZBorderData = new long[NUM_BORDER_CLUSTERS_PER_SIDE];
            staticBlocks = new long[NUM_CLUSTERS];
        }

        switch (sectionBitData.paletteType())
        {
            case SINGLE -> {
                shapes = new byte[1];
                BlockState block = sectionBitData.states()[0];
                shapes[0] = computeConnectivityByte(level, block);
            }
            case LINEAR_OR_HASH -> {
                int numStates = sectionBitData.states().length;
                shapes = new byte[numStates];
                for (int i = 0; i < numStates; i++)
                {
                    shapes[i] = computeConnectivityByte(level,sectionBitData.states()[i]);
                }
            }
            case GLOBAL -> {
                globalPaletteShapeMap = new Int2ByteOpenHashMap();
                for (int i = 0; i < 16 * 16 * 16; i++)
                {
                    globalPaletteShapeMap.computeIfAbsent(sectionBitData.storage().get(i),
                        id -> computeConnectivityByte(level,registry.byId(id)));
                }
            }
        }
    }

    public void reset(SectionData newSection)
    {
        this.data = newSection.getData();
        this.negXBorderData = newSection.getNegXBorderData();
        this.negYBorderData = newSection.getNegYBorderData();
        this.negZBorderData = newSection.getNegZBorderData();
        this.staticBlocks = newSection.getStaticBlocks();
    }

    private void compute(SectionBitData sectionBitData,Long2ByteMap splitMap,Vec3i sectionOrigin)
    {
        if (hasOnlyAir())
        {
            return;
        }

        computeInitialConnectivity(sectionBitData,splitMap,sectionOrigin);
        connectClusterInternals();

        negCon = null; // get rid of working array
    }

    private void computeInitialConnectivity(SectionBitData sectionBitData,Long2ByteMap splitMap,Vec3i sectionOrigin)
    {
        int x = 0;
        int y = 0;
        int z = 0;
        boolean anyStatic = false;
        BitStorage storage = sectionBitData.storage();
        for (int index = 0; index < 16 * 16 * 16; index++) // index of block within section
        {
            int clusterIndex = getIndexInCluster(x >> 2, y >> 2, z >> 2); // index of cluster within section
            int blockIndex = getIndexInCluster(x & 3, y & 3, z & 3); // index of block within cluster
            byte shape = switch (sectionBitData.paletteType())
            {
                case SINGLE -> shapes[0];
                case LINEAR_OR_HASH -> shapes[storage.get(index)];
                case GLOBAL -> globalPaletteShapeMap.get(storage.get(index));
            };

            int worldx = sectionOrigin.getX() + x;
            int worldy = sectionOrigin.getY() + y;
            int worldz = sectionOrigin.getZ() + z;
            long blockPos = BlockPos.asLong(worldx, worldy, worldz);
            
            if (splitMap != null && splitMap.containsKey(blockPos))
            {
                shape &= ~splitMap.get(blockPos);
            }

            long blockMask = 1L << blockIndex;
            int clusterOffset = clusterIndex * LONGS_PER_CLUSTER;
            int negClusterOffset = clusterIndex * NUM_NEG_CON_LONGS;

            // updates the longs based on the shape bitmask
            // the minus sign converts 1 to a mask of all 1s and leaves 0 as all 0s
            data[clusterOffset+NON_AIR_OFFSET] |= (-((shape >> NON_EMPTY_BIT) & 1) & blockMask);
            data[clusterOffset+X_CON_OFFSET] |= (-((shape >> POS_X_BIT) & 1) & blockMask);
            data[clusterOffset+Y_CON_OFFSET] |= (-((shape >> POS_Y_BIT) & 1) & blockMask);
            data[clusterOffset+Z_CON_OFFSET] |= (-((shape >> POS_Z_BIT) & 1) & blockMask);
            negCon[negClusterOffset+NEG_X_CON_OFFSET] |= (-((shape >> NEG_X_BIT) & 1) & blockMask);
            negCon[negClusterOffset+NEG_Y_CON_OFFSET] |= (-((shape >> NEG_Y_BIT) & 1) & blockMask);
            negCon[negClusterOffset+NEG_Z_CON_OFFSET] |= (-((shape >> NEG_Z_BIT) & 1) & blockMask);

            if ((shape & (1 << STATIC_BIT)) != 0)
            {
                anyStatic = true;
                staticBlocks[clusterIndex] |= blockMask;
            }


            x++;
            if (x == 16)
            {
                z++;
                x = 0;
            }
            if (z == 16)
            {
                y++;
                z = 0;
            }
        }

        if (!anyStatic)
        {
            staticBlocks = null;
        }
    }

    private void connectClusterInternals()
    {
        int clusterX = 0;
        int clusterY = 0;
        int clusterZ = 0;
        for (int clusterIndex = 0; clusterIndex < NUM_CLUSTERS; clusterIndex++)
        {
            int clusterOffset = clusterIndex * LONGS_PER_CLUSTER;
            int negClusterOffset = clusterIndex * NUM_NEG_CON_LONGS;
            long clusterPosX = data[clusterOffset+X_CON_OFFSET];
            long clusterPosY = data[clusterOffset+Y_CON_OFFSET];
            long clusterPosZ = data[clusterOffset+Z_CON_OFFSET];
            long clusterNegX = negCon[negClusterOffset+NEG_X_CON_OFFSET];
            long clusterNegY = negCon[negClusterOffset+NEG_Y_CON_OFFSET];
            long clusterNegZ = negCon[negClusterOffset+NEG_Z_CON_OFFSET];

            // if the neighbor is in a different section, use the all blocks mask to preserve face connectivity data
            // neighbor direction names are based on the face they connect to, from the neighbor's perspective
            long neighborNegX = clusterX == 3 ? ALL_BLOCKS_MASK : negCon[getIndexInCluster(clusterX+1,clusterY,clusterZ)*NUM_NEG_CON_LONGS+NEG_X_CON_OFFSET];
            long neighborNegY = clusterY == 3 ? ALL_BLOCKS_MASK : negCon[getIndexInCluster(clusterX,clusterY+1,clusterZ)*NUM_NEG_CON_LONGS+NEG_Y_CON_OFFSET];
            long neighborNegZ = clusterZ == 3 ? ALL_BLOCKS_MASK : negCon[getIndexInCluster(clusterX,clusterY,clusterZ+1)*NUM_NEG_CON_LONGS+NEG_Z_CON_OFFSET];

            // ensures internal connectivity is in both directions before marking the positive direction as connected
            // shift the negative masks down by 1 block in order to align them with the positive indices
            // need to clear the negative faces first so they don't shift into other data, they will be processed later
            // also need to not modify the positive faces to avoid clearing data that will be needed later
            clusterPosX &= ((clusterNegX & ~NEG_X_FACE_MASK) >>> 1) | POS_X_FACE_MASK;
            clusterPosY &= ((clusterNegY & ~NEG_Y_FACE_MASK) >>> 4*4) | POS_Y_FACE_MASK;
            clusterPosZ &= ((clusterNegZ & ~NEG_Z_FACE_MASK) >>> 4) | POS_Z_FACE_MASK;

            // for connecting to neighbors, use face masks to isolate the sides we want and prevent issues when shifting
            neighborNegX &= NEG_X_FACE_MASK;
            neighborNegY &= NEG_Y_FACE_MASK;
            neighborNegZ &= NEG_Z_FACE_MASK;

            // shift the resulting masks to the opposite side to align with the current cluster's mask
            neighborNegX <<= 3;             // x: 0 -> 3
            neighborNegY <<= 3 * 4 * 4;     // y: 0 -> 3
            neighborNegZ <<= 3 * 4;         // z: 0 -> 3

            // update only the connecting positive faces, leave the rest unchanged
            clusterPosX = (clusterPosX & ~POS_X_FACE_MASK) | (clusterPosX & neighborNegX & POS_X_FACE_MASK);
            clusterPosY = (clusterPosY & ~POS_Y_FACE_MASK) | (clusterPosY & neighborNegY & POS_Y_FACE_MASK);
            clusterPosZ = (clusterPosZ & ~POS_Z_FACE_MASK) | (clusterPosZ & neighborNegZ & POS_Z_FACE_MASK);

            // after processing, edges connecting to other sections will just store their own one sided
            //   connectivity data instead of bidirectional
            // those connections need to be repaired later
            // to do this, need to store the negative connectivity data on chunk edges
            // shift the border data to the opposite face to make comparisons faster during propagation
            if (clusterX == 0)
            {
                int negXBorderIndex = getNegXIndex(clusterY,clusterZ);
                negXBorderData[negXBorderIndex] = (clusterNegX & NEG_X_FACE_MASK);
            }
            if (clusterY == 0)
            {
                int negYBorderIndex = getNegYIndex(clusterX,clusterZ);
                negYBorderData[negYBorderIndex] = (clusterNegY & NEG_Y_FACE_MASK);
            }
            if (clusterZ == 0)
            {
                int negZBorderIndex = getNegZIndex(clusterX,clusterY);
                negZBorderData[negZBorderIndex] = (clusterNegZ & NEG_Z_FACE_MASK);
            }

            data[clusterOffset+X_CON_OFFSET] = clusterPosX;
            data[clusterOffset+Y_CON_OFFSET] = clusterPosY;
            data[clusterOffset+Z_CON_OFFSET] = clusterPosZ;

            clusterX++;
            if (clusterX == 4)
            {
                clusterZ++;
                clusterX = 0;
            }
            if (clusterZ == 4)
            {
                clusterY++;
                clusterZ = 0;
            }
        }
    }


    public long[] getData() { return data; }
    public long[] getNegXBorderData() { return negXBorderData; }
    public long[] getNegYBorderData() { return negYBorderData; }
    public long[] getNegZBorderData() { return negZBorderData; }
    public long[] getStaticBlocks() { return staticBlocks; }
    public long getBorderData(Vec3i clusterPos, Direction dir)
    {
        if (dir.getAxisDirection() == Direction.AxisDirection.POSITIVE)
        {
            return getPosBorderData(clusterPos,dir.getAxis());
        }
        else
        {
            return getNegBorderData(clusterPos,dir.getAxis());
        }
    }
    public long getNegBorderData(Vec3i clusterPos, Direction.Axis axis)
    {
        if (axis == Direction.Axis.X)
        {
            return negXBorderData[getNegXIndex(clusterPos.getY(),clusterPos.getZ())];
        }
        else if (axis == Direction.Axis.Y)
        {
            return negYBorderData[getNegYIndex(clusterPos.getX(),clusterPos.getZ())];
        }
        else
        {
            return negZBorderData[getNegZIndex(clusterPos.getX(),clusterPos.getY())];
        }
    }

    public long getPosBorderData(Vec3i clusterPos, Direction.Axis axis)
    {
        if (axis == Direction.Axis.X)
        {
            int clusterIndex = getIndexInCluster(3,clusterPos.getY(),clusterPos.getZ());
            return (data[clusterIndex*LONGS_PER_CLUSTER+X_CON_OFFSET] & POS_X_FACE_MASK);
        }
        else if (axis == Direction.Axis.Y)
        {
            int clusterIndex = getIndexInCluster(clusterPos.getX(),3,clusterPos.getZ());
            return (data[clusterIndex*LONGS_PER_CLUSTER+Y_CON_OFFSET] & POS_Y_FACE_MASK);
        }
        else
        {
            int clusterIndex = getIndexInCluster(clusterPos.getX(),clusterPos.getY(),3);
            return (data[clusterIndex*LONGS_PER_CLUSTER+Z_CON_OFFSET] & POS_Z_FACE_MASK);
        }
    }

    public static long getFaceMask(Direction dir)
    {
        if (dir.getAxisDirection() == Direction.AxisDirection.POSITIVE)
        {
            return getPosFaceMask(dir.getAxis());
        }
        else
        {
            return getNegFaceMask(dir.getAxis());
        }
    }
    public static long getPosFaceMask(Direction.Axis axis)
    {
        return switch (axis)
        {
            case X -> POS_X_FACE_MASK;
            case Y -> POS_Y_FACE_MASK;
            case Z -> POS_Z_FACE_MASK;
        };
    }
    public static long getNegFaceMask(Direction.Axis axis)
    {
        return switch (axis)
        {
            case X -> NEG_X_FACE_MASK;
            case Y -> NEG_Y_FACE_MASK;
            case Z -> NEG_Z_FACE_MASK;
        };
    }
    public static int getShiftMultiplier(Direction.Axis axis)
    {
        return switch (axis)
        {
            case X -> 1;
            case Y -> 4*4;
            case Z -> 4;
        };
    }

    public long getPosCon(Vec3i clusterPos, Direction.Axis axis)
    {
        int clusterIndex = getIndexInCluster(clusterPos.getX(),clusterPos.getY(),clusterPos.getZ());
        return switch (axis)
        {
          case X -> getXCon(clusterIndex);
          case Y -> getYCon(clusterIndex);
          case Z -> getZCon(clusterIndex);
        };
    }

    public long getNonAir(int clusterIndex)
    {
        return data[clusterIndex * LONGS_PER_CLUSTER + NON_AIR_OFFSET];
    }
    public long getXCon(int clusterIndex)
    {
        return data[clusterIndex * LONGS_PER_CLUSTER + X_CON_OFFSET];
    }
    public long getYCon(int clusterIndex)
    {
        return data[clusterIndex * LONGS_PER_CLUSTER + Y_CON_OFFSET];
    }
    public long getZCon(int clusterIndex)
    {
        return data[clusterIndex * LONGS_PER_CLUSTER + Z_CON_OFFSET];
    }
    public long getStaticBlocks(int clusterIndex)
    {
        return staticBlocks[clusterIndex];
    }



    /*
    using getShape with a dummy position is fine, I checked all overrides of it and only some use the level and pos:

    getOffset: only accesses the block pos to seed the random offset
    should be fine if all blocks have the same dummy pos because they will have the same random offset and connect
     - test with bamboo

    create$getShape: I think this is fine - test analog lever

    unfortunately there are some block entities that get their shape from the block getter,
    although they only access their own position, so probably fine to use the chunk access instead of level if needed
    FactoryPanelBlock
    ShulkerBoxBlock

    however both of these (and any other block entities should) handle getting null from getBlockEntity with
        an appropriate fallback shape, so we can just pass in a dummy value
    want to make sure the dummy value doesn't return an actual block entity
     - make the block pos out of bounds, will just not return a value when checking

     potential other method: use a dummy block getter that just always returns null

 */
    private static final BlockPos dummyPos = new BlockPos(0,-10000,0);
    private static byte computeConnectivityByte(ServerLevel level,BlockState block)
    {
        if (block != null)
        {
            if (block.isAir() || block.getBlock() instanceof LiquidBlock)
            {
                return 0;
            }
            byte connectivity = (byte) (1 << NON_EMPTY_BIT);
            if (block.is(Tags.STATIC_TAG))
            {
                connectivity |= (byte) (1 << STATIC_BIT);
            }
            VoxelShape shape = block.getShape(level,dummyPos);
            for (Direction dir : Direction.values())
            {
                VoxelShape face = shape.getFaceShape(dir);
                if (!face.isEmpty())
                {
                    connectivity |= (byte) (1 << dir.get3DDataValue());
                }
            }

            // stops piston head and base from separating
            if ((block.is(Blocks.PISTON) || block.is(Blocks.STICKY_PISTON)))
            {
                Direction facing = block.getValue(PistonBaseBlock.FACING);
                connectivity |= (byte) (1 << facing.get3DDataValue());
            }
            // make moving pistons prevent disconnects on their sides
            if (block.is(Blocks.MOVING_PISTON))
            {
                connectivity |= (byte)(0b00111111);
            }

            return connectivity;
        }
        else
        {
            return 0;
        }
    }

    public static int getIndexInCluster(int x, int y, int z)
    {
        return (y << 2 | z) << 2 | x;
    }

    public boolean hasOnlyAir()
    {
        return data == null;
    }

    public boolean hasStatic()
    {
        return staticBlocks != null;
    }


    public static int getNegXIndex(int clusterY, int clusterZ)
    {
        return (clusterY << 2) | (clusterZ & 3);
    }
    public static int getNegYIndex(int clusterX, int clusterZ)
    {
        return (clusterX << 2) | (clusterZ & 3);
    }
    public static int getNegZIndex(int clusterX, int clusterY)
    {
        return (clusterY << 2) | (clusterX & 3);
    }


}
