package com.jayy.world_splitter.compat;

import java.util.Optional;

import com.jayy.world_splitter.compat.create.CreateDirectionalCompat;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.core.Direction.AxisDirection.POSITIVE;

public enum DirectionalBlockCompat
{
    CREATE(Mod.CREATE,new CreateDirectionalCompat());

    private final Mod mod;
    private final DirectionalBlockGetter getter;

    private DirectionalBlockCompat(Mod mod, DirectionalBlockGetter getter)
    {
        this.mod = mod;
        this.getter = getter;
    }

    public static interface DirectionalBlockGetter
    {
        public Optional<Direction> getFacing(BlockState block);
    }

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
        
        for (DirectionalBlockCompat compat : values())
        {
            if (compat.mod.isLoaded())
            {
                Optional<Direction> facing = compat.getter.getFacing(block);
                if (facing.isPresent())
                {
                    return facing;
                }
            }
        }

        return Optional.empty();
    }
    
}
