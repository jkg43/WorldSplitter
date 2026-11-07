package com.jayy.world_splitter.items;

import com.jayy.world_splitter.Config;
import com.jayy.world_splitter.client.SplitHighlightRenderer;
import com.jayy.world_splitter.networking.SplitRequestPacket;
import com.jayy.world_splitter.split.Split;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public class SplittingAxe extends Item
{
    public SplittingAxe(Properties pProperties)
    {
        super(pProperties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand)
    {
        ItemStack itemstack = player.getItemInHand(usedHand);

        if (player instanceof LocalPlayer localPlayer)
        {
            if (Config.BROADCAST_DEBUG_MESSAGES.getAsBoolean())
            {
                localPlayer.displayClientMessage(Component.literal(
                    String.format("[Client] Splitting: %b", SplitHighlightRenderer.splitHovered())),false);
            }

            if (SplitHighlightRenderer.splitHovered())
            {
                Split split = Split.from(SplitHighlightRenderer.splitPos(),
                    SplitHighlightRenderer.splitDirection());

                if (player.isShiftKeyDown())
                {
                    if (SplitHighlightRenderer.existingSplitHighlighted(localPlayer.level()))
                    {
                        PacketDistributor.sendToServer(SplitRequestPacket.from(split,true));
                    }
                }
                else
                {
                    PacketDistributor.sendToServer(SplitRequestPacket.from(split,false));
                }
                return InteractionResultHolder.success(itemstack);
            }

        }

        return InteractionResultHolder.pass(itemstack);
    }


}
