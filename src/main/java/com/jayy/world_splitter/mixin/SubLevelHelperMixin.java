package com.jayy.world_splitter.mixin;

import java.util.Collection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

@Mixin(SubLevelHelper.class)
public abstract class SubLevelHelperMixin
{

    // fix for the "Body was removed" bug when unloading a sublevel

    // I believe it is caused by removed sublevels having a null bounding box,
    //   which makes them return an infinite bounding box
    // when SubLevel.updateBoundingBox is called, it calls LevelPlot.getBoundingBox
    // for a removed sublevel, the local bounds are null, so it returns BoundingBox3i.EMPTY
    // that has Integer.MAX_VALUE for the min values and Integer.MIN_VALUE for the max values
    // that should never intersect with anything, but then SubLevel.updateBoundingBox
    //   transforms it to turn the local bounding box into a global one
    // that operation converts it from integer bounds to double bounds, and
    //   in the process flips the values back around
    // the max integer values are perfectly fine double values, giving very large bounds
    // that then intersects with everything when calling SubLevelContainer.queryIntersecting
    // in SubLevelHoldingChunkMap, SubLevelHelper.getLoadingDependencyChain is used
    //   to determine what sublevels intersect with one that is unloading, and thus which
    //   sublevels should be saved at the same time
    // the removed sublevel with the large bounding box will be one of these, so it is
    //   serialized with SubLevelSerializer.toData
    // one thing that does is save the sublevel's velocity
    // that call has a check using RapierPhysicsPipeline.assertBodyValid to make sure
    //   the body isn't removed
    // however the sublevel is removed, so it throws a RuntimeException and crashes

    // the fix is to make SubLevelHelper.getLoadingDependencyChain check each sublevel
    //   to make sure it is not removed before adding it the frontier set

    // going to submit a Sable pr with this fix after release if it isn't causing any issues

    /**
     * @reason need to use Overwrite for public static methods
     * @author Jayy
     * 
     * It was giving warnings without these tags
     */
    @Overwrite(remap = false)
    public static Collection<ServerSubLevel> getLoadingDependencyChain(final ServerSubLevel subLevel) {
        final ObjectOpenHashSet<ServerSubLevel> visited = new ObjectOpenHashSet<>();
        final ObjectOpenHashSet<ServerSubLevel> frontier = new ObjectOpenHashSet<>();

        if (!subLevel.isRemoved()) {
            frontier.add(subLevel);
        }

        while (!frontier.isEmpty()) {
            final ServerSubLevel current = frontier.iterator().next();

            frontier.remove(current);

            if (current.isRemoved()){
                continue;
            }

            visited.add(current);

            final Iterable<SubLevel> intersecting = Sable.HELPER.getAllIntersecting(current.getLevel(), new BoundingBox3d(current.boundingBox()));

            // Intersecting dependencies
            for (final SubLevel neighbor : intersecting) {
                final ServerSubLevel serverNeighbor = (ServerSubLevel) neighbor;

                if (!serverNeighbor.isRemoved() && !visited.contains(serverNeighbor)) {
                    frontier.add(serverNeighbor);
                }
            }

            // Actor dependencies
            for (final BlockEntitySubLevelActor actor : current.getPlot().getBlockEntityActors()) {
                final Iterable<SubLevel> loadingDependencies = actor.sable$getLoadingDependencies();

                if (loadingDependencies == null) continue;

                for (final SubLevel dependency : loadingDependencies) {
                    final ServerSubLevel serverDependency = (ServerSubLevel) dependency;

                    if (!dependency.isRemoved() && !visited.contains(serverDependency)) {
                        frontier.add(serverDependency);
                    }
                }
            }

        }

        return visited;
    }
}
