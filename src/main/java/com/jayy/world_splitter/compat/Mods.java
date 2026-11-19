package com.jayy.world_splitter.compat;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.LoadingModList;

public enum Mods
{
    CREATE("create");

    private final String id;
    private final boolean loaded;

    Mods(String mod_id)
    {
        id = mod_id;
        loaded = LoadingModList.get().getModFileById(mod_id) != null;
    }

    public String id()
    {
        return id;
    }

    public boolean isLoaded()
    {
        return loaded;
    }

    public ResourceLocation rl(String path)
    {
		return ResourceLocation.fromNamespaceAndPath(id, path);
	}
    
}
