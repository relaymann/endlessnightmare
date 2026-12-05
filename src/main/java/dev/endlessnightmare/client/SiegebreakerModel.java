package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class SiegebreakerModel extends GeoModel<SiegebreakerEntity> {
    @Override
    public ResourceLocation getModelResource(SiegebreakerEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "geo/siegebreaker.geo.json");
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