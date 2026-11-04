package com.jayy.world_splitter.networking;

import com.jayy.world_splitter.WorldSplitter;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

// in addition to the normal bitmask, bit 0 indicates if the split should be removed
// keep track of dimension to prevent ghost splits if a split is added while a player
//   is moving through a portal
public record SplitSyncPacket(long pos, byte bitmask, ResourceKey<Level> dimension) implements CustomPacketPayload
{
    public static final Type<SplitSyncPacket> TYPE
        = new Type<>(ResourceLocation.fromNamespaceAndPath(WorldSplitter.MOD_ID,"split_sync"));

    public static final StreamCodec<ByteBuf, SplitSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, SplitSyncPacket::pos,
        ByteBufCodecs.BYTE, SplitSyncPacket::bitmask,
        ResourceKey.streamCodec(Registries.DIMENSION), SplitSyncPacket::dimension,
        SplitSyncPacket::new
    );

    @Override
    public Type<? extends  CustomPacketPayload> type()
    {
        return TYPE;
    }

    public boolean isRemovalMarked()
    {
        return (bitmask & 1) != 0;
    }

    public static SplitSyncPacket markRemoval(SplitSyncPacket oldPacket)
    {
        byte newBitmask = (byte)(oldPacket.bitmask() | 1);
        return new SplitSyncPacket(oldPacket.pos(),newBitmask,oldPacket.dimension);
    }
}
