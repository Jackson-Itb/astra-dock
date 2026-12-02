package dev.jacksonitb.astradock;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Colors the dock's chat lines. Failures are red, a finished trip is green, warnings are gold.
 */
public final class Messages {
    private Messages() {
    }

    public static Component text(String key, Object... args) {
        return Component.translatable(key, args).withStyle(color(key));
    }

    private static ChatFormatting color(String key) {
        if (key.endsWith("arrived") || key.endsWith("pad_named") || key.endsWith("schedule_saved")) {
            return ChatFormatting.GREEN;
        }
        if (key.endsWith("arrival_hold") || key.endsWith("arrival_unloaded") || key.endsWith("rider")
                || key.endsWith(".countdown") || key.endsWith(".liftoff")) {
            return ChatFormatting.GOLD;
        }
        if (key.endsWith("pad_cleared") || key.endsWith("schedule_cleared") || key.endsWith("climbing")) {
            return ChatFormatting.GRAY;
        }
        if (key.endsWith("cancelled")
                || key.endsWith("no_rocket")
                || key.endsWith("already_launching")
                || key.endsWith("not_enough_fuel")
                || key.endsWith("rocket_lost")
                || key.endsWith("no_next_stop")
                || key.endsWith("dest_missing")
                || key.endsWith("dest_gone")
                || key.endsWith("dest_occupied")
                || key.endsWith("dest_tier")
                || key.endsWith("dest_disabled")
                || key.endsWith("dest_unloaded")
                || key.endsWith("arrival_lost")
                || key.endsWith("arrival_error")
                || key.endsWith("flight_lost")
                || key.endsWith("pad_taken")
                || key.endsWith("pad_missing")
                || key.endsWith("schedule_unknown")) {
            return ChatFormatting.RED;
        }
        return ChatFormatting.AQUA;
    }
}
