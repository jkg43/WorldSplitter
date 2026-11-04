package com.jayy.world_splitter.propagator;

import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;

public class BFSTools
{
    public static int get4x4x4Index(Vec3i pos)
    {
        return (pos.getY() << 2 | pos.getZ()) << 2 | pos.getX();
    }
    public static int get4x4x4Index(int x, int y, int z)
    {
        return (y << 2 | z) << 2 | x;
    }
    public static int get4x4Index(int x, int z)
    {
        return (z << 2) | x;
    }
    public static int getXFrom4x4Index(int index)
    {
        return index & 3;
    }
    public static int getZFrom4x4Index(int index)
    {
        return (index >> 2) & 3;
    }
    public static int getChunkIndex(int chunkX, int chunkZ)
    {
        return get4x4Index(chunkX & 3, chunkZ & 3);
    }
    public static int getChunkIndex(ChunkPos chunkPos)
    {
        return get4x4Index(chunkPos.x & 3, chunkPos.z & 3);
    }
    public static int getChunkIndex(int sectionIndex)
    {
        return get4x4Index(sectionIndex & 3, (sectionIndex >> 2) & 3);
    }
    public static int getSectionIndex(ChunkPos chunkPos, int chunkSectionIndex)
    {
        return get4x4x4Index(chunkPos.x & 3, chunkSectionIndex & 3, chunkPos.z & 3);
    }
    public static int getSectionIndex(Vec3i sectionPos)
    {
        return get4x4x4Index(sectionPos.getX() & 3, sectionPos.getY() & 3, sectionPos.getZ() & 3);
    }
    public static Vec3i get4x4x4PosFromIndex(int index) {
        int x = index & 3;
        int z = (index >> 2) & 3;
        int y = (index >> 4) & 3;
        return new Vec3i(x, y, z);
    }
    public static int getXFrom4x4x4Index(int index) { return index & 3; }
    public static int getYFrom4x4x4Index(int index) { return (index >> 4) & 3; }
    public static int getZFrom4x4x4Index(int index) { return (index >> 2) & 3; }
    public static int get16x16x16Index(int x, int y, int z)
    {
        return (y << 4 | z) << 4 | x;
    }

    public static long supersectionPosAsLong(Vec3i supersectionPos)
    {
        // 20 bits for x and z, rest for y (24 bits)
        long x = (long) supersectionPos.getX() & 0xFFFFF;
        long y = (long) supersectionPos.getY() & 0xFFFFFF;
        long z = (long) supersectionPos.getZ() & 0xFFFFF;
        return (y << 40) | (z << 20) | x;
    }
    public static long supersectionHorizontalPosAsLong(Vec3i supersectionPos)
    {
        // 20 bits for x and z
        long x = (long) supersectionPos.getX() & 0xFFFFF;
        long z = (long) supersectionPos.getZ() & 0xFFFFF;
        return (z << 20) | x;
    }
}
