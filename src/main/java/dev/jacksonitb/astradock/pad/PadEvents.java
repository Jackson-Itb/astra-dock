package dev.jacksonitb.astradock.pad;

import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.network.OpenPadScreenPayload;
import dev.jacksonitb.astradock.network.OpenSchedulePayload;
import dev.jacksonitb.astradock.schedule.PadSchedules;
import dev.jacksonitb.astradock.schedule.SchedulePlanner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
public final class PadEvents {
    private PadEvents() {
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos clicked = event.getPos();
        BlockState state = level.getBlockState(clicked);
        BlockPos controller = RocketFinder.controllerOf(state, clicked);
        if (controller == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (player.isShiftKeyDown()) {
            String stops = String.join("\n", SchedulePlanner.view(level, controller));
            PacketDistributor.sendToPlayer(player, new OpenSchedulePayload(clicked, stops));
            return;
        }
        String name = PadNames.get(level.getServer()).nameAt(level, controller);
        PacketDistributor.sendToPlayer(player, new OpenPadScreenPayload(clicked, name));
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos controller = RocketFinder.controllerOf(event.getState(), event.getPos());
        if (controller == null) {
            return;
        }
        PadNames.get(level.getServer()).forget(level, controller);
        PadSchedules.get(level.getServer()).forget(level, controller);
    }
}
