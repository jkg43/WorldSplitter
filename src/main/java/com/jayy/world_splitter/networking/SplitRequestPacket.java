package com.jayy.world_splitter.networking;

import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.split.Split;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// in addition to the normal bitmask, bit 0 indicates if the split should be removed
public record SplitRequestPacket(long pos, byte bitmask) implements CustomPacketPayload
{
    public static final Type<SplitRequestPacket> TYPE
        = new Type<>(ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID,"split_request"));

    public static final StreamCodec<ByteBuf, SplitRequestPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, SplitRequestPacket::pos,
        ByteBufCodecs.BYTE, SplitRequestPacket::bitmask,
        SplitRequestPacket::new
    );

    public static SplitRequestPacket from(Split split, boolean remove)
    {
        if (remove)
        {
            return new SplitRequestPacket(split.pos(),(byte)(split.bitmask() | 1));
        }
        else
        {
            return new SplitRequestPacket(split.pos(),split.bitmask());
        }
    }

    @Override
    public Type<? extends  CustomPacketPayload> type()
    {
        return TYPE;
    }

    public boolean isRemovalMarked()
    {
        return (bitmask & 1) != 0;
    }

}
