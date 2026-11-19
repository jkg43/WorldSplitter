package com.jayy.world_splitter.compat.directional;

import java.util.Optional;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface DirectionalBlockGetter
{
    public Optional<Direction> getFacing(BlockState block);
}
