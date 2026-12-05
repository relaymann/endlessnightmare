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
        AttributeSupplier.Builder attributes = Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
        event.put(ModEntities.WATCHER.get(), attributes.build());
    }
}
