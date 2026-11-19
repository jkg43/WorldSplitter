package com.jayy.world_splitter.split;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import com.jayy.world_splitter.compat.directional.DirectionalBlockCompat;
import com.jayy.world_splitter.index.WSTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.VoxelShape;

public class Connectivity
{
    /*
    represent shape connectivity with a byte
    bits 0-5 represent if the block is connected in that direction or not
    bit 6 indicates if the block is static
    bit 7 indicates if the block is not air or fully liquid
     */
    public static final int NEG_Y_BIT = 0;
    public static final int POS_Y_BIT = 1;
    public static final int NEG_Z_BIT = 2;
    public static final int POS_Z_BIT = 3;
    public static final int NEG_X_BIT = 4;
    public static final int POS_X_BIT = 5;
    public static final int STATIC_BIT = 6;
    public static final int NON_EMPTY_BIT = 7;


    // bitmasks for the connect_facing_sides tag
    // it makes the block connect to all sides perpendicular to its facing direction
    // it does not make the block connect to its facing direction
    private static final Map<Direction,Byte> FACING_SIDES_MAP;
    static
    {
        FACING_SIDES_MAP = new EnumMap<>(Direction.class);
        FACING_SIDES_MAP.put(Direction.DOWN,    (byte)0b00111100);
        FACING_SIDES_MAP.put(Direction.UP,      (byte)0b00111100);
        FACING_SIDES_MAP.put(Direction.NORTH,   (byte)0b00110011);
        FACING_SIDES_MAP.put(Direction.SOUTH,   (byte)0b00110011);
        FACING_SIDES_MAP.put(Direction.WEST,    (byte)0b00001111);
        FACING_SIDES_MAP.put(Direction.EAST,    (byte)0b00001111);
    }


    public static byte getPositiveConnectivityOverride(BlockState block)
    {
        byte connectivity = (byte)0;
        Optional<Direction> facing = DirectionalBlockCompat.getFacingDirection(block);

        if (facing.isPresent())
        {
            if (block.is(WSTags.CONNECT_FACING))
            {
                connectivity |= (byte) (1 << facing.get().get3DDataValue());
            }
            if (block.is(WSTags.CONNECT_FACING_SIDES))
            {
                connectivity |= FACING_SIDES_MAP.get(facing.get()).byteValue();
            }
        }

        if (block.is(WSTags.CONNECT_ALL_SIDES))
        {
            connectivity |= (byte)(0b00111111);
        }

        return connectivity;
    }

    public static byte getNegativeConnectivityOverride(BlockState block)
    {
        byte connectivity = (byte)0;

        if (block.hasProperty(DoublePlantBlock.HALF))
        {
            DoubleBlockHalf half = block.getValue(DoublePlantBlock.HALF);
            if (half == DoubleBlockHalf.UPPER)
            {
                connectivity |= (byte)0b00111110;
            }
            else
            {
                connectivity |= (byte)0b00111100;
            }
        }
        
        return connectivity;
    }


    public static boolean areAdjacentHitboxesTouchingForSplit(Level level, BlockPos pos, Direction direction)
    {
        BlockState originalBlock = level.getBlockState(pos);
        BlockPos adjacentPos = pos.relative(direction);
        BlockState adjacentBlock = level.getBlockState(adjacentPos);

        byte originalConnectivity = computeConnectivity(level, originalBlock);
        byte adjacentConnectivity = computeConnectivity(level, adjacentBlock);

        boolean originalConnects = (originalConnectivity & (byte)(1 << direction.get3DDataValue())) != 0;
        boolean adjacentConnects = (adjacentConnectivity & (byte)(1 << direction.getOpposite().get3DDataValue())) != 0;
        
        return originalConnects && adjacentConnects;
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
    public static byte computeConnectivity(Level level,BlockState block)
    {
        if (block != null)
        {
            if (block.isAir() || block.getBlock() instanceof LiquidBlock)
            {
                return 0;
            }
            byte connectivity = (byte) (1 << NON_EMPTY_BIT);
            if (block.is(WSTags.STATIC))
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

            connectivity |= getPositiveConnectivityOverride(block);
            connectivity &= ~getNegativeConnectivityOverride(block);

            return connectivity;
        }
        else
        {
            return 0;
        }
    }
}
