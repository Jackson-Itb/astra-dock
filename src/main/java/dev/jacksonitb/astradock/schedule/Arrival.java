package dev.jacksonitb.astradock.schedule;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import earth.terrarium.adastra.common.config.AdAstraConfig;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.common_storage_lib.resources.fluid.FluidResource;
import earth.terrarium.common_storage_lib.storage.base.CommonStorage;
import earth.terrarium.common_storage_lib.storage.base.UpdateManager;
import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.Messages;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Catches an unmanned rocket below atmosphere height and sets it down on the next pad.
 * Ad Astra deletes the rocket in the same tick its move crosses that height, so waiting
 * until the line is already too late. Entity tick events do not fire for a rocket.
 * A rider still gets Ad Astra's planet screen. No schedule still explodes.
 */
public final class Arrival {
    private static final int GIVE_UP_TICKS = 200;
    private static final int TICKET_RADIUS = 2;
    private static final int RELEASE_DELAY = 200;
    private static final Map<UUID, Set<Held>> HELD = new HashMap<>();
    private static final List<Later> LATER = new ArrayList<>();

    private Arrival() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Pre event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        releaseDue(server, now);
        Flights flights = Flights.get(server);
        if (flights.isEmpty()) {
            return;
        }
        for (UUID id : flights.ids()) {
            Flights.Flight flight = flights.get(id);
            if (flight == null) {
                continue;
            }
            try {
                step(server, flights, flight, now);
            } catch (RuntimeException exception) {
                AstraDock.LOGGER.error("Astra Dock failed while flying {} toward {}", flight.origin(), flight.destination(), exception);
                holdAfterError(server, flights, flight);
            }
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppingEvent event) {
        HELD.clear();
        LATER.clear();
    }

    private static void step(MinecraftServer server, Flights flights, Flights.Flight flight, int now) {
        ServerLevel level = level(server, flight.dimension());
        if (level != null) {
            keepLoaded(flight.id(), level, flight.x(), flight.z());
        }
        Entity entity = level == null ? null : level.getEntity(flight.id());
        if (!(entity instanceof Rocket rocket) || rocket.isRemoved()) {
            if (flight.bumpMissing() >= GIVE_UP_TICKS) {
                note(server, level, flight.x(), flight.y(), flight.z(), flight.origin(), flight.destination(), false,
                        "message.astra_dock.flight_lost", flight.origin(), flight.destination());
                forget(server, flights, flight);
            }
            return;
        }
        flight.seen();
        boolean report = flight.claimClimb(now);
        remember(flights, flight, rocket, report);
        keepLoaded(flight.id(), (ServerLevel) rocket.level(), rocket.getBlockX(), rocket.getBlockZ());

        if (!rocket.hasLaunched()) {
            return;
        }
        if (rocket.getControllingPassenger() instanceof ServerPlayer) {
            if (rocket.getY() >= AdAstraConfig.atmosphereLeave - 2.0 && flight.claimRider()) {
                note(server, (ServerLevel) rocket.level(), rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ(),
                        flight.origin(), flight.destination(), true, "message.astra_dock.rider", flight.origin());
                forget(server, flights, flight);
            }
            return;
        }
        keepDestinationLoaded(server, flight);
        // The move that crosses atmosphere, and the deletion, happen inside one entity tick.
        // This runs before that tick, so the rocket has to be taken while it is still short of the line.
        if (rocket.getY() < AdAstraConfig.atmosphereLeave - 40.0) {
            return;
        }
        if (!deliver(server, flights, flight, level, rocket)) {
            yank(rocket);
            remember(flights, flight, rocket, true);
        }
    }

    private static boolean deliver(MinecraftServer server, Flights flights, Flights.Flight flight, ServerLevel from, Rocket rocket) {
        PadNames.Located located = PadNames.get(server).find(flight.destination());
        if (located == null) {
            note(server, from, rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ(), flight.origin(), flight.destination(), true,
                    "message.astra_dock.arrival_lost", flight.origin(), flight.destination());
            forget(server, flights, flight);
            return true;
        }
        ServerLevel destination = server.getLevel(located.dimension());
        if (destination == null) {
            if (flight.claimHold()) {
                note(server, from, rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ(), flight.origin(), located.name(), true,
                        "message.astra_dock.arrival_unloaded", flight.origin(), located.name());
            }
            return false;
        }
        keepLoaded(flight.id(), destination, located.pos().getX(), located.pos().getZ());
        if (!PadNames.stillPad(destination, located.pos())) {
            note(server, from, rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ(), flight.origin(), located.name(), true,
                    "message.astra_dock.arrival_lost", flight.origin(), located.name());
            forget(server, flights, flight);
            return true;
        }
        if (RocketFinder.findParkedAt(destination, located.pos(), rocket.getUUID()) != null) {
            if (flight.claimHold()) {
                note(server, from, rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ(), flight.origin(), located.name(), true,
                        "message.astra_dock.arrival_hold", flight.origin(), located.name());
            }
            return false;
        }
        if (flight.claimPlace()) {
            note(server, destination, located.pos().getX(), located.pos().getY(), located.pos().getZ(), flight.origin(), located.name(), false,
                    "message.astra_dock.placing", flight.origin(), located.name());
        }
        Snapshot snapshot = Snapshot.take(rocket);
        Vec3 at = new Vec3(located.pos().getX() + 0.5, located.pos().getY() + 0.125, located.pos().getZ() + 0.5);
        Rocket arrived = move(from, destination, rocket, at);
        if (arrived == null) {
            if (flight.claimError()) {
                note(server, from, rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ(), flight.origin(), located.name(), true,
                        "message.astra_dock.arrival_error", flight.origin(), located.name());
            }
            return false;
        }
        park(arrived);
        snapshot.restoreIfMissing(arrived);
        applyKeptFuel(arrived, flight);
        RocketRoute parked = RocketRoute.resume(flight.stops(), flight.nextCursor());
        parked.write(arrived);
        RocketRoute.Choice upcoming = parked.choose(located.name());
        Object next = upcoming == null ? Component.translatable("message.astra_dock.no_further_stop").getString() : upcoming.name();
        forgetAfterLanding(server, flights, flight, destination, located.pos());
        note(server, destination, located.pos().getX(), located.pos().getY(), located.pos().getZ(), flight.origin(), located.name(), true,
                "message.astra_dock.arrived", flight.origin(), located.name(), next);
        return true;
    }

