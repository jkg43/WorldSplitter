package com.jayy.world_splitter.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.jayy.world_splitter.connectivity.LeavesBlockCallback;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import net.minecraft.world.level.block.LeavesBlock;

@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin implements BlockWithSubLevelCollisionCallback
{
    @Override
    public BlockSubLevelCollisionCallback sable$getCallback()
    {
        return LeavesBlockCallback.INSTANCE;
    }
}
