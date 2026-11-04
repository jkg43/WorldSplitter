package com.jayy.world_splitter.split;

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

    private static byte getBitmask(Direction.Axis axis)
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

    public static boolean areAdjacentHitboxesTouchingForSplit(Level level, BlockPos pos, Direction direction)
    {
        BlockState originalBlock = level.getBlockState(pos);
        BlockPos adjacentPos = pos.relative(direction);
        BlockState adjacentBlock = level.getBlockState(adjacentPos);

        // skip blocks with no collision like tall grass, flowers, torches, liquids, etc
        VoxelShape originalCollision = originalBlock.getCollisionShape(level, pos);
        VoxelShape adjacentCollision = adjacentBlock.getCollisionShape(level, adjacentPos);

        if (originalCollision.isEmpty() || adjacentCollision.isEmpty())
        {
            return false;
        }

        VoxelShape originalShape = originalBlock.getShape(level,pos);
        VoxelShape adjacentShape = adjacentBlock.getShape(level,adjacentPos);

        // same condition as for determining cluster connection
        // both blocks need to touch the block edge on side they are connected by
        // they don't have to touch each other, just both touch the edge
        // could check if they touch each other using Shapes.joinIsNotEmpty with
        //   an AND check on the face shapes
        // did that originally but simplifed it for the cluster connection implementation
        // might add it back later
        return !originalShape.getFaceShape(direction).isEmpty() && 
               !adjacentShape.getFaceShape(direction.getOpposite()).isEmpty();

    }
}
