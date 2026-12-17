package com.jayy.world_splitter.connectivity.positional_overrides;

import java.util.Collection;

import com.jayy.world_splitter.connectivity.LocalChunkAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface PositionalOverride
{
    public boolean mightHaveOverride(BlockState block);

    public short positionalOverride(LocalChunkAccess local,BlockState block,BlockPos pos);

    default boolean mightHavePositionalOverrides(Collection<BlockState> palette)
    {
        for (BlockState block : palette)
        {
            if (mightHaveOverride(block))
            {
                return true;
            }
        }

        return false;
    }


    default short combineOverrides(byte pos, byte neg)
    {
        return (short)(((neg & 0xFF) << 8) | (pos & 0xFF));
    }

    default byte dirMask(Direction dir)
    {
        return (byte)(1 << dir.get3DDataValue());
    }



    public static class DefaultPositionalOverride implements PositionalOverride
    {
        @Override
        public boolean mightHaveOverride(BlockState block)
        {
            return false;
        }

        @Override
        public short positionalOverride(LocalChunkAccess local, BlockState block, BlockPos pos)
        {
            return (short)0;
        }
        
    }
}
