package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.registry.ModBlocks;
import dev.endlessnightmare.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

public final class AmmoSupplyData extends SavedData {
    public static final int STANDARD = 0;
    public static final int ARMOR_PIERCING = 1;
    public static final int EXPLOSIVE = 2;
    private static final int MAX_DEPOT_CAPACITY = 4096;
    private static final int EMERGENCY_ROUNDS = 8;
    private static final int SUPPLY_RADIUS = 32;
    private static final String DATA_NAME = EndlessNightmare.MOD_ID + "_ammunition";

    private static final class DepotStock {
        private final int[] amounts = new int[3];
        private int preferredType;
        private int total() {
            return amounts[0] + amounts[1] + amounts[2];
        }
    }

    private static final class TurretMagazine {
        private int loaded;
        private int loadedType = STANDARD;
        private int emergency = EMERGENCY_ROUNDS;
    }

    private final Map<String, DepotStock> depots = new HashMap<>();
    private final Map<String, TurretMagazine> turrets = new HashMap<>();

    private static final Factory<AmmoSupplyData> FACTORY = new Factory<>(
            AmmoSupplyData::new, AmmoSupplyData::load, null);

    public static AmmoSupplyData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static String key(ServerLevel level, BlockPos pos) {
        return level.dimension().location() + "|" + pos.asLong();
    }

    private static String dimensionPrefix(ServerLevel level) {
        return level.dimension().location() + "|";
    }

    private static int clampType(int type) {
        return Math.max(STANDARD, Math.min(EXPLOSIVE, type));
    }

    public static int typeFor(ItemStack stack) {
        if (stack.is(ModItems.STANDARD_AMMO.get())) return STANDARD;
        if (stack.is(ModItems.ARMOR_PIERCING_AMMO.get())) return ARMOR_PIERCING;
        if (stack.is(ModItems.EXPLOSIVE_AMMO.get())) return EXPLOSIVE;
        return -1;
    }

    public static String typeName(int type) {
        return switch (clampType(type)) {
            case ARMOR_PIERCING -> "Armor-Piercing";
            case EXPLOSIVE -> "Explosive";
            default -> "Standard";
        };
    }

    private static net.minecraft.world.item.Item itemFor(int type) {
        return switch (clampType(type)) {
            case ARMOR_PIERCING -> ModItems.ARMOR_PIERCING_AMMO.get();
            case EXPLOSIVE -> ModItems.EXPLOSIVE_AMMO.get();
            default -> ModItems.STANDARD_AMMO.get();
        };
    }

