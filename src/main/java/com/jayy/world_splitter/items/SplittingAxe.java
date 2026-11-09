package com.jayy.world_splitter.items;

import com.jayy.world_splitter.client.SplitHighlightRenderer;
import com.jayy.world_splitter.networking.SplitRequestPacket;
import com.jayy.world_splitter.split.Split;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

public class SplittingAxe extends Item
{
    public SplittingAxe(Properties pProperties)
    {
        super(pProperties);
    }

    @Override
    public boolean canAttackBlock(BlockState p_41441_, Level p_41442_, BlockPos p_41443_, Player p_41444_)
    {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand)
    {
        ItemStack itemstack = player.getItemInHand(usedHand);

        if (player instanceof LocalPlayer localPlayer)
        {
            if (SplitHighlightRenderer.splitHovered() && SplitHighlightRenderer.existingSplitHighlighted(localPlayer.level()))
            {
                Split split = Split.from(SplitHighlightRenderer.splitPos(),SplitHighlightRenderer.splitDirection());
                PacketDistributor.sendToServer(SplitRequestPacket.from(split,true));             

                return InteractionResultHolder.success(itemstack);
            }

        }

        return InteractionResultHolder.pass(itemstack);
    }


}
