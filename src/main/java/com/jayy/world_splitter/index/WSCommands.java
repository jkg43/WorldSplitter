package com.jayy.world_splitter.index;

import com.jayy.world_splitter.WorldSplitter;
import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.literal;

import org.apache.commons.lang3.mutable.MutableBoolean;

@EventBusSubscriber (modid = WorldSplitter.MOD_ID)
public class WSCommands
{

    public static MutableBoolean enabled = new MutableBoolean(true);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event)
    {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(
            literal("worldsplitter")
                .requires(source -> source.hasPermission(2))
                .then(literal("enable")
                    .executes(context -> {
                        enabled.setTrue();
                        context.getSource().sendSuccess(() -> Component.literal("Enabled disconnects"), true);
                        return 1;
                    })
                )
                .then(literal("disable")
                    .executes(context -> {
                        enabled.setFalse();
                        context.getSource().sendSuccess(() -> Component.literal("Disabled disconnects"), true);
                        return 1;
                    })
                )
        );
    }
}