    private static void holdAfterError(MinecraftServer server, Flights flights, Flights.Flight flight) {
        ServerLevel level = level(server, flight.dimension());
        Entity entity = level == null ? null : level.getEntity(flight.id());
        if (entity instanceof Rocket rocket && !rocket.isRemoved() && rocket.hasLaunched() && !(rocket.getControllingPassenger() instanceof ServerPlayer)) {
            yank(rocket);
            remember(flights, flight, rocket, true);
        }
        if (flight.claimError()) {
            note(server, level, flight.x(), flight.y(), flight.z(), flight.origin(), flight.destination(), true,
                    "message.astra_dock.arrival_error", flight.origin(), flight.destination());
        }
    }

    private static void keepDestinationLoaded(MinecraftServer server, Flights.Flight flight) {
        PadNames.Located located = PadNames.get(server).find(flight.destination());
        if (located == null) {
            return;
        }
        ServerLevel destination = server.getLevel(located.dimension());
        if (destination == null) {
            return;
        }
        keepLoaded(flight.id(), destination, located.pos().getX(), located.pos().getZ());
    }

    private static void keepLoaded(UUID id, ServerLevel level, int x, int z) {
        ChunkPos chunk = new ChunkPos(x >> 4, z >> 4);
        level.getChunk(chunk.x, chunk.z);
        level.getChunkSource().addRegionTicket(TicketType.FORCED, chunk, TICKET_RADIUS, chunk);
        HELD.computeIfAbsent(id, ignored -> new HashSet<>()).add(new Held(level.dimension().location().toString(), chunk.x, chunk.z));
    }

    private static void forget(MinecraftServer server, Flights flights, Flights.Flight flight) {
        releaseNow(server, flight.id());
        flights.forget(flight.id());
    }

    private static void forgetAfterLanding(MinecraftServer server, Flights flights, Flights.Flight flight, ServerLevel destination, BlockPos pos) {
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        String dimension = destination.dimension().location().toString();
        Set<Held> held = HELD.remove(flight.id());
        if (held != null) {
            boolean kept = false;
            for (Held ticket : held) {
                if (!kept && ticket.dimension.equals(dimension) && ticket.x == chunkX && ticket.z == chunkZ) {
                    LATER.add(new Later(dimension, chunkX, chunkZ, server.getTickCount() + RELEASE_DELAY));
                    kept = true;
                    continue;
                }
                dropTicket(server, ticket);
            }
        }
        flights.forget(flight.id());
    }

    private static void releaseNow(MinecraftServer server, UUID id) {
        Set<Held> held = HELD.remove(id);
        if (held == null) {
            return;
        }
        for (Held ticket : held) {
            dropTicket(server, ticket);
        }
    }

    private static void releaseDue(MinecraftServer server, int now) {
        Iterator<Later> tickets = LATER.iterator();
        while (tickets.hasNext()) {
            Later later = tickets.next();
            if (later.tick > now) {
                continue;
            }
            dropTicket(server, new Held(later.dimension, later.x, later.z));
            tickets.remove();
        }
    }

    private static void dropTicket(MinecraftServer server, Held ticket) {
        for (Set<Held> other : HELD.values()) {
            if (other.contains(ticket)) {
                return;
            }
        }
        ServerLevel level = level(server, ticket.dimension);
        if (level == null) {
            return;
        }
        ChunkPos chunk = new ChunkPos(ticket.x, ticket.z);
        level.getChunkSource().removeRegionTicket(TicketType.FORCED, chunk, TICKET_RADIUS, chunk);
    }

