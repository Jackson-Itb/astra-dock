package dev.jacksonitb.astradock.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class PadNameClient {
    private PadNameClient() {
    }

    public static void open(BlockPos pos, String name) {
        Minecraft.getInstance().setScreen(new PadNameScreen(pos, name == null ? "" : name));
    }
}
