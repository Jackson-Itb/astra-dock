package dev.jacksonitb.astradock.network;

import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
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

public record SetPadNamePayload(BlockPos pos, String name) implements CustomPacketPayload {
    public static final Type<SetPadNamePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AstraDock.MOD_ID, "set_pad_name"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetPadNamePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetPadNamePayload::pos,
            ByteBufCodecs.stringUtf8(256), SetPadNamePayload::name,
            SetPadNamePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetPadNamePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.level() instanceof ServerLevel level)) {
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
            player.sendSystemMessage(PadNames.get(level.getServer()).rename(level, controller, payload.name()));
        });
    }
}
