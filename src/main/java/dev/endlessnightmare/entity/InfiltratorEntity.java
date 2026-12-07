package dev.endlessnightmare.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public final class InfiltratorEntity extends HollowEntity {
    public InfiltratorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }
}
