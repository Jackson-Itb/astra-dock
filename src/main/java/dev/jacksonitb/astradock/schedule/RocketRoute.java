package dev.jacksonitb.astradock.schedule;

import java.util.ArrayList;
import java.util.List;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * The route rides on the rocket, so the next launch continues after a landing.
 */
public final class RocketRoute {
    private final List<String> stops;
    private int cursor;
    private String pending;
    private int nextCursor;
    private boolean holding;

    private RocketRoute(List<String> stops, int cursor, String pending, int nextCursor, boolean holding) {
        this.stops = stops;
        this.cursor = cursor;
        this.pending = pending == null ? "" : pending;
        this.nextCursor = nextCursor;
        this.holding = holding;
    }

    public static RocketRoute empty() {
        return new RocketRoute(new ArrayList<>(), 0, "", 0, false);
    }

    public static RocketRoute of(List<String> stops) {
        return new RocketRoute(new ArrayList<>(stops), 0, "", 0, false);
    }

    public static RocketRoute read(Rocket rocket) {
        CompoundTag data = rocket.getPersistentData();
        ListTag list = data.getList("astra_dock_stops", Tag.TAG_STRING);
        List<String> stops = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            String stop = list.getString(i);
            if (!stop.isEmpty()) {
                stops.add(stop);
            }
        }
        return new RocketRoute(stops, data.getInt("astra_dock_cursor"), data.getString("astra_dock_pending"), data.getInt("astra_dock_next"), data.getBoolean("astra_dock_hold"));
    }

    public static void clear(Rocket rocket) {
        empty().write(rocket);
    }

    public static RocketRoute resume(List<String> stops, int cursor) {
        return new RocketRoute(new ArrayList<>(stops), cursor, "", 0, false);
    }

    public List<String> stops() {
        return stops;
    }

    public String pending() {
        return pending;
    }

    public int followingCursor() {
        return nextCursor;
    }

    public boolean holding() {
        return holding;
    }

    public void markHolding() {
        holding = true;
    }

    public void clearPending() {
        pending = "";
        nextCursor = 0;
        holding = false;
    }

    public void assign(String destination, int followingCursor) {
        pending = destination;
        nextCursor = followingCursor;
        holding = false;
    }

    public void commitArrival() {
        cursor = nextCursor;
        pending = "";
        nextCursor = 0;
        holding = false;
    }

    public Choice choose(String here) {
        if (stops.isEmpty()) {
            return null;
        }
        int start = Math.floorMod(cursor, stops.size());
        for (int i = 0; i < stops.size(); i++) {
            int index = (start + i) % stops.size();
            String stop = stops.get(index);
            if (here != null && !here.isEmpty() && stop.equalsIgnoreCase(here)) {
                continue;
            }
            return new Choice(stop, (index + 1) % stops.size());
        }
        return null;
    }

    public void write(Rocket rocket) {
        CompoundTag data = rocket.getPersistentData();
        if (stops.isEmpty()) {
            data.remove("astra_dock_stops");
            data.remove("astra_dock_cursor");
            data.remove("astra_dock_pending");
            data.remove("astra_dock_next");
            data.remove("astra_dock_hold");
            return;
        }
        ListTag list = new ListTag();
        for (String stop : stops) {
            list.add(StringTag.valueOf(stop));
        }
        data.put("astra_dock_stops", list);
        data.putInt("astra_dock_cursor", cursor);
        data.putString("astra_dock_pending", pending);
        data.putInt("astra_dock_next", nextCursor);
        data.putBoolean("astra_dock_hold", holding);
    }

    public record Choice(String name, int nextCursor) {
    }
}
