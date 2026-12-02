package dev.jacksonitb.astradock.schedule;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import dev.jacksonitb.astradock.inventory.RocketFinder;
import dev.jacksonitb.astradock.pad.PadNames;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class PadLabels {
    private PadLabels() {
    }

    public static String of(ServerLevel level, BlockPos dock, Rocket rocket) {
        BlockPos pad = rocket == null ? null : RocketFinder.padUnder(level, rocket);
        if (pad == null && dock != null) {
            pad = RocketFinder.findPadNear(level, dock);
        }
        if (pad != null) {
            String name = PadNames.get(level.getServer()).nameAt(level, pad);
            if (!name.isEmpty()) {
                return name;
            }
            return pad.getX() + " " + pad.getY() + " " + pad.getZ();
        }
        if (dock == null) {
            return "?";
        }
        return dock.getX() + " " + dock.getY() + " " + dock.getZ();
    }
}
