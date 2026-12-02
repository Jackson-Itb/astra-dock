package dev.jacksonitb.astradock;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.common_storage_lib.resources.fluid.FluidResource;
import earth.terrarium.common_storage_lib.storage.base.CommonStorage;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.schedule.Flights;
import dev.jacksonitb.astradock.schedule.PadLabels;
import dev.jacksonitb.astradock.schedule.RocketRoute;
import dev.jacksonitb.astradock.schedule.SchedulePlanner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.UUID;

/**
 * Redstone pulse starts Ad Astra's countdown. A second pulse before liftoff cancels it.
 * A schedule sends an unmanned rocket to the next named pad. No schedule still explodes.
 */
public class RocketDockBlockEntity extends BlockEntity {
    private boolean wasPowered;
    private boolean sampled;
    private boolean controlling;
    private UUID rocketId;
    private long refundAmount;
    private String refundFluid;

    public RocketDockBlockEntity(BlockPos pos, BlockState state) {
        super(AstraDock.ROCKET_DOCK_BE.get(), pos, state);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean powered = server.hasNeighborSignal(worldPosition);
        if (!sampled) {
            sampled = true;
            wasPowered = powered;
            return;
        }
        if (powered && !wasPowered) {
            onPulse(server);
        }
        if (powered != wasPowered) {
            wasPowered = powered;
            setChanged();
        }
        watchCountdown(server);
    }

    private void onPulse(ServerLevel server) {
        if (controlling) {
            Rocket rocket = findControlled(server);
            if (rocket != null && rocket.isLaunching() && !rocket.hasLaunched()) {
                cancel(server, rocket);
                return;
            }
            if (rocket != null && rocket.hasLaunched()) {
                announceLiftoff(server);
            }
            clearControl();
        }
        start(server);
    }

    private void start(ServerLevel server) {
        Rocket rocket = RocketFinder.findParkedRocket(server, worldPosition);
        if (rocket == null) {
            say(server, "message.astra_dock.no_rocket");
            return;
        }
        if (rocket.isLaunching() || rocket.hasLaunched()) {
            say(server, "message.astra_dock.already_launching");
            return;
        }
        if (!rocket.hasEnoughFuel()) {
            say(server, "message.astra_dock.not_enough_fuel");
            return;
        }
        SchedulePlanner.Plan plan = SchedulePlanner.prepare(server, worldPosition, rocket);
        if (plan.refusal() != null) {
            say(server, plan.refusal());
            return;
        }

        CommonStorage<FluidResource> tank = rocket.fluidContainer();
        FluidResource resource = tank == null ? FluidResource.BLANK : tank.getResource(0);
        long before = tank == null ? 0L : tank.getAmount(0);
        rocket.initiateLaunchSequence();
        long after = tank == null ? before : tank.getAmount(0);

        controlling = true;
        rocketId = rocket.getUUID();
        refundAmount = Math.max(0L, before - after);
        Fluid type = resource == null ? Fluids.EMPTY : resource.getType();
        refundFluid = type == null || type == Fluids.EMPTY ? null : BuiltInRegistries.FLUID.getKey(type).toString();
        setChanged();
        if (plan.destination() == null) {
            Flights.get(server.getServer()).forget(rocket.getUUID());
            say(server, "message.astra_dock.countdown");
        } else {
            Flights.get(server.getServer()).track(rocket, PadLabels.of(server, worldPosition, rocket), plan);
            say(server, "message.astra_dock.countdown_to", plan.destination(), plan.dimension(), plan.x(), plan.y(), plan.z());
        }
    }

    private void cancel(ServerLevel server, Rocket rocket) {
        rocket.getEntityData().set(Rocket.IS_LAUNCHING, false);
        rocket.getEntityData().set(Rocket.LAUNCH_TICKS, -1);
        RocketRoute route = RocketRoute.read(rocket);
        route.clearPending();
        route.write(rocket);
        Flights.get(server.getServer()).forget(rocket.getUUID());
        refund(rocket);
        clearControl();
        say(server, "message.astra_dock.cancelled");
    }

    private void refund(Rocket rocket) {
        if (refundAmount <= 0 || refundFluid == null) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(refundFluid);
        if (id == null) {
            return;
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(id);
        if (fluid == null || fluid == Fluids.EMPTY) {
            return;
        }
        CommonStorage<FluidResource> tank = rocket.fluidContainer();
        if (tank == null) {
            return;
        }
        tank.insert(FluidResource.of(fluid), refundAmount, false);
    }

    private void watchCountdown(ServerLevel server) {
        if (!controlling) {
            return;
        }
        Rocket rocket = findControlled(server);
        if (rocket == null) {
            say(server, "message.astra_dock.rocket_lost");
            clearControl();
            return;
        }
        if (rocket.hasLaunched()) {
            announceLiftoff(server);
            clearControl();
        }
    }

    private void announceLiftoff(ServerLevel server) {
        Rocket rocket = findControlled(server);
        String destination = rocket == null ? "" : RocketRoute.read(rocket).pending();
        if (destination.isEmpty()) {
            say(server, "message.astra_dock.liftoff");
        } else {
            say(server, "message.astra_dock.liftoff_to", destination);
        }
    }

    private Rocket findControlled(ServerLevel server) {
        if (rocketId == null) {
            return null;
        }
        Entity entity = server.getEntity(rocketId);
        return entity instanceof Rocket rocket ? rocket : null;
    }

    private void clearControl() {
        controlling = false;
        rocketId = null;
        refundAmount = 0L;
        refundFluid = null;
        setChanged();
    }

    private void say(ServerLevel server, Component message) {
        AstraDock.LOGGER.info("{}", message.getString());
        for (ServerPlayer player : server.getServer().getPlayerList().getPlayers()) {
            player.sendSystemMessage(message);
        }
    }

    private void say(ServerLevel server, String key, Object... extra) {
        Object[] args = new Object[extra.length + 1];
        args[0] = label(server);
        System.arraycopy(extra, 0, args, 1, extra.length);
        say(server, Component.translatable(key, args));
    }

    private String label(ServerLevel server) {
        Rocket rocket = findControlled(server);
        if (rocket == null) {
            rocket = RocketFinder.findParkedRocket(server, worldPosition);
        }
        return PadLabels.of(server, worldPosition, rocket);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Powered", wasPowered);
        tag.putBoolean("Controlling", controlling);
        tag.putLong("Refund", refundAmount);
        if (refundFluid != null) {
            tag.putString("RefundFluid", refundFluid);
        }
        if (rocketId != null) {
            tag.putUUID("Rocket", rocketId);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        wasPowered = tag.getBoolean("Powered");
        controlling = tag.getBoolean("Controlling");
        refundAmount = tag.getLong("Refund");
        refundFluid = tag.contains("RefundFluid") ? tag.getString("RefundFluid") : null;
        rocketId = tag.hasUUID("Rocket") ? tag.getUUID("Rocket") : null;
    }
}
