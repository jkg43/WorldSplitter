package com.jayy.world_splitter.index;

import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.items.SplittingAxe;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class Items
{
    public static final DeferredRegister.Items ITEMS_REGISTER = DeferredRegister.createItems(WorldSplitter.MOD_ID);


    public static final DeferredItem<Item> SPLITTING_AXE = ITEMS_REGISTER.registerItem(
        "splitting_axe",
        SplittingAxe::new,
        new Item.Properties().stacksTo(1)
    );

}

