package dev.jacksonitb.astradock;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public class RocketDockBlock extends Block {
    public RocketDockBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.fuel").withStyle(ChatFormatting.DARK_GRAY));
    }
}
