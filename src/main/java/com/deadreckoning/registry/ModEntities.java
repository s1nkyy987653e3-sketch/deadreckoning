package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.BroodMatriarchEntity;
import com.deadreckoning.entity.CinderStalkerEntity;
import com.deadreckoning.entity.CryoShadeEntity;
import com.deadreckoning.entity.RailTickEntity;
import com.deadreckoning.entity.RailWraithEntity;
import com.deadreckoning.entity.SlagBoltEntity;
import com.deadreckoning.entity.SlagBruteEntity;
import com.deadreckoning.gun.BulletEntity;
import com.deadreckoning.train.SeatEntity;
import com.deadreckoning.train.TrainContraptionEntity;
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

    public static final RegistryObject<EntityType<TrainContraptionEntity>> TRAIN_CONTRAPTION = ENTITY_TYPES.register(
            "train_contraption",
            () -> EntityType.Builder.<TrainContraptionEntity>of(TrainContraptionEntity::new, MobCategory.MISC)
                    .sized(25.0F, 1.0F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(20)
                    .build(DeadReckoningMod.id("train_contraption").toString())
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

    public static final RegistryObject<EntityType<RailTickEntity>> RAIL_TICK = ENTITY_TYPES.register(
            "rail_tick",
            () -> EntityType.Builder.<RailTickEntity>of(RailTickEntity::new, MobCategory.MONSTER)
                    .sized(0.85F, 0.58F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build(DeadReckoningMod.id("rail_tick").toString())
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

    public static final RegistryObject<EntityType<BulletEntity>> BULLET = ENTITY_TYPES.register(
            "bullet",
            () -> EntityType.Builder.<BulletEntity>of(BulletEntity::new, MobCategory.MISC)
                    .sized(0.18F, 0.18F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(DeadReckoningMod.id("bullet").toString())
    );

    // ── v2.4 Dungeon-Exclusive Guardians & Bosses ──
    public static final RegistryObject<EntityType<SlagBruteEntity>> SLAG_BRUTE = ENTITY_TYPES.register(
            "slag_brute",
            () -> EntityType.Builder.<SlagBruteEntity>of(SlagBruteEntity::new, MobCategory.MONSTER)
                    .sized(1.25F, 2.35F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build(DeadReckoningMod.id("slag_brute").toString())
    );

    public static final RegistryObject<EntityType<CryoShadeEntity>> CRYO_SHADE = ENTITY_TYPES.register(
            "cryo_shade",
            () -> EntityType.Builder.<CryoShadeEntity>of(CryoShadeEntity::new, MobCategory.MONSTER)
                    .sized(0.80F, 2.15F)
                    .clientTrackingRange(12)
                    .build(DeadReckoningMod.id("cryo_shade").toString())
    );

    public static final RegistryObject<EntityType<BroodMatriarchEntity>> BROOD_MATRIARCH = ENTITY_TYPES.register(
            "brood_matriarch",
            () -> EntityType.Builder.<BroodMatriarchEntity>of(BroodMatriarchEntity::new, MobCategory.MONSTER)
                    .sized(1.65F, 1.25F)
                    .clientTrackingRange(12)
                    .build(DeadReckoningMod.id("brood_matriarch").toString())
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
        event.put(RAIL_TICK.get(), RailTickEntity.createAttributes().build());
        event.put(SLAG_BRUTE.get(), SlagBruteEntity.createAttributes().build());
        event.put(CRYO_SHADE.get(), CryoShadeEntity.createAttributes().build());
        event.put(BROOD_MATRIARCH.get(), BroodMatriarchEntity.createAttributes().build());
    }
}
