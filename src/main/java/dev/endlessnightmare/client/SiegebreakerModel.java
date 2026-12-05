package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class SiegebreakerModel extends GeoModel<SiegebreakerEntity> {
    @Override
    public ResourceLocation getModelResource(SiegebreakerEntity animatable) {
        String type = animatable.getPersistentData().getString("EndlessBossType").toLowerCase(java.util.Locale.ROOT);
        String model = switch (type) {
            case "harbringer" -> "harbinger";
            case "bastion" -> "bastion";
            case "ravager" -> "ravager";
            case "breacher" -> "breacher";
            case "hunter" -> "hunter";
            case "warden" -> "warden";
            default -> "siegebreaker";
        };
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "geo/" + model + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(SiegebreakerEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "textures/entity/siegebreaker.png");
    }

    @Override
    public ResourceLocation getAnimationResource(SiegebreakerEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "animations/siegebreaker.animation.json");
    }
}