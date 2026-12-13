package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.item.BaseCoreItem;
import dev.endlessnightmare.item.ManualCannonItem;
import dev.endlessnightmare.item.HeavyManualCannonItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, EndlessNightmare.MOD_ID);
    public static final Supplier<Item> BASE_CORE = ITEMS.register("base_core", () ->
            new BaseCoreItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> SHOP_TERMINAL = ITEMS.register("shop_terminal", () ->
            new BlockItem(ModBlocks.SHOP_TERMINAL.get(), new Item.Properties()));
    public static final Supplier<Item> MACHINE_GUN_TURRET = ITEMS.register("machine_gun_turret", () ->
            new BlockItem(ModBlocks.MACHINE_GUN_TURRET.get(), new Item.Properties()));
    public static final Supplier<Item> SNIPER_TURRET = ITEMS.register("sniper_turret", () ->
            new BlockItem(ModBlocks.SNIPER_TURRET.get(), new Item.Properties()));
    public static final Supplier<Item> CANNON_TURRET = ITEMS.register("cannon_turret", () ->
            new BlockItem(ModBlocks.CANNON_TURRET.get(), new Item.Properties()));
    public static final Supplier<Item> MANUAL_CANNON = ITEMS.register("manual_cannon", () ->
            new ManualCannonItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> HEAVY_MANUAL_CANNON = ITEMS.register("heavy_manual_cannon", () ->
            new HeavyManualCannonItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> REINFORCED_WALL = ITEMS.register("reinforced_wall", () ->
            new BlockItem(ModBlocks.REINFORCED_WALL.get(), new Item.Properties()));
    public static final Supplier<Item> SPIKE_TRAP = ITEMS.register("spike_trap", () ->
            new BlockItem(ModBlocks.SPIKE_TRAP.get(), new Item.Properties()));
    public static final Supplier<Item> POWER_GENERATOR = ITEMS.register("power_generator", () ->
            new BlockItem(ModBlocks.POWER_GENERATOR.get(), new Item.Properties()));
    public static final Supplier<Item> POWER_CABLE = ITEMS.register("power_cable", () ->
            new BlockItem(ModBlocks.POWER_CABLE.get(), new Item.Properties()));
    public static final Supplier<Item> ELECTRIC_FENCE = ITEMS.register("electric_fence", () ->
            new BlockItem(ModBlocks.ELECTRIC_FENCE.get(), new Item.Properties()));
    public static final Supplier<Item> RESEARCH_STATION = ITEMS.register("research_station", () ->
            new BlockItem(ModBlocks.RESEARCH_STATION.get(), new Item.Properties()));
    public static final Supplier<Item> RESEARCH_TABLE = ITEMS.register("research_table", () ->
            new BlockItem(ModBlocks.RESEARCH_TABLE.get(), new Item.Properties()));
    public static final Supplier<Item> ADVANCED_GENERATOR = ITEMS.register("advanced_generator", () ->
            new BlockItem(ModBlocks.ADVANCED_GENERATOR.get(), new Item.Properties()));
    public static final Supplier<Item> HEAVY_TURRET = ITEMS.register("heavy_turret", () ->
            new BlockItem(ModBlocks.HEAVY_TURRET.get(), new Item.Properties()));

    public static final Supplier<Item> JUNCTION_BOX = ITEMS.register("junction_box", () -> new BlockItem(ModBlocks.JUNCTION_BOX.get(), new Item.Properties()));
    public static final Supplier<Item> TRANSFORMER = ITEMS.register("transformer", () -> new BlockItem(ModBlocks.TRANSFORMER.get(), new Item.Properties()));
    public static final Supplier<Item> POWER_SWITCH = ITEMS.register("power_switch", () -> new BlockItem(ModBlocks.POWER_SWITCH.get(), new Item.Properties()));
    public static final Supplier<Item> BATTERY_BANK = ITEMS.register("battery_bank", () -> new BlockItem(ModBlocks.BATTERY_BANK.get(), new Item.Properties()));
    public static final Supplier<Item> LARGE_BATTERY_BANK = ITEMS.register("large_battery_bank", () -> new BlockItem(ModBlocks.LARGE_BATTERY_BANK.get(), new Item.Properties()));
    public static final Supplier<Item> CAPACITOR = ITEMS.register("capacitor", () -> new BlockItem(ModBlocks.CAPACITOR.get(), new Item.Properties()));
    public static final Supplier<Item> DIESEL_BACKUP_GENERATOR = ITEMS.register("diesel_backup_generator", () -> new BlockItem(ModBlocks.DIESEL_BACKUP_GENERATOR.get(), new Item.Properties()));
    public static final Supplier<Item> ELECTRICAL_BACKUP_GENERATOR = ITEMS.register("electrical_backup_generator", () -> new BlockItem(ModBlocks.ELECTRICAL_BACKUP_GENERATOR.get(), new Item.Properties()));
    public static final Supplier<Item> DIESEL_FUEL = ITEMS.register("diesel_fuel", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> AMMO_DEPOT = ITEMS.register("ammo_depot", () ->
            new BlockItem(ModBlocks.AMMO_DEPOT.get(), new Item.Properties()));
    public static final Supplier<Item> ARC_EMITTER = ITEMS.register("arc_emitter", () ->
            new BlockItem(ModBlocks.ARC_EMITTER.get(), new Item.Properties()));
    public static final Supplier<Item> STANDARD_AMMO = ITEMS.register("standard_ammo", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> ARMOR_PIERCING_AMMO = ITEMS.register("armor_piercing_ammo", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> EXPLOSIVE_AMMO = ITEMS.register("explosive_ammo", () -> new Item(new Item.Properties()));

    private ModItems() {
    }
}
