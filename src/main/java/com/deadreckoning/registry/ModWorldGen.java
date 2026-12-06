package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.world.AbyssCanyonChunkGenerator;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModWorldGen {
    public static final ResourceKey<Level> ABYSS_CANYON_LEVEL =
            ResourceKey.create(Registries.DIMENSION, DeadReckoningMod.id("abyss_canyon"));

    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<Codec<AbyssCanyonChunkGenerator>> ABYSS_CANYON_GENERATOR =
            CHUNK_GENERATORS.register("abyss_canyon", () -> AbyssCanyonChunkGenerator.CODEC);

    private ModWorldGen() {
    }

    public static void register(IEventBus eventBus) {
        CHUNK_GENERATORS.register(eventBus);
    }
}
