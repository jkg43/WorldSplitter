package com.jayy.world_splitter.connectivity.positional_overrides;

import java.util.List;
import java.util.Optional;

import com.jayy.world_splitter.connectivity.LocalChunkAccess;
import com.jayy.world_splitter.connectivity.TreeType;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

public class LeavesPositionalOverride implements PositionalOverride
{
    @Override
    public boolean mightHaveOverride(BlockState block)
    {
        return block.hasProperty(LeavesBlock.PERSISTENT) && !block.getValue(LeavesBlock.PERSISTENT);
    }

    /*
    Each leaf finds the first leaf next to it with a distance one less, and connects to it
    Then it looks for leaves next to it whose connection would be to this leaf and connects to them
    Then it disconnects itself from any other blocks except:
     - logs
     - vines(which only connect on faces they are growing on)
     - snow layers(which only connect downwards)
    Leaves will not connect to a leaf or log of a different type

    To make sure they connect correctly, the search order for directions needs to be consistent
    Just using the Direction enum's ordering

    The dist value takes multiple ticks to update, so if there isn't a dist-1 connection 
      just connect to every leaf of the same type
    It will correct itself after the leaves update
    Also connect to every one of the same type if dist=7 (no connection to a log)

    All of this only applies to naturally generated leaves (persistent = false)
    Manually placed leaves will behave as normal blocks
    */
    @Override
    public short positionalOverride(LocalChunkAccess local, BlockState block, BlockPos pos)
    {
        byte posOverride = (byte)0;
        byte negOverride = (byte)0;

        List<TreeType> types = TreeType.getTypesForLeaf(local.level.registryAccess(), block.getBlock());

        Optional<Direction> connection = findLeafConnection(local, pos, block, types);
        if (connection.isPresent())
        {
            posOverride |= dirMask(connection.get());
        }

        for (Direction dir : Direction.values())
        {
            BlockPos adjacentPos = pos.relative(dir);
            BlockState adjacent = local.getState(adjacentPos);
            if (leafMatches(adjacent, types, block))
            {
                if (connection.isEmpty())
                {
                    posOverride |= dirMask(dir);
                }
                Optional<Direction> adjacentConnection = findLeafConnection(local, adjacentPos, adjacent, types);
                if (adjacentConnection.isPresent())
                {
                    if (dir == adjacentConnection.get().getOpposite())
                    {
                        posOverride |= dirMask(dir);
                    }
                }
                else
                {
                    posOverride |= dirMask(dir);
                }
            }
            else if (logMatches(adjacent, types))
            {
                posOverride |= dirMask(dir);
            }
            else if (adjacent.getBlock() instanceof VineBlock)
            {
                if (dir != Direction.UP && adjacent.getValue(VineBlock.PROPERTY_BY_DIRECTION.get(dir.getOpposite())))
                {
                    posOverride |= dirMask(dir);
                }
            }
            else if (adjacent.getBlock() instanceof SnowLayerBlock && dir == Direction.UP)
            {
                posOverride |= dirMask(dir);
            }
        }

        negOverride = (byte)(~posOverride & 0b00111111);

        return combineOverrides(posOverride, negOverride);
    }

    private Optional<Direction> findLeafConnection(LocalChunkAccess local, BlockPos pos, BlockState block, List<TreeType> types)
    {
        int dist = block.getValue(LeavesBlock.DISTANCE);
        if (dist == LeavesBlock.DECAY_DISTANCE)
        {
            return Optional.empty();
        }

        for (Direction dir : Direction.values())
        {
            BlockPos adjacentPos = pos.relative(dir);
            BlockState adjacent = local.getState(adjacentPos);
            if (leafMatches(adjacent, types, block))
            {
                int adjacentDist = adjacent.getValue(LeavesBlock.DISTANCE);
                if (adjacentDist == dist - 1)
                {
                    return Optional.of(dir);
                }
            }
            else if (logMatches(adjacent, types))
            {
                return Optional.of(dir);
            }
        }

        return Optional.empty();
    }

    private boolean leafMatches(BlockState leaf, List<TreeType> types, BlockState ref)
    {
        if (!mightHaveOverride(leaf))
        {
            return false;
        }
        if (types.size() == 0)
        {
            return leaf.getBlock() == ref.getBlock();
        }
        for (TreeType type : types)
        {
            if (type.hasLeaf(leaf.getBlock()))
            {
                return true;
            }
        }
        return false;
    }

    private boolean logMatches(BlockState log, List<TreeType> types)
    {
        if (types.size() == 0)
        {
            return log.is(BlockTags.LOGS);
        }
        for (TreeType type : types)
        {
            if (type.hasLog(log.getBlock()))
            {
                return true;
            }
        }
        return false;
    }
    
}
