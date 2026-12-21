package com.jayy.world_splitter.compat.create;

import static net.minecraft.core.Direction.AxisDirection.POSITIVE;

import java.util.Optional;

import com.jayy.world_splitter.compat.DirectionalBlockCompat.DirectionalBlockGetter;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class CreateDirectionalCompat implements DirectionalBlockGetter
{
    public Optional<Direction> getFacing(BlockState block)
    {
        if (block.hasProperty(HorizontalAxisKineticBlock.HORIZONTAL_AXIS))
        {
            return Optional.of(Direction.fromAxisAndDirection(
                block.getValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS),POSITIVE));
        }
        if (block.hasProperty(HorizontalKineticBlock.HORIZONTAL_FACING))
        {
            return Optional.of(block.getValue(HorizontalKineticBlock.HORIZONTAL_FACING));
        }
        if (block.hasProperty(RotatedPillarKineticBlock.AXIS))
        {
            return Optional.of(Direction.fromAxisAndDirection(
                block.getValue(RotatedPillarKineticBlock.AXIS), POSITIVE));
        }
        if (block.hasProperty(DirectionalKineticBlock.FACING))
        {
            return Optional.of(block.getValue(DirectionalKineticBlock.FACING));
        }
    
        return Optional.empty();
    }
}
