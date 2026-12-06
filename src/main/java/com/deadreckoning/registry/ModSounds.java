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

    public static final RegistryObject<SoundEvent> INTRO_NARRATION = reg("intro_narration");
    public static final RegistryObject<SoundEvent> INTRO_BRIEFING = reg("intro_briefing");
    public static final RegistryObject<SoundEvent> CASSETTE_01 = reg("cassette_01");
    public static final RegistryObject<SoundEvent> CASSETTE_02 = reg("cassette_02");
    public static final RegistryObject<SoundEvent> CASSETTE_03 = reg("cassette_03");
    public static final RegistryObject<SoundEvent> CASSETTE_04 = reg("cassette_04");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(DeadReckoningMod.id(name)));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
