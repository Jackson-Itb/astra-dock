package dev.jacksonitb.astradock.pad;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.jacksonitb.astradock.Messages;
import earth.terrarium.adastra.common.tags.ModBlockTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * Pad names live in the overworld save so Earth 1 and Moon 2 cannot collide.
 */
public final class PadNames extends SavedData {
    private static final String ID = "astra_dock_pad_names";
    private static final int MAX_LENGTH = 32;
    private final Map<String, Entry> entries = new HashMap<>();

    public PadNames() {
    }

    public static PadNames get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(ServerLevel.OVERWORLD);
        return overworld.getDataStorage().computeIfAbsent(new Factory<>(PadNames::new, PadNames::load), ID);
    }

    public String nameAt(ServerLevel level, BlockPos controller) {
        Entry entry = entries.get(key(level, controller));
        return entry == null ? "" : entry.name;
    }

    public Component rename(ServerLevel level, BlockPos controller, String raw) {
        String name = sanitize(raw);
        String key = key(level, controller);
        Entry current = entries.get(key);
        if (name.isEmpty()) {
            discardLabel(level, current);
            if (current != null) {
                entries.remove(key);
                setDirty();
            }
            return Messages.text("message.astra_dock.pad_cleared");
        }
        for (Map.Entry<String, Entry> other : entries.entrySet()) {
            if (other.getKey().equals(key)) {
                continue;
            }
            if (other.getValue().name.equalsIgnoreCase(name)) {
                return Messages.text("message.astra_dock.pad_taken", name);
            }
        }
        discardLabel(level, current);
        UUID label = spawnLabel(level, controller, name);
        entries.put(key, new Entry(name, label));
        setDirty();
        return Messages.text("message.astra_dock.pad_named", name);
    }

    public void forget(ServerLevel level, BlockPos controller) {
        Entry current = entries.remove(key(level, controller));
        if (current == null) {
            return;
        }
        discardLabel(level, current);
        setDirty();
    }

    private static String sanitize(String raw) {
        if (raw == null) {
            return "";
        }
        String stripped = ChatFormatting.stripFormatting(raw.trim());
        if (stripped == null) {
            return "";
        }
        stripped = stripped.replace('\n', ' ').replace('\r', ' ').trim();
        return stripped.length() <= MAX_LENGTH ? stripped : stripped.substring(0, MAX_LENGTH);
    }

    private UUID spawnLabel(ServerLevel level, BlockPos controller, String name) {
        // A parked rocket occupies the center. Keep the text above the nose.
        Vec3 at = Vec3.atBottomCenterOf(controller).add(0.0, 4.25, 0.0);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:text_display");
        tag.putString("text", Component.Serializer.toJson(labelText(name), level.registryAccess()));
        tag.putString("billboard", "center");
        tag.putString("alignment", "center");
        tag.putInt("line_width", 200);
        tag.putInt("background", 0x66000000);
        tag.putBoolean("see_through", true);
        tag.putBoolean("shadow", true);
        tag.putFloat("view_range", 1.0F);
        tag.putBoolean("Invulnerable", true);
        tag.putBoolean("Silent", true);
        tag.putBoolean("NoGravity", true);
        CompoundTag brightness = new CompoundTag();
        brightness.putInt("block", 15);
        brightness.putInt("sky", 15);
        tag.put("brightness", brightness);
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(at.x));
        pos.add(DoubleTag.valueOf(at.y));
        pos.add(DoubleTag.valueOf(at.z));
        tag.put("Pos", pos);
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf("astra_dock_pad_label"));
        tag.put("Tags", tags);
        Entity entity = EntityType.loadEntityRecursive(tag, level, created -> created);
        if (entity == null || !level.addFreshEntity(entity)) {
            return null;
        }
        return entity.getUUID();
    }

    private static Component labelText(String name) {
        return Component.literal(name).withStyle(ChatFormatting.AQUA);
    }

    private static void discardLabel(ServerLevel level, Entry entry) {
        if (entry == null || entry.label == null) {
            return;
        }
        Entity entity = level.getEntity(entry.label);
        if (entity != null) {
            entity.discard();
        }
    }

    public static boolean stillPad(ServerLevel level, BlockPos controller) {
        BlockState state = level.getBlockState(controller);
        return state.is(ModBlockTags.LAUNCH_PADS);
    }

    public static String cleanName(String raw) {
        return sanitize(raw);
    }

    public Located find(String raw) {
        String wanted = sanitize(raw);
        if (wanted.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, Entry> entry : entries.entrySet()) {
            if (!entry.getValue().name.equalsIgnoreCase(wanted)) {
                continue;
            }
            Located located = parse(entry.getKey(), entry.getValue().name);
            if (located != null) {
                return located;
            }
        }
        return null;
    }

    public static String key(ServerLevel level, BlockPos pos) {
        return level.dimension().location() + "@" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    private static Located parse(String key, String name) {
        int at = key.indexOf('@');
        if (at <= 0 || at >= key.length() - 1) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(key.substring(0, at));
        String[] parts = key.substring(at + 1).split(",");
        if (id == null || parts.length != 3) {
            return null;
        }
        try {
            BlockPos pos = new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
            return new Located(ResourceKey.create(Registries.DIMENSION, id), pos, name);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public record Located(ResourceKey<Level> dimension, BlockPos pos, String name) {
    }

    public static PadNames load(CompoundTag tag, HolderLookup.Provider registries) {
        PadNames names = new PadNames();
        ListTag list = tag.getList("Pads", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            String key = row.getString("Key");
            String name = row.getString("Name");
            if (key.isEmpty() || name.isEmpty()) {
                continue;
            }
            UUID label = row.hasUUID("Label") ? row.getUUID("Label") : null;
            names.entries.put(key, new Entry(name, label));
        }
        return names;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<String, Entry> entry : entries.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("Key", entry.getKey());
            row.putString("Name", entry.getValue().name);
            if (entry.getValue().label != null) {
                row.putUUID("Label", entry.getValue().label);
            }
            list.add(row);
        }
        tag.put("Pads", list);
        return tag;
    }

    private record Entry(String name, UUID label) {
    }
}
