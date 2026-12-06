package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<SoundEvent> INTRO_NARRATION = SOUND_EVENTS.register(
            "intro_narration",
            () -> SoundEvent.createVariableRangeEvent(DeadReckoningMod.id("intro_narration"))
    );

    private ModSounds() {
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
