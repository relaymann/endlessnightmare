package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.block.entity.DefenseBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class DefenseBlockModel extends GeoModel<DefenseBlockEntity> {
    private ResourceLocation model(DefenseBlockEntity entity) {
        String name = BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).getPath();
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "geo/block/" + name + ".geo.json");
    }

    @Override
    public ResourceLocation getModelResource(DefenseBlockEntity animatable) {
        return model(animatable);
    }

    @Override
    public ResourceLocation getTextureResource(DefenseBlockEntity animatable) {
        String name = BuiltInRegistries.BLOCK.getKey(animatable.getBlockState().getBlock()).getPath();
        String texture = switch (name) {
            case "base_core" -> "crying_obsidian";
            case "shop_terminal" -> "smithing_table_side";
            case "machine_gun_turret" -> "dispenser_front";
            case "sniper_turret" -> "observer_front";
            case "cannon_turret" -> "blast_furnace_front";
            case "reinforced_wall" -> "reinforced_deepslate";
            case "spike_trap" -> "iron_block";
            case "power_generator" -> "redstone_lamp";
            case "electric_fence" -> "iron_bars";
            case "research_station" -> "redstone_lamp";
            case "research_table" -> "smithing_table_side";
            case "advanced_generator" -> "blast_furnace_front";
            case "heavy_turret" -> "dispenser_front";
            default -> "iron_block";
        };
        return ResourceLocation.withDefaultNamespace("textures/block/" + texture + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(DefenseBlockEntity animatable) {
        String name = BuiltInRegistries.BLOCK.getKey(animatable.getBlockState().getBlock()).getPath();
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "animations/block/" + name + ".animation.json");
    }
}
