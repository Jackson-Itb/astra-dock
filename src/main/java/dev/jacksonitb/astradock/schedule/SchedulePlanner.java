package dev.jacksonitb.astradock.schedule;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import earth.terrarium.adastra.api.planets.Planet;
import earth.terrarium.adastra.api.planets.PlanetApi;
import earth.terrarium.adastra.common.config.AdAstraConfig;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import dev.jacksonitb.astradock.Messages;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class SchedulePlanner {
    private SchedulePlanner() {
    }

    public record Plan(@Nullable String destination, @Nullable String dimension, int x, int y, int z, List<String> stops, int nextCursor, @Nullable Component refusal) {
        public static Plan legacy() {
            return new Plan(null, null, 0, 0, 0, List.of(), 0, null);
        }

        public static Plan go(String destination, String dimension, BlockPos pos, List<String> stops, int nextCursor) {
            return new Plan(destination, dimension, pos.getX(), pos.getY(), pos.getZ(), List.copyOf(stops), nextCursor, null);
        }

        public static Plan refuse(Component refusal) {
            return new Plan(null, null, 0, 0, 0, List.of(), 0, refusal);
        }
    }

    public static List<String> view(ServerLevel level, BlockPos controller) {
        Rocket rocket = RocketFinder.findParkedAt(level, controller, null);
        if (rocket != null) {
            List<String> carried = RocketRoute.read(rocket).stops();
            if (!carried.isEmpty()) {
                return carried;
            }
        }
        return PadSchedules.get(level.getServer()).stops(level, controller);
    }

    public static List<String> cleanStops(List<String> raw) {
        List<String> stops = new ArrayList<>();
        for (String rawStop : raw) {
            if (stops.size() >= PadSchedules.MAX_STOPS) {
                break;
            }
            String name = PadNames.cleanName(rawStop);
            if (name.isEmpty()) {
                continue;
            }
            boolean duplicate = false;
            for (String existing : stops) {
                if (existing.equalsIgnoreCase(name)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                stops.add(name);
            }
        }
        return stops;
    }

    public static @Nullable String unknown(ServerLevel level, List<String> stops) {
        PadNames names = PadNames.get(level.getServer());
        for (String stop : stops) {
            if (names.find(stop) == null) {
                return stop;
            }
        }
        return null;
    }

    public static Plan prepare(ServerLevel level, BlockPos dock, Rocket rocket) {
        BlockPos here = RocketFinder.padUnder(level, rocket);
        String hereName = here == null ? "" : PadNames.get(level.getServer()).nameAt(level, here);
        RocketRoute carried = RocketRoute.read(rocket);
        RocketRoute route = carried.stops().isEmpty() && here != null
                ? RocketRoute.of(PadSchedules.get(level.getServer()).stops(level, here))
                : carried;
        if (route.stops().isEmpty()) {
            RocketRoute.clear(rocket);
            return Plan.legacy();
        }
        RocketRoute.Choice choice = route.choose(hereName);
        if (choice == null) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.no_next_stop"));
        }
        PadNames.Located located = PadNames.get(level.getServer()).find(choice.name());
        if (located == null) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.dest_missing", choice.name()));
        }
        ServerLevel destination = level.getServer().getLevel(located.dimension());
        if (destination == null) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.dest_unloaded", choice.name()));
        }
        if (!PadNames.stillPad(destination, located.pos())) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.dest_gone", choice.name()));
        }
        if (RocketFinder.findParkedAt(destination, located.pos(), rocket.getUUID()) != null) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.dest_occupied", choice.name()));
        }
        Planet planet = PlanetApi.API.getPlanet(located.dimension());
        if (planet != null && rocket.tier() < planet.tier()) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.dest_tier", rocket.tier(), choice.name(), planet.tier()));
        }
        if (isDisabled(located.dimension().location().toString())) {
            return Plan.refuse(refuse(level, dock, rocket, "message.astra_dock.dest_disabled", choice.name()));
        }
        route.assign(choice.name(), choice.nextCursor());
        route.write(rocket);
        return Plan.go(choice.name(), dimensionName(located.dimension()), located.pos(), route.stops(), route.followingCursor());
    }

    private static String dimensionName(ResourceKey<Level> dimension) {
        return dimension.location().toString();
    }

    private static boolean isDisabled(String dimension) {
        String disabled = AdAstraConfig.disabledPlanets;
        if (disabled == null || disabled.isBlank()) {
            return false;
        }
        for (String piece : disabled.split(",")) {
            if (piece.trim().toLowerCase(Locale.ROOT).equals(dimension.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static Component refuse(ServerLevel level, BlockPos dock, Rocket rocket, String key, Object... extra) {
        Object[] args = new Object[extra.length + 1];
        args[0] = PadLabels.of(level, dock, rocket);
        System.arraycopy(extra, 0, args, 1, extra.length);
        return Messages.text(key, args);
    }
}
