package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;
import net.minecraft.util.Mth;

public final class SiegebreakerModel extends GeoModel<SiegebreakerEntity> {
    private static String variant(SiegebreakerEntity entity) {
        String type = entity.getEncounterType().toLowerCase(java.util.Locale.ROOT);
        return switch (type) {
            case "harbinger", "bastion", "ravager", "breacher", "hunter", "warden" -> type;
            default -> "siegebreaker";
        };
    }

    @Override
    public ResourceLocation getModelResource(SiegebreakerEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID,
                "geo/" + variant(animatable) + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(SiegebreakerEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID,
                "textures/entity/" + variant(animatable) + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(SiegebreakerEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, "animations/" + animatable.animationKeyForModel() + ".animation.json");
    }
    @Override
    public void setCustomAnimations(SiegebreakerEntity animatable, long instanceId, AnimationState animationState) {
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