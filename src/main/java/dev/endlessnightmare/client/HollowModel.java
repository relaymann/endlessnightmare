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
    private static String variant(HollowEntity entity) {
        if (entity instanceof ClimberEntity) return "climber";
        if (entity instanceof DisruptorEntity) return "disruptor";
        if (entity instanceof InfiltratorEntity) return "infiltrator";
        if (entity instanceof SiegeTitanEntity) return "siege_titan";
        if (entity instanceof MimicEntity) return "mimic";
        return entity.isRunner() ? "runner" : "hollow";
    }

    private static String texture(HollowEntity entity) {
        if (entity instanceof ClimberEntity) return "hunter";
        if (entity instanceof DisruptorEntity) return "watcher";
        if (entity instanceof InfiltratorEntity) return "runner";
        if (entity instanceof SiegeTitanEntity) return "bastion";
        if (entity instanceof MimicEntity) return "hollow";
        return entity.isRunner() ? "runner" : "hollow";
    }

    @Override
    public ResourceLocation getModelResource(HollowEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "geo/" + variant(entity) + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(HollowEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "textures/entity/" + texture(entity) + ".png");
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
