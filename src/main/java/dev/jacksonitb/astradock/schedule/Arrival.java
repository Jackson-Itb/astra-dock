package dev.jacksonitb.astradock.schedule;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import earth.terrarium.adastra.common.config.AdAstraConfig;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.common_storage_lib.resources.fluid.FluidResource;
import earth.terrarium.common_storage_lib.storage.base.CommonStorage;
import dev.jacksonitb.astradock.AstraDock;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Catches an unmanned rocket at atmosphere height and sets it down on the next pad.
 * A rider still gets Ad Astra's planet screen. No schedule still explodes.
 */
public final class Arrival {
    private Arrival() {
    }

    @SubscribeEvent
    public static void onRocketTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Rocket rocket) || rocket.level().isClientSide() || !rocket.hasLaunched()) {
            return;
        }
        if (rocket.getControllingPassenger() instanceof ServerPlayer) {
            return;
        }
        if (rocket.getY() < AdAstraConfig.atmosphereLeave) {
            return;
        }
        if (!(rocket.level() instanceof ServerLevel from)) {
            return;
        }
        RocketRoute route = RocketRoute.read(rocket);
        if (route.pending().isEmpty()) {
            return;
        }
        try {
            if (deliver(from, rocket, route)) {
                event.setCanceled(true);
            }
        } catch (RuntimeException exception) {
            AstraDock.LOGGER.error("Astra Dock failed while placing a rocket on {}", route.pending(), exception);
            if (!route.holding()) {
                route.markHolding();
                route.write(rocket);
            }
            event.setCanceled(true);
        }
    }

    private static boolean deliver(ServerLevel from, Rocket rocket, RocketRoute route) {
        MinecraftServer server = from.getServer();
        PadNames.Located located = PadNames.get(server).find(route.pending());
        if (located == null || server.getLevel(located.dimension()) == null || !PadNames.stillPad(server.getLevel(located.dimension()), located.pos())) {
            tell(server, Component.translatable("message.astra_dock.arrival_lost", route.pending()));
            route.clearPending();
            route.write(rocket);
            return false;
        }
        ServerLevel destination = server.getLevel(located.dimension());
        if (RocketFinder.findParkedAt(destination, located.pos(), rocket.getUUID()) != null) {
            if (!route.holding()) {
                tell(server, Component.translatable("message.astra_dock.arrival_hold", route.pending()));
                route.markHolding();
                route.write(rocket);
            }
            return true;
        }
        destination.getChunk(located.pos().getX() >> 4, located.pos().getZ() >> 4);
        destination.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(located.pos()), 3, located.pos());
        Snapshot snapshot = Snapshot.take(rocket);
        Vec3 at = new Vec3(located.pos().getX() + 0.5, located.pos().getY() + 0.125, located.pos().getZ() + 0.5);
        Rocket arrived = move(from, destination, rocket, at);
        if (arrived == null) {
            tell(server, Component.translatable("message.astra_dock.arrival_lost", route.pending()));
            route.clearPending();
            route.write(rocket);
            return false;
        }
        park(arrived);
        snapshot.restoreIfMissing(arrived);
        route.commitArrival();
        route.write(arrived);
        RocketRoute.Choice upcoming = route.choose(located.name());
        String next = upcoming == null ? Component.translatable("message.astra_dock.no_further_stop").getString() : upcoming.name();
        tell(server, Component.translatable("message.astra_dock.arrived", located.name(), next));
        return true;
    }

    private static Rocket move(ServerLevel from, ServerLevel destination, Rocket rocket, Vec3 at) {
        if (destination == from) {
            rocket.moveTo(at.x, at.y, at.z, rocket.getYRot(), 0.0F);
            rocket.setDeltaMovement(Vec3.ZERO);
            return rocket;
        }
        Entity created = rocket.getType().create(destination);
        if (!(created instanceof Rocket fresh)) {
            return null;
        }
        fresh.moveTo(at.x, at.y, at.z, rocket.getYRot(), 0.0F);
        if (!destination.addFreshEntity(fresh)) {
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
