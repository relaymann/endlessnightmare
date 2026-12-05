package dev.endlessnightmare.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ENConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue BASE_PLACEMENT_MINUTES;
    public static final ModConfigSpec.IntValue PREPARATION_MINUTES;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_HOSTILES;
    public static final ModConfigSpec.DoubleValue STRAY_ENCOUNTER_CHANCE;
    public static final ModConfigSpec.DoubleValue MACHINE_GUN_TURRET_PRICE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("gameplay");
        BASE_PLACEMENT_MINUTES = builder.defineInRange("basePlacementMinutes", 30, 1, 120);
        PREPARATION_MINUTES = builder.defineInRange("preparationMinutes", 15, 1, 60);
        MAX_ACTIVE_HOSTILES = builder.defineInRange("maxActiveHostiles", 12, 1, 64);
        STRAY_ENCOUNTER_CHANCE = builder.defineInRange("strayEncounterChance", 0.18D, 0.0D, 1.0D);
        MACHINE_GUN_TURRET_PRICE = builder.defineInRange("machineGunTurretPrice", 25.0D, 1.0D, 10000.0D);
        builder.pop();

        SPEC = builder.build();
    }

    private ENConfig() {
    }
}
