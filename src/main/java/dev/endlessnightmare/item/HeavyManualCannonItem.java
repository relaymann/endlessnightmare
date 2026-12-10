package dev.endlessnightmare.item;

import net.minecraft.world.item.Item;

public final class HeavyManualCannonItem extends ManualCannonItem {
    public HeavyManualCannonItem(Item.Properties properties) { super(properties); }
    @Override protected double range() { return 40.0D; }
    @Override protected double blastRadius() { return 4.5D; }
    @Override protected float baseDamage() { return 34.0F; }
    @Override protected int cooldown() { return 100; }
}