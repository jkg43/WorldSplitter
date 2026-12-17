package com.jayy.world_splitter.index;

import com.jayy.world_splitter.WorldSplitter;
import com.jayy.world_splitter.section.SectionManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.Commands.argument;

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
                .then(literal("reset")
                    .then(argument("radius",IntegerArgumentType.integer(0))
                        .executes(context -> {
                            int radius = IntegerArgumentType.getInteger(context, "radius");

                            SectionManager.resetChunks(
                                context.getSource().getLevel(), 
                                BlockPos.containing(context.getSource().getPosition()),
                                radius);

                            return 1;
                        })
                    )
                )
        );
    }
}
