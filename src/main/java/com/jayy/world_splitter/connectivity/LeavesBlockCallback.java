package com.jayy.world_splitter.connectivity;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import com.jayy.world_splitter.section.SectionManager;

import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

public class LeavesBlockCallback implements BlockSubLevelCollisionCallback
{
    public static final LeavesBlockCallback INSTANCE = new LeavesBlockCallback();
    private static final Map<ResourceKey<Level>,Set<BlockPos>> LEAVES_TO_REMOVE = new ConcurrentHashMap<>();

    // insta break if in a sublevel to prevent trees from getting stuck on each other's leaves
    public static final double NON_SUBLEVEL_BREAK_VELOCITY = 4.0;
    public static final double SUBLEVEL_BREAK_VELOCITY = 0.0;


    @Override
    public CollisionResult sable$onCollision(BlockPos pos, @Nullable BlockPos otherPos, Vector3d impactPosition, double impactVelocity)
    {
        SubLevelPhysicsSystem system = SubLevelPhysicsSystem.getCurrentlySteppingSystem();
        ServerLevel level = system.getLevel();

        BlockState state = level.getBlockState(pos);

        boolean isNaturalLeaf = state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT);

        if (!isNaturalLeaf)
        {
            return new CollisionResult(JOMLConversion.ZERO, false);
        }

        final double breakVelocity = SableCompanion.INSTANCE.isInPlotGrid(level, pos) ? SUBLEVEL_BREAK_VELOCITY : NON_SUBLEVEL_BREAK_VELOCITY;

        if (impactVelocity * impactVelocity > breakVelocity * breakVelocity)
        {
            Set<BlockPos> set = LEAVES_TO_REMOVE.computeIfAbsent(level.dimension(),k -> ConcurrentHashMap.newKeySet());
    
            set.add(pos);
            return new CollisionResult(JOMLConversion.ZERO, true);
        }

        return new CollisionResult(JOMLConversion.ZERO, false);
    }


    public static void breakLeaves(ServerLevel level)
    {
        Set<BlockPos> set = LEAVES_TO_REMOVE.computeIfAbsent(level.dimension(),k -> ConcurrentHashMap.newKeySet());

        for (BlockPos pos : set)
        {
            level.destroyBlock(pos, true);

            SectionManager.markSectionDirty(level, pos);
        }

        set.clear();
    }
}