    private static void remember(Flights flights, Flights.Flight flight, Rocket rocket, boolean dirty) {
        flights.moved(flight, rocket.level().dimension().location().toString(), rocket.getBlockX(), rocket.getBlockY(), rocket.getBlockZ());
        if (dirty) {
            flights.dirty();
        }
    }

    private static ServerLevel level(MinecraftServer server, String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        if (parsed == null) {
            return null;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, parsed);
        return server.getLevel(key);
    }

    private static void yank(Rocket rocket) {
        double hold = Math.max(rocket.level().getMinBuildHeight() + 2.0, AdAstraConfig.atmosphereLeave - 48.0);
        rocket.moveTo(rocket.getX(), hold, rocket.getZ(), rocket.getYRot(), 0.0F);
        rocket.setDeltaMovement(Vec3.ZERO);
        rocket.resetFallDistance();
        rocket.fallDistance = 0.0F;
        rocket.hurtMarked = true;
        resetFlight(rocket);
    }

    private static Rocket move(ServerLevel from, ServerLevel destination, Rocket rocket, Vec3 at) {
        if (destination == from) {
            rocket.moveTo(at.x, at.y, at.z, rocket.getYRot(), 0.0F);
            rocket.setDeltaMovement(Vec3.ZERO);
            rocket.hurtMarked = true;
            return rocket;
        }
        Entity created = rocket.getType().create(destination);
        if (!(created instanceof Rocket fresh)) {
            return null;
        }
        fresh.moveTo(at.x, at.y, at.z, rocket.getYRot(), 0.0F);
        if (!destination.addFreshEntity(fresh)) {
            fresh.discard();
            return null;
        }
        rocket.discard();
        return fresh;
    }

    private static void park(Rocket rocket) {
        rocket.getEntityData().set(Rocket.HAS_LAUNCHED, false);
        rocket.getEntityData().set(Rocket.IS_LAUNCHING, false);
        rocket.getEntityData().set(Rocket.LAUNCH_TICKS, -1);
        rocket.setDeltaMovement(Vec3.ZERO);
        rocket.resetFallDistance();
        rocket.fallDistance = 0.0F;
        rocket.hurtMarked = true;
        resetFlight(rocket);
    }

    private static void resetFlight(Rocket rocket) {
        try {
            Field speed = Rocket.class.getDeclaredField("speed");
            speed.setAccessible(true);
            speed.setFloat(rocket, 0.05F);
            Field angle = Rocket.class.getDeclaredField("angle");
            angle.setAccessible(true);
            angle.setFloat(rocket, 0.0F);
        } catch (ReflectiveOperationException ignored) {
            AstraDock.LOGGER.info("Could not reset rocket flight speed. The next launch may climb faster.");
        }
    }

    private static void note(MinecraftServer server, ServerLevel level, int x, int y, int z, String origin, String destination, boolean actionBar, String key, Object... args) {
        Component message = Messages.text(key, args);
        ServerLevel where = level != null ? level : server.getLevel(ServerLevel.OVERWORLD);
        FlightLog.post(where, new BlockPos(x, y, z), origin, destination, message, actionBar && level != null);
    }

    private static void applyKeptFuel(Rocket arrived, Flights.Flight flight) {
        CommonStorage<FluidResource> tank = arrived.fluidContainer();
        if (tank == null) {
            return;
        }
        long kept = Math.max(0L, flight.fuelAmount());
        long have = tank.getAmount(0);
        if (have > kept) {
            FluidResource resource = tank.getResource(0);
            if (resource != null && resource != FluidResource.BLANK) {
                tank.extract(resource, have - kept, false);
            }
        } else if (have == 0 && kept > 0 && flight.fuelId() != null && !flight.fuelId().isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(flight.fuelId());
            if (id != null) {
                Fluid fluid = BuiltInRegistries.FLUID.get(id);
                if (fluid != null && fluid != Fluids.EMPTY) {
                    tank.insert(FluidResource.of(fluid), kept, false);
                }
            }
        }
        UpdateManager.batch(tank);
    }

    private record Held(String dimension, int x, int z) {
    }

    private record Later(String dimension, int x, int z, int tick) {
    }

    private record Snapshot(List<ItemStack> items) {
        private static Snapshot take(Rocket rocket) {
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < rocket.inventory().getContainerSize(); i++) {
                items.add(rocket.inventory().getItem(i).copy());
            }
            return new Snapshot(items);
        }

        private void restoreIfMissing(Rocket rocket) {
            boolean arrivedHasItems = false;
            for (int i = 0; i < rocket.inventory().getContainerSize(); i++) {
                if (!rocket.inventory().getItem(i).isEmpty()) {
                    arrivedHasItems = true;
                    break;
                }
            }
            boolean snapshotHasItems = false;
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) {
                    snapshotHasItems = true;
                    break;
                }
            }
            if (!arrivedHasItems && snapshotHasItems) {
                int size = rocket.inventory().getContainerSize();
                for (int i = 0; i < items.size() && i < size; i++) {
                    rocket.inventory().setItem(i, items.get(i).copy());
                }
            }
        }
    }
}
