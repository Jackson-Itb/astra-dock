package dev.jacksonitb.astradock.schedule;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.jacksonitb.astradock.pad.PadNames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class PadSchedules extends SavedData {
    public static final int MAX_STOPS = 8;
    private static final String ID = "astra_dock_pad_schedules";
    private final Map<String, List<String>> schedules = new HashMap<>();

    public PadSchedules() {
    }

    public static PadSchedules get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(ServerLevel.OVERWORLD);
        return overworld.getDataStorage().computeIfAbsent(new Factory<>(PadSchedules::new, PadSchedules::load), ID);
    }

    public List<String> stops(ServerLevel level, BlockPos controller) {
        List<String> stops = schedules.get(PadNames.key(level, controller));
        return stops == null ? List.of() : List.copyOf(stops);
    }

    public void set(ServerLevel level, BlockPos controller, List<String> stops) {
        String key = PadNames.key(level, controller);
        if (stops == null || stops.isEmpty()) {
            if (schedules.remove(key) != null) {
                setDirty();
            }
            return;
        }
        schedules.put(key, new ArrayList<>(stops));
        setDirty();
    }

    public void forget(ServerLevel level, BlockPos controller) {
        if (schedules.remove(PadNames.key(level, controller)) != null) {
            setDirty();
        }
    }

    public static PadSchedules load(CompoundTag tag, HolderLookup.Provider registries) {
        PadSchedules schedules = new PadSchedules();
        ListTag list = tag.getList("Schedules", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            String key = row.getString("Key");
            if (key.isEmpty()) {
                continue;
            }
            List<String> stops = new ArrayList<>();
            ListTag names = row.getList("Stops", Tag.TAG_STRING);
            for (int n = 0; n < names.size() && stops.size() < MAX_STOPS; n++) {
                String stop = names.getString(n);
                if (!stop.isEmpty()) {
                    stops.add(stop);
                }
            }
            if (!stops.isEmpty()) {
                schedules.schedules.put(key, stops);
            }
        }
        return schedules;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<String, List<String>> entry : schedules.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("Key", entry.getKey());
            ListTag names = new ListTag();
            for (String stop : entry.getValue()) {
                names.add(StringTag.valueOf(stop));
            }
            row.put("Stops", names);
            list.add(row);
        }
        tag.put("Schedules", list);
        return tag;
    }
}
