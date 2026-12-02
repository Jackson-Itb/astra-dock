package dev.jacksonitb.astradock.inventory;

import java.util.UUID;

import earth.terrarium.adastra.common.blocks.LaunchPadBlock;
import earth.terrarium.adastra.common.blocks.properties.LaunchPadPartProperty;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.adastra.common.tags.ModBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Cargo in an Ad Astra rocket is inventory slots 2 through 9.
 * Slot 0 accepts a fuel bucket and slot 1 returns the empty bucket, so those stay manual.
 */
public final class RocketFinder {
    public static final int CARGO_START = 2;
    public static final int CARGO_SLOTS = 8;

    private RocketFinder() {
    }

    public static Rocket findParkedRocket(Level level, BlockPos dockPos) {
        BlockPos center = findPadCenter(level, dockPos);
        if (center == null) {
            return null;
        }

        AABB box = new AABB(
                center.getX() - 1.0, center.getY(), center.getZ() - 1.0,
                center.getX() + 2.0, center.getY() + 8.0, center.getZ() + 2.0);
        Rocket best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Rocket rocket : level.getEntitiesOfClass(Rocket.class, box, RocketFinder::isParked)) {
            double dx = rocket.getX() - (center.getX() + 0.5);
            double dz = rocket.getZ() - (center.getZ() + 0.5);
            double distance = dx * dx + dz * dz;
            if (distance > 1.0 || rocket.getY() < center.getY() || rocket.getY() > center.getY() + 2.0) {
                continue;
            }
            if (distance < bestDistance) {
                best = rocket;
                bestDistance = distance;
            }
        }
        return best;
    }

    public static BlockPos findPadNear(Level level, BlockPos dockPos) {
        return findPadCenter(level, dockPos);
    }

    public static BlockPos padUnder(Level level, Rocket rocket) {
        BlockPos feet = rocket.blockPosition();
        BlockPos controller = controllerOf(level.getBlockState(feet), feet);
        if (controller != null) {
            return controller;
        }
        BlockPos below = feet.below();
        return controllerOf(level.getBlockState(below), below);
    }

    public static Rocket findParkedAt(Level level, BlockPos center, UUID except) {
        if (level == null || center == null) {
            return null;
        }
        AABB box = new AABB(
                center.getX() - 1.0, center.getY(), center.getZ() - 1.0,
                center.getX() + 2.0, center.getY() + 8.0, center.getZ() + 2.0);
        for (Rocket rocket : level.getEntitiesOfClass(Rocket.class, box, RocketFinder::isParked)) {
            if (except != null && except.equals(rocket.getUUID())) {
                continue;
            }
            double dx = rocket.getX() - (center.getX() + 0.5);
            double dz = rocket.getZ() - (center.getZ() + 0.5);
            if (dx * dx + dz * dz > 1.0 || rocket.getY() < center.getY() || rocket.getY() > center.getY() + 2.0) {
                continue;
            }
            return rocket;
        }
        return null;
    }

    private static boolean isParked(Rocket rocket) {
        return !rocket.isRemoved() && !rocket.hasLaunched();
    }

    /**
     * The dock can sit beside the pad. A side-adjacent block is two blocks from the center,
     * so the search is a small box rather than a single neighbor.
     */
    private static BlockPos findPadCenter(Level level, BlockPos dockPos) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    cursor.setWithOffset(dockPos, dx, dy, dz);
                    BlockState state = level.getBlockState(cursor);
                    if (!state.is(ModBlockTags.LAUNCH_PADS)) {
                        continue;
                    }
                    BlockPos center = controllerOf(state, cursor);
                    if (center == null) {
                        continue;
                    }
                    double distance = center.distSqr(dockPos);
                    if (distance < bestDistance) {
                        best = center;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    public static BlockPos controllerOf(BlockState state, BlockPos pos) {
        if (state == null || pos == null || !state.is(ModBlockTags.LAUNCH_PADS) || !state.hasProperty(LaunchPadBlock.PART)) {
            return null;
        }
        LaunchPadPartProperty part = state.getValue(LaunchPadBlock.PART);
        return pos.immutable().south(part.xOffset()).west(part.yOffset());
    }
}
