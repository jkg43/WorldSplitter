package com.jayy.world_splitter.connectivity;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;

import com.jayy.world_splitter.WorldSplitter;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

public record TreeType(List<Block> logs, List<Block> leaves)
{
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final Codec<TreeType> CODEC = RecordCodecBuilder.create(i -> i.group(
        BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("logs").forGetter(TreeType::logs),
        BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("leaves").forGetter(TreeType::leaves)
    ).apply(i, TreeType::new));

    public static Optional<TreeType> getTypeOfLeaf(RegistryAccess registryAccess,Block leaf)
    {
        Optional<Holder.Reference<TreeType>> result = registryAccess.lookupOrThrow(WorldSplitter.TREE_TYPE_REGISTRY_KEY)
            .listElements()
            .filter(ref -> {
                TreeType type = ref.value();
                for (Block block : type.leaves)
                {
                    if (block == leaf)
                    {
                        return true;
                    }
                }
                return false;
            })
            .findFirst();

        if (result.isEmpty())
        {
            return Optional.empty();
        }
        else
        {
            return Optional.of(result.get().value());
        }
    }

    public static List<TreeType> getTypesForLeaf(RegistryAccess registryAccess,Block leaf)
    {
        return registryAccess.lookupOrThrow(WorldSplitter.TREE_TYPE_REGISTRY_KEY)
            .listElements()
            .filter(ref -> {
                TreeType type = ref.value();
                for (Block block : type.leaves)
                {
                    if (block == leaf)
                    {
                        return true;
                    }
                }
                return false;
            })
            .map(ref -> ref.value())
            .toList();
    }

    public boolean hasLeaf(Block leaf)
    {
        return leaves.contains(leaf);
    }

    public boolean hasLog(Block log)
    {
        return logs.contains(log);
    }
}
