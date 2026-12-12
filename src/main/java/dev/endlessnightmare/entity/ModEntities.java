package dev.endlessnightmare.entity;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, EndlessNightmare.MOD_ID);
    public static final Supplier<EntityType<WatcherEntity>> WATCHER = ENTITY_TYPES.register("watcher", () ->
            EntityType.Builder.of(WatcherEntity::new, MobCategory.MONSTER).sized(0.6F, 2.1F).clientTrackingRange(8).build("watcher"));
    public static final Supplier<EntityType<HollowEntity>> HOLLOW = ENTITY_TYPES.register("hollow", () ->
            EntityType.Builder.of(HollowEntity::new, MobCategory.MONSTER).sized(0.7F, 2.0F).clientTrackingRange(8).build("hollow"));
    public static final Supplier<EntityType<SiegebreakerEntity>> SIEGEBREAKER = ENTITY_TYPES.register("siegebreaker", () ->
            EntityType.Builder.of(SiegebreakerEntity::new, MobCategory.MONSTER).sized(0.85F, 2.2F).clientTrackingRange(8).build("siegebreaker"));
    public static final Supplier<EntityType<ClimberEntity>> CLIMBER = ENTITY_TYPES.register("climber", () ->
            EntityType.Builder.of(ClimberEntity::new, MobCategory.MONSTER).sized(0.65F, 1.95F).clientTrackingRange(8).build("climber"));
    public static final Supplier<EntityType<DisruptorEntity>> DISRUPTOR = ENTITY_TYPES.register("disruptor", () ->
            EntityType.Builder.of(DisruptorEntity::new, MobCategory.MONSTER).sized(0.75F, 2.0F).clientTrackingRange(8).build("disruptor"));
    public static final Supplier<EntityType<InfiltratorEntity>> INFILTRATOR = ENTITY_TYPES.register("infiltrator", () ->
            EntityType.Builder.of(InfiltratorEntity::new, MobCategory.MONSTER).sized(0.48F, 1.05F).clientTrackingRange(8).build("infiltrator"));
    public static final Supplier<EntityType<SiegeTitanEntity>> SIEGE_TITAN = ENTITY_TYPES.register("siege_titan", () ->
            EntityType.Builder.of(SiegeTitanEntity::new, MobCategory.MONSTER).sized(1.9F, 3.4F).clientTrackingRange(10).build("siege_titan"));
    public static final Supplier<EntityType<MimicEntity>> MIMIC = ENTITY_TYPES.register("mimic", () ->
            EntityType.Builder.of(MimicEntity::new, MobCategory.MONSTER).sized(0.7F, 1.9F).clientTrackingRange(8).build("mimic"));
    public static final Supplier<EntityType<HerobrineEntity>> HEROBRINE = ENTITY_TYPES.register("herobrine", () ->
            EntityType.Builder.of(HerobrineEntity::new, MobCategory.MONSTER).sized(0.6F, 1.95F).clientTrackingRange(8).build("herobrine"));

    private ModEntities() {
    }
}
