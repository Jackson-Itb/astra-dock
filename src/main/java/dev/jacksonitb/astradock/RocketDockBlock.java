package dev.jacksonitb.astradock;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.network.OpenLogPayload;
import dev.jacksonitb.astradock.pad.PadNames;
import dev.jacksonitb.astradock.schedule.FlightLog;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pad = RocketFinder.findPadNear(server, pos);
        String name = pad == null ? "" : PadNames.get(server.getServer()).nameAt(server, pad);
        PacketDistributor.sendToPlayer(serverPlayer, new OpenLogPayload(FlightLog.get(server.getServer()).export(name)));
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.fuel").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.redstone").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.schedule").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("block.astra_dock.rocket_dock.tooltip.log").withStyle(ChatFormatting.DARK_GRAY));
    }
}
