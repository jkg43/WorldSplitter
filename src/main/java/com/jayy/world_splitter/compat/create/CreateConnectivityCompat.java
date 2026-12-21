package com.jayy.world_splitter.compat.create;

import com.jayy.world_splitter.compat.ConnectivityCompat.ModConnectivity;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltSlope;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class CreateConnectivityCompat implements ModConnectivity
{
    public byte getPositiveConnectivityOverride(BlockState block)
    {
        byte override = (byte)0;

        // make belts with shafts connect to the sides
        if (block.hasProperty(BeltBlock.PART))
        {
            BeltPart part = block.getValue(BeltBlock.PART);
            if (part == BeltPart.START || part == BeltPart.END)
            {
                if (block.getValue(BeltBlock.SLOPE) == BeltSlope.SIDEWAYS)
                {
                    override |= dirMask(Direction.UP);
                    override |= dirMask(Direction.DOWN);
                }
                else
                {
                    Direction dir = block.getValue(HorizontalKineticBlock.HORIZONTAL_FACING).getClockWise();
                    override |= dirMask(dir);
                    override |= dirMask(dir.getOpposite());
                }
            }
            if (block.getValue(BeltBlock.SLOPE) != BeltSlope.SIDEWAYS)
            {
                override |= dirMask(Direction.UP);
            }
        }

        return override;
    }
}
