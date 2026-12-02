package dev.jacksonitb.astradock.inventory;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.common_storage_lib.fluid.wrappers.NeoFluidContainer;
import earth.terrarium.common_storage_lib.resources.fluid.FluidResource;
import earth.terrarium.common_storage_lib.storage.base.CommonStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The dock keeps one handler instance. The rocket is resolved on every call,
 * and only fluids that rocket already accepts (its fuel tag) can enter.
 */
public final class RocketFuelHandler implements IFluidHandler {
    private final Level level;
    private final BlockPos dockPos;
    private final Direction side;

    public RocketFuelHandler(Level level, BlockPos dockPos, Direction side) {
        this.level = level;
        this.dockPos = dockPos.immutable();
        this.side = side;
    }

    @Override
    public int getTanks() {
        return target().getTanks();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return target().getFluidInTank(tank);
    }

    @Override
    public int getTankCapacity(int tank) {
        return target().getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return target().isFluidValid(tank, stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return target().fill(resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return target().drain(resource, action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return target().drain(maxDrain, action);
    }

    private IFluidHandler target() {
        Rocket rocket = RocketFinder.findParkedRocket(level, dockPos);
        if (rocket == null) {
            return Absent.INSTANCE;
        }
        CommonStorage<FluidResource> storage = rocket.getFluids(side);
        if (storage == null) {
            return Absent.INSTANCE;
        }
        return new NeoFluidContainer(storage);
    }

    private static final class Absent implements IFluidHandler {
        private static final Absent INSTANCE = new Absent();

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
