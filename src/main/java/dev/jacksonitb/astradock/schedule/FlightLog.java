package dev.jacksonitb.astradock.schedule;

import java.util.ArrayList;
import java.util.List;

import dev.jacksonitb.astradock.AstraDock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Recent trips, kept on the dock instead of in everyone's chat.
 */
public final class FlightLog extends SavedData {
    private static final String ID = "astra_dock_log";
    private static final int MAX = 60;
    private static final double HEAR = 48.0 * 48.0;
    private final List<Entry> entries = new ArrayList<>();

    public FlightLog() {
    }

    public static FlightLog get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(ServerLevel.OVERWORLD);
        return overworld.getDataStorage().computeIfAbsent(new Factory<>(FlightLog::new, FlightLog::load), ID);
    }

    public static void post(ServerLevel level, BlockPos at, String origin, String destination, Component message, boolean actionBar) {
        AstraDock.LOGGER.info("{}", message.getString());
        get(level.getServer()).add(origin, destination, message);
        if (!actionBar || at == null) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) <= HEAR) {
                player.displayClientMessage(message, true);
            }
        }
    }

    public void add(String origin, String destination, Component message) {
        entries.add(new Entry(origin == null ? "" : origin, destination == null ? "" : destination, colorOf(message), message.getString()));
        while (entries.size() > MAX) {
            entries.remove(0);
        }
        setDirty();
    }

    public String export(String pad) {
        StringBuilder body = new StringBuilder();
        int shown = 0;
        for (int i = entries.size() - 1; i >= 0 && shown < 24; i--) {
            Entry entry = entries.get(i);
            if (pad != null && !pad.isEmpty() && !pad.equals(entry.origin) && !pad.equals(entry.destination)) {
                continue;
            }
            if (shown > 0) {
                body.append('\n');
            }
            body.append(entry.color).append('\t').append(entry.text);
            shown++;
        }
        return body.toString();
    }

    private static String colorOf(Component message) {
        TextColor color = message.getStyle().getColor();
        if (color == null) {
            return ChatFormatting.WHITE.getName();
        }
        for (ChatFormatting formatting : ChatFormatting.values()) {
            if (formatting.isColor() && formatting.getColor() != null && formatting.getColor() == color.getValue()) {
                return formatting.getName();
            }
        }
        return ChatFormatting.WHITE.getName();
    }

    public static FlightLog load(CompoundTag tag, HolderLookup.Provider registries) {
        FlightLog log = new FlightLog();
        ListTag list = tag.getList("Lines", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            String text = row.getString("Text");
            if (text.isEmpty()) {
                continue;
            }
            log.entries.add(new Entry(row.getString("Origin"), row.getString("Destination"), row.getString("Color"), text));
        }
        return log;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : entries) {
            CompoundTag row = new CompoundTag();
            row.putString("Origin", entry.origin);
            row.putString("Destination", entry.destination);
            row.putString("Color", entry.color);
            row.putString("Text", entry.text);
            list.add(row);
        }
        tag.put("Lines", list);
        return tag;
    }

    private record Entry(String origin, String destination, String color, String text) {
    }
}
