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

    // v2.6.0 — Voiced Russian Ending Lore Cutscene (8 scenes, calm tired masculine narrator)
    public static final RegistryObject<SoundEvent> ENDING_01 = reg("ending_01");
    public static final RegistryObject<SoundEvent> ENDING_02 = reg("ending_02");
    public static final RegistryObject<SoundEvent> ENDING_03 = reg("ending_03");
    public static final RegistryObject<SoundEvent> ENDING_04 = reg("ending_04");
    public static final RegistryObject<SoundEvent> ENDING_05 = reg("ending_05");
    public static final RegistryObject<SoundEvent> ENDING_06 = reg("ending_06");
    public static final RegistryObject<SoundEvent> ENDING_07 = reg("ending_07");
    public static final RegistryObject<SoundEvent> ENDING_08 = reg("ending_08");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(DeadReckoningMod.id(name)));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
