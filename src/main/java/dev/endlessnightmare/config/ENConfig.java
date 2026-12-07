package dev.endlessnightmare.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ENConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue BASE_PLACEMENT_MINUTES;
    public static final ModConfigSpec.IntValue PREPARATION_MINUTES;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_HOSTILES;
    public static final ModConfigSpec.DoubleValue STRAY_ENCOUNTER_CHANCE;
    public static final ModConfigSpec.DoubleValue MACHINE_GUN_TURRET_PRICE;
    public static final ModConfigSpec.DoubleValue CORE_REPAIR_PRICE;
    public static final ModConfigSpec.DoubleValue STRAY_ATTACK_CHANCE;
    public static final ModConfigSpec.DoubleValue REINFORCED_WALL_PRICE;
    public static final ModConfigSpec.DoubleValue SPIKE_TRAP_PRICE;
    public static final ModConfigSpec.DoubleValue SNIPER_TURRET_PRICE;
    public static final ModConfigSpec.DoubleValue CANNON_TURRET_PRICE;
    public static final ModConfigSpec.DoubleValue MANUAL_CANNON_PRICE;
    public static final ModConfigSpec.DoubleValue TURRET_UPGRADE_PRICE;
    public static final ModConfigSpec.DoubleValue POWER_GENERATOR_PRICE;
    public static final ModConfigSpec.DoubleValue POWER_CABLE_PRICE;
    public static final ModConfigSpec.DoubleValue ELECTRIC_FENCE_PRICE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("gameplay");
        BASE_PLACEMENT_MINUTES = builder.defineInRange("basePlacementMinutes", 30, 1, 120);
        PREPARATION_MINUTES = builder.defineInRange("preparationMinutes", 15, 1, 60);
        MAX_ACTIVE_HOSTILES = builder.defineInRange("maxActiveHostiles", 12, 1, 24);
        STRAY_ENCOUNTER_CHANCE = builder.defineInRange("strayEncounterChance", 0.18D, 0.0D, 1.0D);
        MACHINE_GUN_TURRET_PRICE = builder.defineInRange("machineGunTurretPrice", 5.0D, 1.0D, 10000.0D);
        CORE_REPAIR_PRICE = builder.defineInRange("coreRepairPrice", 1.0D, 0.1D, 10000.0D);
        STRAY_ATTACK_CHANCE = builder.defineInRange("strayAttackChance", 0.08D, 0.0D, 1.0D);
        REINFORCED_WALL_PRICE = builder.defineInRange("reinforcedWallPrice", 2.0D, 0.1D, 10000.0D);
        SPIKE_TRAP_PRICE = builder.defineInRange("spikeTrapPrice", 3.0D, 0.1D, 10000.0D);
        SNIPER_TURRET_PRICE = builder.defineInRange("sniperTurretPrice", 12.0D, 0.1D, 10000.0D);
        CANNON_TURRET_PRICE = builder.defineInRange("cannonTurretPrice", 10.0D, 0.1D, 10000.0D);
        MANUAL_CANNON_PRICE = builder.defineInRange("manualCannonPrice", 15.0D, 0.1D, 10000.0D);
        TURRET_UPGRADE_PRICE = builder.defineInRange("turretUpgradePrice", 10.0D, 0.1D, 10000.0D);
        POWER_GENERATOR_PRICE = builder.defineInRange("powerGeneratorPrice", 20.0D, 0.1D, 10000.0D);
        POWER_CABLE_PRICE = builder.defineInRange("powerCablePrice", 0.25D, 0.1D, 10000.0D);
        ELECTRIC_FENCE_PRICE = builder.defineInRange("electricFencePrice", 4.0D, 0.1D, 10000.0D);
        builder.pop();

        SPEC = builder.build();
    }

    private ENConfig() {
    }
}
