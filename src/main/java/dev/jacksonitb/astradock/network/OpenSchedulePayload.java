package dev.jacksonitb.astradock.network;

import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.client.ScheduleClient;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenSchedulePayload(BlockPos pos, String stops) implements CustomPacketPayload {
    public static final Type<OpenSchedulePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AstraDock.MOD_ID, "open_pad_schedule"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenSchedulePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenSchedulePayload::pos,
            ByteBufCodecs.stringUtf8(1024), OpenSchedulePayload::stops,
            OpenSchedulePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenSchedulePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ScheduleClient.open(payload.pos(), payload.stops()));
    }
}
