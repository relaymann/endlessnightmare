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

    private ModEntities() {
    }
}
