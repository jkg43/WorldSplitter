package com.jayy.world_splitter.compat.directional;

import java.util.Optional;

import com.jayy.world_splitter.compat.create.CreateDirectionalCompat;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.core.Direction.AxisDirection.POSITIVE;

public class DirectionalBlockCompat
{
    private static final DirectionalBlockGetter[] mod_getters = {
        new CreateDirectionalCompat()
    };

    public static Optional<Direction> getFacingDirection(BlockState block)
    {
        if (block.hasProperty(DirectionalBlock.FACING))
        {
            return Optional.of(block.getValue(DirectionalBlock.FACING));
        }
        if (block.hasProperty(RotatedPillarBlock.AXIS))
        {
            return Optional.of(Direction.fromAxisAndDirection(block.getValue(RotatedPillarBlock.AXIS), POSITIVE));
        }
        if (block.hasProperty(HorizontalDirectionalBlock.FACING))
        {
            return Optional.of(block.getValue(HorizontalDirectionalBlock.FACING));
        }
        
        for (DirectionalBlockGetter getter : mod_getters)
        {
            Optional<Direction> facing = getter.getFacing(block);
            if (facing.isPresent())
            {
                return facing;
            }
        }

        return Optional.empty();
    }
    
}
