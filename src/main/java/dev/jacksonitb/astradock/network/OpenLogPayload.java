package dev.jacksonitb.astradock.network;

import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.client.LogClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenLogPayload(String lines) implements CustomPacketPayload {
    public static final Type<OpenLogPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AstraDock.MOD_ID, "open_dock_log"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenLogPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(8192), OpenLogPayload::lines,
            OpenLogPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenLogPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> LogClient.open(payload.lines()));
    }
}
