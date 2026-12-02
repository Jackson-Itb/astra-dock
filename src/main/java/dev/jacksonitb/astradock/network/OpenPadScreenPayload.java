package dev.jacksonitb.astradock.network;

import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.client.PadNameClient;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenPadScreenPayload(BlockPos pos, String name) implements CustomPacketPayload {
    public static final Type<OpenPadScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AstraDock.MOD_ID, "open_pad_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenPadScreenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenPadScreenPayload::pos,
            ByteBufCodecs.STRING_UTF8, OpenPadScreenPayload::name,
            OpenPadScreenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenPadScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> PadNameClient.open(payload.pos(), payload.name()));
    }
}
