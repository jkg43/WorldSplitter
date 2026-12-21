package com.jayy.world_splitter.compat;

import com.jayy.world_splitter.compat.create.CreateConnectivityCompat;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public enum ConnectivityCompat
{
    CREATE(Mod.CREATE,new CreateConnectivityCompat());


    private Mod mod;
    private ModConnectivity modConnectivity;

    private ConnectivityCompat(Mod mod, ModConnectivity modConnectivity)
    {
        this.mod = mod;
        this.modConnectivity = modConnectivity;
    }


    public static interface ModConnectivity
    {
        default public byte getPositiveConnectivityOverride(BlockState block)
        {
            return (byte)0;
        }
        default public byte getNegativeConnectivityOverride(BlockState block)
        {
            return (byte)0;
        }

        default byte dirMask(Direction dir)
        {
            return (byte)(1 << dir.get3DDataValue());
        }
    }

    public static byte getPositiveOverrides(BlockState block)
    {
        for (ConnectivityCompat compat : values())
        {
            if (compat.mod.isLoaded())
            {
                return compat.modConnectivity.getPositiveConnectivityOverride(block);
            }
        }
        return (byte)0;
    }

    public static byte getNegativeOverrides(BlockState block)
    {
        for (ConnectivityCompat compat : values())
        {
            if (compat.mod.isLoaded())
            {
                return compat.modConnectivity.getNegativeConnectivityOverride(block);
            }
        }
        return (byte)0;
    }
    
}
