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
Disconnects operate on the following rules:
* Disconnects only happen when a block is broken or a connection between blocks is removed, not when something is placed
* Connections bewteen blocks are based on the hitbox you see when hovering over them, not their collision hitbox
* If a block's hitbox touches the side of a full block, it can connect in that direction. That means things like fences will not connect to their sides
* Connections are two way, so for two blocks to connect, both of their hitboxes must touch the face that connects them. Their hitboxes do not have to touch each other though, due to how the algorithm is implemented
* When something changes to make a connected group of blocks split up, smaller groups of blocks will always be disconnected from the largest group. The largest group will not become a physics object. So if you cut down a tree on a floating island, the island will stay where it is, but the tree will fall over
* If a group contains a block with the "world_splitter:static" block tag, that group will never become a physics object. By default, this tag contains all the blocks with the "minecraft:wither_immune" tag. This includes bedrock, operator blocks(command block, barrier, etc), and moving pistons.
* Splits created with the splitting axe disable connectivity between the two blocks the split is between