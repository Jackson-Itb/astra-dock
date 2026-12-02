package dev.jacksonitb.astradock.inventory;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Looks the rocket up on every call. NeoForge caches the handler object, not the entity.
 */
public class RocketCargoHandler implements IItemHandler {
    private final Level level;
    private final BlockPos dockPos;

    public RocketCargoHandler(Level level, BlockPos dockPos) {
        this.level = level;
        this.dockPos = dockPos.immutable();
    }

    @Override
    public int getSlots() {
        return RocketFinder.CARGO_SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        Container inventory = inventory(slot);
        if (inventory == null) {
            return ItemStack.EMPTY;
        }
        return inventory.getItem(realSlot(slot));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || slot < 0 || slot >= RocketFinder.CARGO_SLOTS) {
            return stack;
        }
        Container inventory = inventory(slot);
        if (inventory == null) {
            return stack;
        }

        int realSlot = realSlot(slot);
        ItemStack existing = inventory.getItem(realSlot);
        int limit = Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize());
        if (!existing.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(existing, stack)) {
                return stack;
            }
            limit = Math.min(limit, existing.getMaxStackSize());
        }

        int room = limit - existing.getCount();
        if (room <= 0) {
            return stack;
        }

        int moved = Math.min(room, stack.getCount());
        if (!simulate) {
            if (existing.isEmpty()) {
                inventory.setItem(realSlot, stack.copyWithCount(moved));
            } else {
                existing.grow(moved);
                inventory.setItem(realSlot, existing);
            }
        }

        if (moved >= stack.getCount()) {
            return ItemStack.EMPTY;
        }
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0 || slot < 0 || slot >= RocketFinder.CARGO_SLOTS) {
            return ItemStack.EMPTY;
        }
        Container inventory = inventory(slot);
        if (inventory == null) {
            return ItemStack.EMPTY;
        }

        int realSlot = realSlot(slot);
        ItemStack existing = inventory.getItem(realSlot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int pulled = Math.min(amount, existing.getCount());
        ItemStack result = existing.copyWithCount(pulled);
        if (!simulate) {
            existing.shrink(pulled);
            inventory.setItem(realSlot, existing.isEmpty() ? ItemStack.EMPTY : existing);
        }
        return result;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot >= 0 && slot < RocketFinder.CARGO_SLOTS && !stack.isEmpty();
    }

    private Container inventory(int slot) {
        if (slot < 0 || slot >= RocketFinder.CARGO_SLOTS) {
            return null;
        }
        Rocket rocket = RocketFinder.findParkedRocket(level, dockPos);
        if (rocket == null) {
            return null;
        }
        Container inventory = rocket.inventory();
        if (realSlot(slot) >= inventory.getContainerSize()) {
            return null;
        }
        return inventory;
    }

    private static int realSlot(int slot) {
        return slot + RocketFinder.CARGO_START;
    }
}
