package dev.jacksonitb.astradock.client;

import net.minecraft.client.Minecraft;

public final class LogClient {
    private LogClient() {
    }

    public static void open(String lines) {
        Minecraft.getInstance().setScreen(new LogScreen(lines == null ? "" : lines));
    }
}
