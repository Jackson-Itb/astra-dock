package dev.jacksonitb.astradock.network;

import java.util.ArrayList;
import java.util.List;

import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
import dev.jacksonitb.astradock.schedule.PadSchedules;
import dev.jacksonitb.astradock.schedule.RocketRoute;
import dev.jacksonitb.astradock.schedule.SchedulePlanner;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SetSchedulePayload(BlockPos pos, String stops) implements CustomPacketPayload {
    public static final Type<SetSchedulePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AstraDock.MOD_ID, "set_pad_schedule"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetSchedulePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetSchedulePayload::pos,
            ByteBufCodecs.stringUtf8(1024), SetSchedulePayload::stops,
            SetSchedulePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetSchedulePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            BlockPos clicked = payload.pos();
            if (clicked.distSqr(player.blockPosition()) > 64) {
                return;
            }
            BlockPos controller = RocketFinder.controllerOf(level.getBlockState(clicked), clicked);
            if (controller == null || !PadNames.stillPad(level, controller)) {
                player.sendSystemMessage(Component.translatable("message.astra_dock.pad_missing"));
                return;
            }
            List<String> raw = new ArrayList<>();
            for (String line : payload.stops().split("\\R")) {
                raw.add(line);
            }
            List<String> stops = SchedulePlanner.cleanStops(raw);
            String unknown = SchedulePlanner.unknown(level, stops);
            if (unknown != null) {
                player.sendSystemMessage(Component.translatable("message.astra_dock.schedule_unknown", unknown));
                return;
            }
            PadSchedules.get(level.getServer()).set(level, controller, stops);
            Rocket rocket = RocketFinder.findParkedAt(level, controller, null);
            if (rocket != null) {
                if (stops.isEmpty()) {
                    RocketRoute.clear(rocket);
                } else {
                    RocketRoute.of(stops).write(rocket);
                }
            }
            if (stops.isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.astra_dock.schedule_cleared"));
            } else {
                player.sendSystemMessage(Component.translatable("message.astra_dock.schedule_saved", String.join(" → ", stops)));
            }
        });
    }
}
