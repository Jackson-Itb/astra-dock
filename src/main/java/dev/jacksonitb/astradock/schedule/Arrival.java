package dev.jacksonitb.astradock.schedule;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import earth.terrarium.adastra.common.config.AdAstraConfig;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.common_storage_lib.resources.fluid.FluidResource;
import earth.terrarium.common_storage_lib.storage.base.CommonStorage;
import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Catches an unmanned rocket before Ad Astra can explode it and sets it down on the next pad.
 * Entity tick events do not fire for a rocket, so this runs at the start of the server tick.
 * A rider still gets Ad Astra's planet screen. No schedule still explodes.
 */
public final class Arrival {
    private static final int GIVE_UP_TICKS = 200;

    private Arrival() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Pre event) {
        MinecraftServer server = event.getServer();
        Flights flights = Flights.get(server);
        if (flights.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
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

    private static void step(MinecraftServer server, Flights flights, Flights.Flight flight, int now) {
        ServerLevel level = level(server, flight.dimension());
        boolean ticket = flight.claimTicket(now);
        if (level != null) {
            keepLoaded(level, flight.x(), flight.z(), ticket);
        }
        Entity entity = level == null ? null : level.getEntity(flight.id());
        if (!(entity instanceof Rocket rocket) || rocket.isRemoved()) {
            if (flight.bumpMissing() >= GIVE_UP_TICKS) {
                tell(server, Component.translatable("message.astra_dock.flight_lost", flight.origin(), flight.destination()));
                flights.forget(flight.id());
            }
            return;
        }
        flight.seen();
        boolean report = flight.claimClimb(now);
        remember(flights, flight, rocket, report);

        if (!rocket.hasLaunched()) {
            return;
        }
        if (rocket.getControllingPassenger() instanceof ServerPlayer) {
            if (rocket.getY() >= AdAstraConfig.atmosphereLeave && flight.claimRider()) {
                tell(server, Component.translatable("message.astra_dock.rider", flight.origin()));
                flights.forget(flight.id());
            }
            return;
        }
        keepDestinationLoaded(server, flight, ticket);
        if (rocket.getY() < AdAstraConfig.atmosphereLeave) {
            if (report) {
                tell(server, Component.translatable("message.astra_dock.climbing", flight.origin(), (int) Math.floor(rocket.getY()), flight.destination()));
            }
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
            tell(server, Component.translatable("message.astra_dock.arrival_lost", flight.origin(), flight.destination()));
            flights.forget(flight.id());
            return true;
        }
        ServerLevel destination = server.getLevel(located.dimension());
        if (destination == null) {
            if (flight.claimHold()) {
                tell(server, Component.translatable("message.astra_dock.arrival_unloaded", flight.origin(), located.name()));
            }
            return false;
        }
        keepLoaded(destination, located.pos().getX(), located.pos().getZ(), true);
        if (!PadNames.stillPad(destination, located.pos())) {
            tell(server, Component.translatable("message.astra_dock.arrival_lost", flight.origin(), located.name()));
            flights.forget(flight.id());
            return true;
        }
        if (RocketFinder.findParkedAt(destination, located.pos(), rocket.getUUID()) != null) {
            if (flight.claimHold()) {
                tell(server, Component.translatable("message.astra_dock.arrival_hold", flight.origin(), located.name()));
            }
            return false;
        }
        tell(server, Component.translatable("message.astra_dock.placing", flight.origin(), located.name(),
                destination.dimension().location().toString(), located.pos().getX(), located.pos().getY(), located.pos().getZ()));
        Snapshot snapshot = Snapshot.take(rocket);
        Vec3 at = new Vec3(located.pos().getX() + 0.5, located.pos().getY() + 0.125, located.pos().getZ() + 0.5);
        Rocket arrived = move(from, destination, rocket, at);
        if (arrived == null) {
            if (flight.claimError()) {
                tell(server, Component.translatable("message.astra_dock.arrival_error", flight.origin(), located.name()));
            }
            return false;
        }
        park(arrived);
        snapshot.restoreIfMissing(arrived);
        RocketRoute parked = RocketRoute.resume(flight.stops(), flight.nextCursor());
        parked.write(arrived);
        RocketRoute.Choice upcoming = parked.choose(located.name());
        Object next = upcoming == null ? Component.translatable("message.astra_dock.no_further_stop") : upcoming.name();
        flights.forget(flight.id());
        tell(server, Component.translatable("message.astra_dock.arrived", flight.origin(), located.name(), next));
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
            tell(server, Component.translatable("message.astra_dock.arrival_error", flight.origin(), flight.destination()));
        }
    }

    private static void keepDestinationLoaded(MinecraftServer server, Flights.Flight flight, boolean ticket) {
        PadNames.Located located = PadNames.get(server).find(flight.destination());
        if (located == null) {
            return;
        }
        ServerLevel destination = server.getLevel(located.dimension());
        if (destination == null) {
            return;
        }
        keepLoaded(destination, located.pos().getX(), located.pos().getZ(), ticket);
    }

    private static void keepLoaded(ServerLevel level, int x, int z, boolean ticket) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        level.getChunk(chunkX, chunkZ);
        if (ticket) {
            BlockPos key = new BlockPos(chunkX << 4, 0, chunkZ << 4);
            level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(chunkX, chunkZ), 3, key);
        }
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
        double hold = Math.max(rocket.level().getMinBuildHeight() + 2.0, AdAstraConfig.atmosphereLeave - 8.0);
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

    private static void tell(MinecraftServer server, Component message) {
        AstraDock.LOGGER.info("{}", message.getString());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(message);
        }
    }

    private record Snapshot(List<ItemStack> items, FluidResource fluid, long amount) {
        private static Snapshot take(Rocket rocket) {
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < rocket.inventory().getContainerSize(); i++) {
                items.add(rocket.inventory().getItem(i).copy());
            }
            CommonStorage<FluidResource> tank = rocket.fluidContainer();
            FluidResource fluid = tank == null ? FluidResource.BLANK : tank.getResource(0);
            long amount = tank == null || fluid == null ? 0L : tank.getAmount(0);
            return new Snapshot(items, fluid == null ? FluidResource.BLANK : fluid, amount);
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
            CommonStorage<FluidResource> tank = rocket.fluidContainer();
            if (tank != null && amount > 0 && tank.getAmount(0) == 0 && fluid != null && fluid != FluidResource.BLANK) {
                tank.insert(fluid, amount, false);
            }
        }
    }
}
