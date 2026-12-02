package dev.jacksonitb.astradock;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class RocketDockBlock extends Block implements EntityBlock {
    public RocketDockBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RocketDockBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != AstraDock.ROCKET_DOCK_BE.get()) {
            return null;
        }
        return (level1, pos, state1, blockEntity) -> ((RocketDockBlockEntity) blockEntity).serverTick();
    }

    @Override
    protected boolean isRedstoneConductor(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.fuel").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.redstone").withStyle(ChatFormatting.DARK_GRAY));
    }
}
