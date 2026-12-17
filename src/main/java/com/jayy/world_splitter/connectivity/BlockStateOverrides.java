package com.jayy.world_splitter.connectivity;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

public class BlockStateOverrides
{


    // make sculk veins only connect to one side at a time
    public static byte sculkVeinNegOverride(BlockState block)
    {
        byte override = (byte)0b00111111;
        for (Direction dir : Direction.values())
        {
            if (block.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir)))
            {
                override &= ~(byte)(1 << dir.get3DDataValue());
                break;
            }
        }

        return override;
    }
}
