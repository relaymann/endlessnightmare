package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.HollowEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class HollowModel extends GeoModel<HollowEntity> {
    @Override
    public ResourceLocation getModelResource(HollowEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, animatable.getPersistentData().getBoolean("EndlessRunner") ? "geo/runner.geo.json" : "geo/hollow.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(HollowEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "textures/entity/hollow.png");
    }

    @Override
    public ResourceLocation getAnimationResource(HollowEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "animations/hollow.animation.json");
    }
}