package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

public final class PowerGridData extends SavedData {
    private static final String DATA_NAME = EndlessNightmare.MOD_ID + "_power";
    private final Map<String, Integer> charge = new HashMap<>();

    private static final Factory<PowerGridData> FACTORY = new Factory<>(
            PowerGridData::new, PowerGridData::load, null);

    public static PowerGridData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static PowerGridData load(CompoundTag tag, HolderLookup.Provider registries) {
        PowerGridData data = new PowerGridData();
        ListTag entries = tag.getList("Generators", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            long position = entry.getLong("Position");
            String dimension = entry.contains("Dimension", Tag.TAG_STRING)
                    ? entry.getString("Dimension") : "minecraft:overworld";
            int amount = Math.max(0, Math.min(3000, entry.getInt("Charge")));
            if (amount > 0) {
                data.charge.put(dimension + "|" + position, amount);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        charge.forEach((key, amount) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0) return;
            CompoundTag entry = new CompoundTag();
            entry.putString("Dimension", key.substring(0, separator));
            try {
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putInt("Charge", amount);
                entries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("Generators", entries);
        return tag;
    }

    private static String key(ServerLevel level, long position) {
        return level.dimension().location() + "|" + position;
    }

    public int getCharge(ServerLevel level, long position) {
        return charge.getOrDefault(key(level, position), 0);
    }

    public void setCharge(ServerLevel level, long position, int amount) {
        String key = key(level, position);
        int value = Math.max(0, Math.min(3000, amount));
        if (value == 0) {
            if (charge.remove(key) != null) setDirty();
        } else if (!Integer.valueOf(value).equals(charge.put(key, value))) {
            setDirty();
        }
    }

    public boolean consume(ServerLevel level, long position, int amount) {
        if (amount <= 0) return false;
        String key = key(level, position);
        int current = charge.getOrDefault(key, 0);
        if (current < amount) return false;
        charge.put(key, current - amount);
        setDirty();
        return true;
    }

    public void remove(ServerLevel level, long position) {
        if (charge.remove(key(level, position)) != null) setDirty();
    }
}
