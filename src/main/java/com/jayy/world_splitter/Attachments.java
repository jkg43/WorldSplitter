package com.jayy.world_splitter;

import java.util.function.Supplier;

import com.jayy.world_splitter.section.ChunkData;
import com.jayy.world_splitter.section.SectionData;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class Attachments
{
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(
        NeoForgeRegistries.ATTACHMENT_TYPES, WorldSplitter.MOD_ID);


    public static final Supplier<AttachmentType<ChunkData>> CHUNK_SECTION_DATA =
        ATTACHMENT_TYPES.register("chunk_section_data", () -> AttachmentType.builder(
            () -> new ChunkData((SectionData[]) null))
            .serialize(ChunkData.CODEC)
            .build()
        );

}
