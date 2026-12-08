package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.WatcherEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;
import net.minecraft.util.Mth;

public final class WatcherModel extends GeoModel<WatcherEntity> {
    @Override
    public ResourceLocation getModelResource(WatcherEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "geo/watcher.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(WatcherEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "textures/entity/watcher.png");
    }

    @Override
    public ResourceLocation getAnimationResource(WatcherEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "animations/creatures.animation.json");
    }
    @Override
    public void setCustomAnimations(WatcherEntity animatable, long instanceId, AnimationState animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        if (animationState == null) return;
        EntityModelData modelData = (EntityModelData) animationState.getExtraData().get(DataTickets.ENTITY_MODEL_DATA);
        var head = getAnimationProcessor().getBone("head");
        if (head != null && modelData != null) {
            head.setRotX(modelData.headPitch() * Mth.DEG_TO_RAD);
            head.setRotY(modelData.netHeadYaw() * Mth.DEG_TO_RAD);
        }
    }

}
