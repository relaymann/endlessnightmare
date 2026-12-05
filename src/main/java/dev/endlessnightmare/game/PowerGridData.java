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
    private final Map<Long, Integer> charge = new HashMap<>();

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
            data.charge.put(entry.getLong("Position"), Math.max(0, Math.min(3000, entry.getInt("Charge"))));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        charge.forEach((position, amount) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Position", position);
            entry.putInt("Charge", amount);
            entries.add(entry);
        });
        tag.put("Generators", entries);
        return tag;
    }

    public int getCharge(long position) {
        return charge.getOrDefault(position, 0);
    }

    public void setCharge(long position, int amount) {
        int value = Math.max(0, Math.min(3000, amount));
        if (value == 0) {
            charge.remove(position);
        } else {
            charge.put(position, value);
        }
        setDirty();
    }

    public boolean consume(long position, int amount) {
        int current = getCharge(position);
        if (amount <= 0 || current < amount) {
            return false;
        }
        charge.put(position, current - amount);
        setDirty();
        return true;
    }

    public void remove(long position) {
        if (charge.remove(position) != null) {
            setDirty();
        }
    }
}
