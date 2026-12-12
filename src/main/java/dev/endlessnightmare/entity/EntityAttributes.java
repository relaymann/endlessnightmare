package dev.endlessnightmare.entity;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class EntityAttributes {
    private EntityAttributes() {
    }

    @SubscribeEvent
    public static void register(EntityAttributeCreationEvent event) {
        AttributeSupplier.Builder watcher = Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D).add(Attributes.MOVEMENT_SPEED, 0.16D).add(Attributes.FOLLOW_RANGE, 32.0D);
        AttributeSupplier.Builder hollow = Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12.0D).add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D).add(Attributes.FOLLOW_RANGE, 24.0D);
        AttributeSupplier.Builder siege = Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D).add(Attributes.MOVEMENT_SPEED, 0.20D)
                .add(Attributes.ATTACK_DAMAGE, 3.5D).add(Attributes.FOLLOW_RANGE, 32.0D);
        event.put(ModEntities.HEROBRINE.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20.0D)\n                .add(Attributes.MOVEMENT_SPEED, 0.22D).add(Attributes.FOLLOW_RANGE, 40.0D).build());\n        event.put(ModEntities.WATCHER.get(), watcher.build());
        event.put(ModEntities.HOLLOW.get(), hollow.build());
        event.put(ModEntities.SIEGEBREAKER.get(), siege.build());
        event.put(ModEntities.CLIMBER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D).add(Attributes.ATTACK_DAMAGE, 3.0D).add(Attributes.FOLLOW_RANGE, 36.0D).build());
        event.put(ModEntities.DISRUPTOR.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 28.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.19D).add(Attributes.ATTACK_DAMAGE, 2.5D).add(Attributes.FOLLOW_RANGE, 32.0D).build());
        event.put(ModEntities.INFILTRATOR.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.31D).add(Attributes.ATTACK_DAMAGE, 2.5D).add(Attributes.FOLLOW_RANGE, 32.0D).build());
        event.put(ModEntities.SIEGE_TITAN.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 260.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.16D).add(Attributes.ATTACK_DAMAGE, 12.0D).add(Attributes.FOLLOW_RANGE, 48.0D).build());
        event.put(ModEntities.MIMIC.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D).add(Attributes.ATTACK_DAMAGE, 5.0D).add(Attributes.FOLLOW_RANGE, 24.0D).build());
    }
}
