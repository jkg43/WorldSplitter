package com.jayy.world_splitter.index;

import java.util.function.Supplier;

import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.section.ChunkData;
import com.jayy.world_splitter.section.SectionData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class WSAttachments
{
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(
        NeoForgeRegistries.ATTACHMENT_TYPES, WorldSplitter.MOD_ID);

    public static final Supplier<AttachmentType<Long2ByteOpenHashMap>> SPLIT_MAP_ATTACHMENT =
        ATTACHMENT_TYPES.register("split_map",() -> AttachmentType.builder(() -> new Long2ByteOpenHashMap())
            .serialize(Codec.unboundedMap(Codec.STRING.comapFlatMap(
                str -> {
                    try
                    {
                        return DataResult.success(Long.parseLong(str));
                    }
                    catch (NumberFormatException e)
                    {
                        return DataResult.error(() -> "Invalid split map key: " + str);
                    }
                },
                val -> Long.toString(val)
            ),Codec.BYTE).xmap(
                Long2ByteOpenHashMap::new,
                m -> m
            ))
            .build()
        );

    public static final Supplier<AttachmentType<ChunkData>> CHUNK_SECTION_DATA =
        ATTACHMENT_TYPES.register("chunk_section_data", () -> AttachmentType.builder(
            () -> new ChunkData((SectionData[]) null))
            .serialize(ChunkData.CODEC)
            .build()
        );

}
