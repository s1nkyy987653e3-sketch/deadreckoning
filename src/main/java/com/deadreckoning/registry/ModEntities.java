package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.CinderStalkerEntity;
import com.deadreckoning.entity.RailWraithEntity;
import com.deadreckoning.entity.SlagBoltEntity;
import com.deadreckoning.train.SeatEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<EntityType<SeatEntity>> SEAT = ENTITY_TYPES.register(
            "seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .build(DeadReckoningMod.id("seat").toString())
    );

    public static final RegistryObject<EntityType<CinderStalkerEntity>> CINDER_STALKER = ENTITY_TYPES.register(
            "cinder_stalker",
            () -> EntityType.Builder.<CinderStalkerEntity>of(CinderStalkerEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 1.55F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(DeadReckoningMod.id("cinder_stalker").toString())
    );

    public static final RegistryObject<EntityType<RailWraithEntity>> RAIL_WRAITH = ENTITY_TYPES.register(
            "rail_wraith",
            () -> EntityType.Builder.<RailWraithEntity>of(RailWraithEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 2.25F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build(DeadReckoningMod.id("rail_wraith").toString())
    );

    public static final RegistryObject<EntityType<SlagBoltEntity>> SLAG_BOLT = ENTITY_TYPES.register(
            "slag_bolt",
            () -> EntityType.Builder.<SlagBoltEntity>of(SlagBoltEntity::new, MobCategory.MISC)
                    .sized(0.28F, 0.28F)
                    .fireImmune()
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(DeadReckoningMod.id("slag_bolt").toString())
    );

    private ModEntities() {
    }

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }

    @SubscribeEvent
    public static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(CINDER_STALKER.get(), CinderStalkerEntity.createAttributes().build());
        event.put(RAIL_WRAITH.get(), RailWraithEntity.createAttributes().build());
    }
}
