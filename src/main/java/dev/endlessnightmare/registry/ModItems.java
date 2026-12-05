package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.item.BaseCoreItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, EndlessNightmare.MOD_ID);
    public static final Supplier<Item> BASE_CORE = ITEMS.register("base_core", () ->
            new BaseCoreItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
