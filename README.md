Addon for Sable that makes disconnected blocks become physics objects
\
\
Modrinth: pending\
CurseForge: pending
\
\
The core of this mod is a custom BFS algorithm I created that can quickly stop propagation if a region hasn't been disconnected. It also relies on precomputing the connectivity between blocks to make the propagation faster. The code for the algorithm is in the "propagator" source folder.
\
\
\
Here are the basic rules for how it works:
* Assembly can only happen when a block is broken, or a connection between blocks is removed. Placing blocks won’t assemble anything.
* Smaller things get disconnected from larger things, and the larger thing stays where it is. So if you cut down a tree on a floating island, the island stays where it is, but the tree becomes a physics object.
* Blocks are connected based on their hitboxes, so they can only connect to things directly next to them (this is different than how sable does it)
* The hitbox used is the one you see with a black outline when you hover over a block, not the collision hitbox. If that hitbox doesn’t touch one of the sides, it won’t connect to anything on that side.
* Currently, there isn’t a way to assemble things without disconnecting them from something larger. If you wanted to make a floating island into a physics object, you would have to connect it to a larger landmass (like the ground) and then disconnect it. This is an intentional balancing and optimization decision.
* There are certain blocks (called “static blocks”) that will prevent anything connected to them from becoming physics objects. The main ones are bedrock, reinforced deepslate, and operator blocks like barriers and command blocks.

\
\
\
Static blocks are any blocks with the "world_splitter:static" tag, which by default contains all the blocks with the "minecraft:wither_immune" tag. This includes bedrock, operator blocks(command block, barrier, etc), and moving pistons.
\
\
Most blocks work as described above, but some have "overrides" that modify their connectivity behavior. To start, some are based on block tags:
* "world_splitter:connect_all_sides" makes a block able to connect to everything that neighbors it. By default, this just contains moving pistons, to prevent issues during motion.
* "world_splitter:connect_facing" is for directional blocks, and makes them connect in the direction they are facing. By default this contains pistons (to keep them connected to the piston head when extended) and cocoa(because its hitbox doesn't actually touch the log it is on).
* "world_splitter:connect_facing_sides" is similar to the previous, but connects all sides adjacent to the facing direction instead. By default this contains small cogs from create, so that cog chains are possible. Because their direction is stored in the cog class, there is a compatibility system so that those checks only happen if create is loaded.
* "world_splitter:disconnect_horizontal_sides" forces all horizontal sides to not be connected. By default, this is just for snow layers

\
\
\
There are also some connectivities that can't be determine just by tags because they depend on a block property. For these, there is custom code to handle them.
* Double tall plants: the lower block only connects above and below, and the upper block only connects below
* Sculk vein: only one side will be connected at a time, to prevent veins from holding blocks together
* Create belts with shafts don't actually have an extended hitbox for the shaft, so they are modified to connect along the shaft. This one also uses the compatibility system, so this override only happens if create is loaded.

\
\
By default, connectivity is stateless and just determined by the block state at each position. That has been true for everything so far, but some connectivities require information about the blocks around them. For these, there are "positional overrides", which check their surroundings to determine where they should connect.
\
\
The first is vines, which will only connect to blocks if they are the top vine in the chain. Any lower vines will just connect to the vines above and below them, not other blocks. This is to prevent just vines from holding things together.
\
\
The second is for tree leaves, which is more complicated. First, it only applies to naturally generated leaves, not ones placed by hand (based on the "persistent" property). Essentially, the leaves will try to find a single path back to a log by using the "distance" property. They will then connect only along that path, and not connect to anything else. This stops them from connecting to terrain, as well as other trees. However, the distance property takes multiple ticks to update, so if it isn't done updating, the leaves will just connect to all valid neighbors. Also, leaves will only connect to logs and leaves of a matching tree type. Tree types are defined using json files under "world_splitter/trees", which defines which logs and leaves are in a given tree type. More can be added using a datapack, to handle modded trees. If a leaf doesn't correspond to one of these tree types, it will just treat all logs and leaves as valid. I've also made natural leaves in sublevels extra fragile, so they will break as soon as they touch something. This is to prevent trees from getting caught on each other when cutting down trees in forests.
\
\
\
\
If you think there are any other overrides I should add, let me know!
