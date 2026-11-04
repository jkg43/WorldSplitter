package com.jayy.world_splitter.networking;

import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.client.ClientPayloadHandler;
import com.jayy.world_splitter.server.ServerPayloadHandler;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = WorldSplitter.MOD_ID)
public class NetworkingEvents
{
    @SubscribeEvent
    public static void registerNetworking(final RegisterPayloadHandlersEvent event)
    {
        final PayloadRegistrar registrar = event.registrar("0.1.1");

        registrar.playToServer(
            SplitRequestPacket.TYPE,
            SplitRequestPacket.STREAM_CODEC,
            ServerPayloadHandler::handleSplitRequest
        );

        registrar.playToClient(
            SplitSyncPacket.TYPE,
            SplitSyncPacket.STREAM_CODEC,
            (data, context) -> {
                if (context.flow().getReceptionSide().isClient())
                {
                    ClientPayloadHandler.handleSplitSync(data, context);
                }
            }
        );


    }
}