    private static AmmoSupplyData load(CompoundTag tag, HolderLookup.Provider registries) {
        AmmoSupplyData data = new AmmoSupplyData();
        ListTag depotEntries = tag.getList("Depots", Tag.TAG_COMPOUND);
        for (int i = 0; i < depotEntries.size(); i++) {
            CompoundTag entry = depotEntries.getCompound(i);
            String dimension = entry.getString("Dimension");
            long position = entry.getLong("Position");
            DepotStock stock = new DepotStock();
            stock.amounts[STANDARD] = Math.max(0, Math.min(MAX_DEPOT_CAPACITY, entry.getInt("Standard")));
            stock.amounts[ARMOR_PIERCING] = Math.max(0, Math.min(MAX_DEPOT_CAPACITY, entry.getInt("ArmorPiercing")));
            stock.amounts[EXPLOSIVE] = Math.max(0, Math.min(MAX_DEPOT_CAPACITY, entry.getInt("Explosive")));
            int excess = stock.total() - MAX_DEPOT_CAPACITY;
            for (int type = EXPLOSIVE; type >= STANDARD && excess > 0; type--) {
                int removed = Math.min(excess, stock.amounts[type]);
                stock.amounts[type] -= removed;
                excess -= removed;
            }
            stock.preferredType = clampType(entry.getInt("PreferredType"));
            if (stock.total() > 0) data.depots.put(dimension + "|" + position, stock);
        }

        ListTag turretEntries = tag.getList("Turrets", Tag.TAG_COMPOUND);
        for (int i = 0; i < turretEntries.size(); i++) {
            CompoundTag entry = turretEntries.getCompound(i);
            String dimension = entry.getString("Dimension");
            long position = entry.getLong("Position");
            TurretMagazine magazine = new TurretMagazine();
            magazine.loaded = Math.max(0, Math.min(128, entry.getInt("Loaded")));
            magazine.loadedType = clampType(entry.getInt("LoadedType"));
            magazine.emergency = Math.max(0, Math.min(EMERGENCY_ROUNDS, entry.contains("Emergency")
                    ? entry.getInt("Emergency") : EMERGENCY_ROUNDS));
            if (magazine.loaded > 0 || magazine.emergency != EMERGENCY_ROUNDS) {
                data.turrets.put(dimension + "|" + position, magazine);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag depotEntries = new ListTag();
        depots.forEach((key, stock) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0 || stock.total() <= 0) return;
            try {
                CompoundTag entry = new CompoundTag();
                entry.putString("Dimension", key.substring(0, separator));
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putInt("Standard", stock.amounts[STANDARD]);
                entry.putInt("ArmorPiercing", stock.amounts[ARMOR_PIERCING]);
                entry.putInt("Explosive", stock.amounts[EXPLOSIVE]);
                entry.putInt("PreferredType", stock.preferredType);
                depotEntries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("Depots", depotEntries);

        ListTag turretEntries = new ListTag();
        turrets.forEach((key, magazine) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0) return;
            try {
                CompoundTag entry = new CompoundTag();
                entry.putString("Dimension", key.substring(0, separator));
                entry.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                entry.putInt("Loaded", magazine.loaded);
                entry.putInt("LoadedType", magazine.loadedType);
                entry.putInt("Emergency", magazine.emergency);
                turretEntries.add(entry);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("Turrets", turretEntries);
        return tag;
    }

    public int addAmmo(ServerLevel level, BlockPos depot, int type, int amount) {
        if (type < STANDARD || type > EXPLOSIVE || amount <= 0) return 0;
        DepotStock stock = depots.computeIfAbsent(key(level, depot), ignored -> new DepotStock());
        int inserted = Math.min(amount, MAX_DEPOT_CAPACITY - stock.total());
        if (inserted > 0) {
            stock.amounts[type] += inserted;
            setDirty();
        }
        return inserted;
    }

    public int cyclePreferredAmmo(ServerLevel level, BlockPos depot) {
        DepotStock stock = depots.computeIfAbsent(key(level, depot), ignored -> new DepotStock());
        stock.preferredType = (stock.preferredType + 1) % 3;
        setDirty();
        return stock.preferredType;
    }

    public int getPreferredAmmo(ServerLevel level, BlockPos depot) {
        DepotStock stock = depots.get(key(level, depot));
        return stock == null ? STANDARD : stock.preferredType;
    }

    public int getDepotAmmo(ServerLevel level, BlockPos depot, int type) {
        DepotStock stock = depots.get(key(level, depot));
        return stock == null ? 0 : stock.amounts[clampType(type)];
    }

    public String getDepotStatus(ServerLevel level, BlockPos depot) {
        DepotStock stock = depots.get(key(level, depot));
        if (stock == null) {
            return "Supply Depot · empty · selected: Standard";
        }
        return "Supply Depot · Standard " + stock.amounts[STANDARD]
                + " · AP " + stock.amounts[ARMOR_PIERCING]
                + " · Explosive " + stock.amounts[EXPLOSIVE]
                + " · selected: " + typeName(stock.preferredType);
    }

    public int[] removeDepot(ServerLevel level, BlockPos depot) {
        DepotStock stock = depots.remove(key(level, depot));
        if (stock == null) return new int[3];
        setDirty();
        return stock.amounts.clone();
    }

    private TurretMagazine getTurret(ServerLevel level, BlockPos turret) {
        String key = key(level, turret);
        TurretMagazine existing = turrets.get(key);
        if (existing != null) return existing;
        TurretMagazine created = new TurretMagazine();
        turrets.put(key, created);
        setDirty();
        return created;
    }

    public int refillTurret(ServerLevel level, BlockPos turret, int magazineCapacity) {
        TurretMagazine magazine = getTurret(level, turret);
        if (magazine.loaded > 0 || magazineCapacity <= 0) return 0;

        String prefix = dimensionPrefix(level);
        String nearestKey = null;
        DepotStock nearestStock = null;
        BlockPos nearestPos = null;
        double nearestDistance = (double) SUPPLY_RADIUS * SUPPLY_RADIUS + 1.0D;
        double nearestPower = 0.0D;

        for (Map.Entry<String, DepotStock> entry : depots.entrySet()) {
            String depotKey = entry.getKey();
            if (!depotKey.startsWith(prefix)) continue;
            int separator = depotKey.lastIndexOf('|');
            if (separator <= 0) continue;

            BlockPos depot;
            try {
                depot = BlockPos.of(Long.parseLong(depotKey.substring(separator + 1)));
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!level.hasChunkAt(depot) || !level.getBlockState(depot).is(ModBlocks.AMMO_DEPOT.get())) continue;
            double distance = depot.distSqr(turret);
            if (distance > (double) SUPPLY_RADIUS * SUPPLY_RADIUS || distance >= nearestDistance) continue;

            DepotStock stock = entry.getValue();
            if (stock.amounts[stock.preferredType] <= 0) continue;
            double power = PowerNetwork.getMachineSpeedMultiplier(level, depot);
            if (power <= 0.0D) continue;

            nearestDistance = distance;
            nearestKey = depotKey;
            nearestStock = stock;
            nearestPos = depot;
            nearestPower = power;
        }

        if (nearestStock == null) return 0;
        int transferLimit = Math.max(1, (int) Math.ceil(magazineCapacity * Math.min(1.0D, nearestPower)));
        int transferred = Math.min(Math.min(magazineCapacity, transferLimit),
                nearestStock.amounts[nearestStock.preferredType]);
        if (transferred <= 0) return 0;

        nearestStock.amounts[nearestStock.preferredType] -= transferred;
        magazine.loaded = transferred;
        magazine.loadedType = nearestStock.preferredType;
        setDirty();
        return transferred;
    }

    public boolean hasTurretAmmo(ServerLevel level, BlockPos turret, int magazineCapacity) {
        TurretMagazine magazine = getTurret(level, turret);
        if (magazine.loaded <= 0) refillTurret(level, turret, magazineCapacity);
        return magazine.loaded > 0 || magazine.emergency > 0;
    }

    public int consumeTurretRound(ServerLevel level, BlockPos turret, int magazineCapacity) {
        TurretMagazine magazine = getTurret(level, turret);
        if (magazine.loaded <= 0) refillTurret(level, turret, magazineCapacity);
        if (magazine.loaded > 0) {
            magazine.loaded--;
            int type = magazine.loadedType;
            setDirty();
            return type;
        }
        if (magazine.emergency > 0) {
            magazine.emergency--;
            setDirty();
            return STANDARD;
        }
        return -1;
    }

    public String getTurretStatus(ServerLevel level, BlockPos turret) {
        TurretMagazine magazine = getTurret(level, turret);
        return "Turret ammo · " + (magazine.loaded > 0
                ? typeName(magazine.loadedType) + " magazine " + magazine.loaded
                : "magazine empty")
                + " · emergency rounds " + magazine.emergency;
    }

    public void removeTurret(ServerLevel level, BlockPos turret) {
        if (turrets.remove(key(level, turret)) != null) setDirty();
    }

    public static ItemStack createAmmoStack(int type, int amount) {
        return new ItemStack(itemFor(type), Math.max(0, amount));
    }
}
