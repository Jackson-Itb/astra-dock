package dev.jacksonitb.astradock.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class ScheduleClient {
    private ScheduleClient() {
    }

    public static void open(BlockPos pos, String stops) {
        Minecraft.getInstance().setScreen(new ScheduleScreen(pos, stops == null ? "" : stops));
    }
}
