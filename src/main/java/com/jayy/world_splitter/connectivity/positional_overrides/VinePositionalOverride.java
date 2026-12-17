package com.jayy.world_splitter.connectivity.positional_overrides;

import com.jayy.world_splitter.connectivity.LocalChunkAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class VinePositionalOverride implements PositionalOverride
{

    @Override
    public boolean mightHaveOverride(BlockState block)
    {
        return block.getBlock() instanceof VineBlock;
    }


    // don't connect to non-vines below, and only connect above if it's a vine or the current vine is present there
    // when connecting to another vine, make sure they have a face in common
    // don't connect to the other sides except where the current vine is present
    // and only connect to the sides if there isn't a connected vine above or the current vine doesn't connect above
    // also prevent connectivity across sides when the vines don't touch
    //   ex vine on only north and south sides
    //   just pick on side to connect to, prioritizing sides that vines above have
    @Override
    public short positionalOverride(LocalChunkAccess local, BlockState block, BlockPos pos)
    {   
        if (!mightHaveOverride(block))
        {
            return (short)0;
        }
            
        byte posOverride = (byte)0;
        byte negOverride = (byte)0;

        boolean up = block.getValue(VineBlock.UP);
        boolean east = block.getValue(VineBlock.EAST);
        boolean west = block.getValue(VineBlock.WEST);
        boolean north = block.getValue(VineBlock.NORTH);
        boolean south = block.getValue(VineBlock.SOUTH);

        // check if the vine has only 2 sides, which are opposite each other
        boolean only2SidesX = !up && east && west && !north && !south;
        boolean only2SidesZ = !up && !east && !west && north && south;

        BlockState above = local.getState(pos.relative(Direction.UP));

        boolean aboveConnects = mightHaveOverride(above) && vinesHaveCommonFace(block, above);

        boolean aboveEast = aboveConnects && above.getValue(VineBlock.EAST);
        boolean aboveSouth = aboveConnects && above.getValue(VineBlock.SOUTH);

        if (only2SidesX)
        {
            if (aboveEast)
            {
                negOverride |= dirMask(Direction.WEST);
            }
            else
            {
                negOverride |= dirMask(Direction.EAST);
            }
        }
        else if (only2SidesZ)
        {
            if (aboveSouth)
            {
                negOverride |= dirMask(Direction.NORTH);
            }
            else
            {
                negOverride |= dirMask(Direction.SOUTH);
            }
        }

        boolean connectedAbove = up || aboveConnects;
        if (!connectedAbove)
        {
            negOverride |= dirMask(Direction.UP);
        }

        for (Direction dir : VineBlock.PROPERTY_BY_DIRECTION.keySet())
        {
            if (dir == Direction.UP)
            {
                continue;
            }
            if (!block.getValue(VineBlock.PROPERTY_BY_DIRECTION.get(dir)))
            {
                negOverride |= dirMask(dir);
            }
            else if (connectedAbove)
            {
                negOverride |= dirMask(dir);
            }
        }

        BlockState below = local.getState(pos.relative(Direction.DOWN));
        if (!mightHaveOverride(below) || !vinesHaveCommonFace(block, below))
        {
            negOverride |= dirMask(Direction.DOWN);
        }

        return combineOverrides(posOverride, negOverride);
    }

    private boolean vinesHaveCommonFace(BlockState vine1, BlockState vine2)
    {
        for(Direction dir : Direction.Plane.HORIZONTAL)
        {
            BooleanProperty property = VineBlock.PROPERTY_BY_DIRECTION.get(dir);
            if (vine1.getValue(property) && vine2.getValue(property))
            {
                return true;
            }
        }
        return false;
    }
    
}
