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
    private static final int MAX_STORED_ENERGY = 250_000;
    private static final int MAX_DIESEL_FUEL = 64;
    private static final int MAX_MACHINE_ENERGY = 250_000;
    private final Map<String, Integer> charge = new HashMap<>();
    private final Map<String, Integer> machineEnergy = new HashMap<>();
    private final Map<String, Integer> dieselFuel = new HashMap<>();
    private final Map<String, Long> generatorDisruptions = new HashMap<>();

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
            int amount = Math.max(0, Math.min(MAX_STORED_ENERGY, entry.getInt("Charge")));
            if (amount > 0) data.charge.put(dimension + "|" + position, amount);
        }
        ListTag fuelEntries = tag.getList("DieselFuel", Tag.TAG_COMPOUND);
        for (int i = 0; i < fuelEntries.size(); i++) {
            CompoundTag entry = fuelEntries.getCompound(i);
            String dimension = entry.getString("Dimension");
            long position = entry.getLong("Position");
            int amount = Math.max(0, Math.min(MAX_DIESEL_FUEL, entry.getInt("Amount")));
            if (amount > 0) data.dieselFuel.put(dimension + "|" + position, amount);
        }
        ListTag machineEntries = tag.getList("MachineEnergy", Tag.TAG_COMPOUND);
        for (int i = 0; i < machineEntries.size(); i++) {
            CompoundTag entry = machineEntries.getCompound(i);
            String dimension = entry.getString("Dimension");
            long position = entry.getLong("Position");
            int amount = Math.max(0, Math.min(MAX_MACHINE_ENERGY, entry.getInt("Energy")));
            if (amount > 0) data.machineEnergy.put(dimension + "|" + position, amount);
        }
        ListTag disruptedEntries = tag.getList("DisruptedGenerators", Tag.TAG_COMPOUND);
        for (int i = 0; i < disruptedEntries.size(); i++) {
            CompoundTag entry = disruptedEntries.getCompound(i);
            String dimension = entry.getString("Dimension");
            long position = entry.getLong("Position");
            long until = Math.max(0L, entry.getLong("Until"));
            if (until > 0L) data.generatorDisruptions.put(dimension + "|" + position, until);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        charge.forEach((key, amount) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0) return;
            try {
                CompoundTag entry = new CompoundTag();
                entry.putString("Dimension", key.substring(0, separator));
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putInt("Charge", amount);
                entries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("Generators", entries);
        ListTag fuelEntries = new ListTag();
        dieselFuel.forEach((key, amount) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0) return;
            try {
                CompoundTag entry = new CompoundTag();
                entry.putString("Dimension", key.substring(0, separator));
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putInt("Amount", amount);
                fuelEntries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("DieselFuel", fuelEntries);
        ListTag machineEntries = new ListTag();
        machineEnergy.forEach((key, amount) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0 || amount <= 0) return;
            try {
                CompoundTag entry = new CompoundTag();
                entry.putString("Dimension", key.substring(0, separator));
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putInt("Energy", amount);
                machineEntries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("MachineEnergy", machineEntries);
        ListTag disruptedEntries = new ListTag();
        generatorDisruptions.forEach((key, until) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0 || until <= 0L) return;
            try {
                CompoundTag entry = new CompoundTag();
                entry.putString("Dimension", key.substring(0, separator));
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putLong("Until", until);
                disruptedEntries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("DisruptedGenerators", disruptedEntries);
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
        int value = Math.max(0, Math.min(MAX_STORED_ENERGY, amount));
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
        if (current == amount) charge.remove(key);
        setDirty();
        return true;
    }

    public int getMachineEnergy(ServerLevel level, long position) {
        return machineEnergy.getOrDefault(key(level, position), 0);
    }

    public void addMachineEnergy(ServerLevel level, long position, int amount, int capacity) {
        if (amount <= 0 || capacity <= 0) return;
        String key = key(level, position);
        int current = machineEnergy.getOrDefault(key, 0);
        int updated = (int) Math.min(Math.min(MAX_MACHINE_ENERGY, capacity), (long) current + amount);
        if (updated != current) {
            machineEnergy.put(key, updated);
            setDirty();
        }
    }

    public boolean consumeMachineEnergy(ServerLevel level, long position, int amount) {
        if (amount <= 0) return false;
        String key = key(level, position);
        int current = machineEnergy.getOrDefault(key, 0);
        if (current < amount) return false;
        if (current == amount) machineEnergy.remove(key);
        else machineEnergy.put(key, current - amount);
        setDirty();
        return true;
    }

    public void removeMachineEnergy(ServerLevel level, long position) {
        if (machineEnergy.remove(key(level, position)) != null) setDirty();
    }

    public boolean isGeneratorDisrupted(ServerLevel level, long position) {
        String key = key(level, position);
        Long until = generatorDisruptions.get(key);
        if (until == null) return false;
        if (level.getGameTime() >= until) {
            generatorDisruptions.remove(key);
            setDirty();
            return false;
        }
        return true;
    }

    public void disruptGenerator(ServerLevel level, long position, long durationTicks) {
        if (durationTicks <= 0L) return;
        String key = key(level, position);
        long until = level.getGameTime() + durationTicks;
        if (until > generatorDisruptions.getOrDefault(key, 0L)) {
            generatorDisruptions.put(key, until);
            setDirty();
        }
    }

    public int getDieselFuel(ServerLevel level, long position) {
        return dieselFuel.getOrDefault(key(level, position), 0);
    }

    public int addDieselFuel(ServerLevel level, long position, int amount) {
        if (amount <= 0) return 0;
        String key = key(level, position);
        int current = dieselFuel.getOrDefault(key, 0);
        int inserted = Math.min(amount, MAX_DIESEL_FUEL - current);
        if (inserted > 0) {
            dieselFuel.put(key, current + inserted);
            setDirty();
        }
        return inserted;
    }

    public boolean consumeDieselFuel(ServerLevel level, long position) {
        String key = key(level, position);
        int current = dieselFuel.getOrDefault(key, 0);
        if (current <= 0) return false;
        if (current == 1) dieselFuel.remove(key);
        else dieselFuel.put(key, current - 1);
        setDirty();
        return true;
    }

    public void remove(ServerLevel level, long position) {
        boolean changed = charge.remove(key(level, position)) != null;
        changed |= dieselFuel.remove(key(level, position)) != null;
        changed |= generatorDisruptions.remove(key(level, position)) != null;
        changed |= machineEnergy.remove(key(level, position)) != null;
        if (changed) setDirty();
    }
}
