package dev.endlessnightmare.game;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

import java.util.List;
import java.util.Locale;

public final class ResearchMenuService {
    public record Technology(String key, String category, String name, double cost, String description,
                             String prerequisite) {
        public Technology(String key, String category, String name, double cost, String description) {
            this(key, category, name, cost, description, "");
        }
    }

    public static final List<Technology> TECHNOLOGIES = List.of(
            new Technology("reinforced_ammo", "weaponry", "Reinforced Ammunition", 30, "Manual Cannon damage increased by 25%."),
            new Technology("armor_piercing_ammo", "weaponry", "Armor-Piercing Ammunition", 90, "Unlocks armor-piercing rounds for automated turrets.", "reinforced_ammo"),
            new Technology("explosive_ammo", "weaponry", "Explosive Ammunition", 140, "Unlocks explosive rounds and area damage for automated turrets.", "reinforced_ammo"),
            new Technology("heavy_manned_weaponry", "weaponry", "Heavy Manned-Weaponry", 75, "Unlocks the Heavy Manual Cannon: slower firing, higher damage."),
            new Technology("heavy_weaponry", "weaponry", "Heavy Weaponry", 450, "Heavy Manual Cannon damage increased by 20%.", "heavy_manned_weaponry"),
            new Technology("advanced_ballistics", "weaponry", "Advanced Ballistics", 1100, "Manual Cannon damage increased by 15%.", "heavy_weaponry"),
            new Technology("improved_targeting", "turrets", "Improved Targeting", 200, "Automated turret range increased by 20% and damage by 10%."),
            new Technology("heavy_turrets", "turrets", "Heavy Turrets", 600, "Unlocks the Heavy Turret platform.", "improved_targeting"),
            new Technology("advanced_turrets", "turrets", "Advanced Turrets", 1500, "Unlocks the powered Arc Emitter defense machine.", "heavy_turrets"),
            new Technology("power_distribution", "machines", "Power Distribution", 25, "Unlocks Junction Boxes, Transformers, and Power Switches."),
            new Technology("battery_storage", "machines", "Battery Storage", 25, "Unlocks Battery Banks and Capacitors."),
            new Technology("large_battery_storage", "machines", "Large Battery Storage", 40, "Unlocks Large Battery Banks.", "battery_storage"),
            new Technology("battery_efficiency", "machines", "Battery Optimization", 300, "Battery capacity increased by 50%; charge and discharge rates increased by 25%.", "battery_storage"),
            new Technology("diesel_backup", "machines", "Diesel Backup Systems", 50, "Unlocks fuel-powered emergency generators."),
            new Technology("electrical_backup", "machines", "Electrical Backup Systems", 70, "Unlocks rechargeable emergency generators."),
            new Technology("emergency_power_management", "machines", "Emergency Power Management", 650, "Emergency storage output increased and diesel fuel lasts 50% longer.", "electrical_backup"),
            new Technology("industrial_power", "machines", "Industrial Power", 250, "Generator output increased by 10%."),
            new Technology("advanced_generators", "machines", "Advanced Generators", 750, "Unlocks high-output 3,000 W generators.", "industrial_power"),
            new Technology("generator_efficiency", "machines", "Generator Efficiency", 350, "Generator output increased by an additional 15%.", "industrial_power"),
            new Technology("experimental_machinery", "machines", "Experimental Machinery", 1800, "Arc Emitter range and damage increased.", "advanced_generators")
    );

    private ResearchMenuService() {}

    public static int open(ServerPlayer player) { return showCategory(player, "weaponry"); }

    public static int showCategory(ServerPlayer player, String category) {
        String selected = category.equals("turrets") || category.equals("machines") ? category : "weaponry";
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, user) -> new ResearchMenu(id, inventory, selected),
                Component.literal("Research Table")), buffer -> buffer.writeUtf(selected));
        return 1;
    }

    public static int purchase(ServerPlayer player, String key) {
        Technology selected = TECHNOLOGIES.stream().filter(technology -> technology.key().equals(key)).findFirst().orElse(null);
        if (selected == null) {
            player.sendSystemMessage(Component.literal("Unknown research technology."));
            return 0;
        }
        if (player.serverLevel() != player.serverLevel().getServer().overworld()) {
            player.sendSystemMessage(Component.literal("Research can only be completed at a Research Table in the Overworld."));
            return 0;
        }
        net.minecraft.core.BlockPos playerPos = player.blockPosition();
        boolean nearResearchTable = false;
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
                playerPos.offset(-6, -4, -6), playerPos.offset(6, 4, 6))) {
            if (player.serverLevel().getBlockState(pos).is(dev.endlessnightmare.registry.ModBlocks.RESEARCH_TABLE.get())) {
                nearResearchTable = true;
                break;
            }
        }
        if (!nearResearchTable) {
            player.sendSystemMessage(Component.literal("Stand beside a Research Table to complete research."));
            return 0;
        }
        EndlessWorldData data = EndlessWorldData.get(player.serverLevel());
        if (data.hasResearch(player.getUUID(), key)) {
            player.sendSystemMessage(Component.literal("That technology is already researched."));
            return 0;
        }
        if (!selected.prerequisite().isEmpty()
                && !data.hasResearch(player.getUUID(), selected.prerequisite())) {
            String prerequisiteName = TECHNOLOGIES.stream()
                    .filter(technology -> technology.key().equals(selected.prerequisite()))
                    .map(Technology::name).findFirst().orElse(selected.prerequisite());
            player.sendSystemMessage(Component.literal("Research prerequisite required: " + prerequisiteName + "."));
            return 0;
        }
        if (!data.spendResearchPoints(player.getUUID(), selected.cost())) {
            player.sendSystemMessage(Component.literal(String.format(Locale.ROOT,
                    "Not enough RP. %s costs %.0f RP; you have %.1f RP.", selected.name(), selected.cost(),
                    data.getResearchPoints(player.getUUID()))));
            return 0;
        }
        data.unlockResearch(player.getUUID(), key);
        player.sendSystemMessage(Component.literal(selected.name() + " researched."));
        return 1;
    }
}
