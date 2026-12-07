package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;

public final class HollowModel extends GeoModel<HollowEntity> {
    @Override
    public ResourceLocation getModelResource(HollowEntity entity) {
        String model = entity instanceof ClimberEntity ? "hunter" : entity instanceof DisruptorEntity ? "watcher"
                : entity instanceof InfiltratorEntity ? "runner" : entity instanceof SiegeTitanEntity ? "bastion"
                : entity instanceof MimicEntity ? "hollow" : entity.isRunner() ? "runner" : "hollow";
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "geo/" + model + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(HollowEntity entity) {
        String texture = entity instanceof ClimberEntity ? "hunter" : entity instanceof DisruptorEntity ? "watcher"
                : entity instanceof InfiltratorEntity ? "runner" : entity instanceof SiegeTitanEntity ? "bastion"
                : entity instanceof MimicEntity ? "hollow" : entity.isRunner() ? "runner" : "hollow";
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "textures/entity/" + texture + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(HollowEntity entity) {
        String animation = entity instanceof SiegeTitanEntity ? "siegebreaker" : "hollow";
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "animations/" + animation + ".animation.json");
    }

    @Override
    public void setCustomAnimations(HollowEntity entity, long instanceId, AnimationState animationState) {
        super.setCustomAnimations(entity, instanceId, animationState);
        if (animationState == null) return;
        EntityModelData modelData = (EntityModelData) animationState.getExtraData().get(DataTickets.ENTITY_MODEL_DATA);
        var head = getAnimationProcessor().getBone("head");
        if (head != null && modelData != null) {
            head.setRotX(modelData.headPitch() * Mth.DEG_TO_RAD);
            head.setRotY(modelData.netHeadYaw() * Mth.DEG_TO_RAD);
        }
    }
}
