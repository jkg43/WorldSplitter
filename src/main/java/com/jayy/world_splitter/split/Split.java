package com.jayy.world_splitter.split;

import com.jayy.world_splitter.section.SectionData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public record Split(long pos, byte bitmask)
{
    public static Split from(BlockPos pos, Direction dir)
    {
        Direction.Axis axis = dir.getAxis();
        BlockPos origin = dir.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? pos.relative(dir) : pos;
        return new Split(origin.asLong(),getBitmask(axis));
    }

    public static byte getBitmask(Direction.Axis axis)
    {
        Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        return (byte)(1 << dir.get3DDataValue());
    }

    public boolean containsAxis(Direction.Axis axis)
    {
        Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        return ((1 << dir.get3DDataValue()) & bitmask) != 0;
    }

    public static boolean containsAxis(byte bitmask,Direction.Axis axis)
    {
        Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        return ((1 << dir.get3DDataValue()) & bitmask) != 0;
    }


}
