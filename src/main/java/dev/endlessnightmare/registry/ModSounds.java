package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, EndlessNightmare.MOD_ID);
    private static final Map<String, Supplier<SoundEvent>> SOUNDS = new HashMap<>();
    static {
        for (String creature : List.of("hollow", "runner", "climber", "disruptor", "infiltrator", "mimic", "siege_titan", "siegebreaker", "watcher", "harbinger", "bastion", "ravager", "breacher", "hunter", "warden")) {
            for (String action : List.of("ambient", "step", "hurt", "death", "attack", "detect", "breach")) {
                String name = creature + "_" + action;
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EndlessNightmare.MOD_ID, name);
                SOUNDS.put(name, SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id)));
            }
        }
    }
    public static Supplier<SoundEvent> WATCHER_AMBIENT = SOUNDS.get("watcher_ambient");
    public static Supplier<SoundEvent> WATCHER_STEP = SOUNDS.get("watcher_step");
    public static Supplier<SoundEvent> WATCHER_HURT = SOUNDS.get("watcher_hurt");
    public static Supplier<SoundEvent> WATCHER_DEATH = SOUNDS.get("watcher_death");
    public static Supplier<SoundEvent> WATCHER_ATTACK = SOUNDS.get("watcher_attack");
    public static Supplier<SoundEvent> WATCHER_DETECT = SOUNDS.get("watcher_detect");
    public static SoundEvent get(String creature, String action) {
        Supplier<SoundEvent> sound = SOUNDS.get(creature + "_" + action);
        if (sound == null) sound = SOUNDS.get("hollow_" + action);
        if (sound == null) sound = SOUNDS.get("hollow_ambient");
        return sound.get();
    }
    private ModSounds() {}
}
