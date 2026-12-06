package com.deadreckoning.role;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.tether.TetherManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

public final class RoleEventHandler {
    private static final int MAX_ROOF_SCAN_HEIGHT = 64;
    private static final Component GLOVES_WARNING = Component.literal(
            "Ваши перчатки скафандра слишком грубые для крафта. Попросите Диспетчера!"
    ).withStyle(ChatFormatting.RED);

    /**
     * Unlocks every Dead Reckoning crafting/smelting recipe in the player's vanilla Recipe Book
     * so opening any Crafting Table immediately displays all mod recipes cleanly!
     */
    public static void unlockAllModRecipes(ServerPlayer player) {
        if (player.getServer() == null) return;
        java.util.List<net.minecraft.world.item.crafting.Recipe<?>> modRecipes = new java.util.ArrayList<>();
        for (net.minecraft.world.item.crafting.Recipe<?> r : player.getServer().getRecipeManager().getRecipes()) {
            if (DeadReckoningMod.MOD_ID.equals(r.getId().getNamespace())) {
                modRecipes.add(r);
            }
        }
        if (!modRecipes.isEmpty()) {
            player.awardRecipes(modRecipes);
        }
    }

    private RoleEventHandler() {
    }

    @Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBusEvents {
        private ModBusEvents() {
        }

        @SubscribeEvent
        public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
            event.register(IPlayerRoleData.class);
        }
    }

    @Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeBusEvents {
        private ForgeBusEvents() {
        }

        @SubscribeEvent
        public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
            if (event.getObject() instanceof Player) {
                if (!event.getObject().getCapability(PlayerRoleCapability.INSTANCE).isPresent()) {
                    PlayerRoleCapability.Provider provider = new PlayerRoleCapability.Provider();
                    event.addCapability(PlayerRoleCapability.ID, provider);
                    event.addListener(provider::invalidate);
                }
            }
        }

        @SubscribeEvent
        public static void onPlayerClone(PlayerEvent.Clone event) {
            Player original = event.getOriginal();
            Player clone = event.getEntity();

            original.reviveCaps();
            try {
                original.getCapability(PlayerRoleCapability.INSTANCE).ifPresent(oldData ->
                        clone.getCapability(PlayerRoleCapability.INSTANCE).ifPresent(newData ->
                                newData.copyFrom(oldData, event.isWasDeath())
                        )
                );
            } finally {
                original.invalidateCaps();
            }
        }

        @SubscribeEvent
        public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer serverPlayer) {
                PlayerRoleCapability.sync(serverPlayer);
                unlockAllModRecipes(serverPlayer);
            }
        }

        @SubscribeEvent
        public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
            if (event.getEntity() instanceof ServerPlayer serverPlayer) {
                PlayerRoleCapability.sync(serverPlayer);
                unlockAllModRecipes(serverPlayer);
            }
        }

        @SubscribeEvent
        public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
            if (event.getEntity() instanceof ServerPlayer serverPlayer) {
                PlayerRoleCapability.sync(serverPlayer);
                unlockAllModRecipes(serverPlayer);
            }
        }

        @SubscribeEvent
        public static void onContainerOpen(PlayerContainerEvent.Open event) {
            // v2.5: ALL roles (Dispatcher & Diver) can freely craft & smelt!
            // Also refresh recipe book unlocks when opening a crafting table so every mod recipe is immediately visible.
            if (event.getEntity() instanceof ServerPlayer serverPlayer && event.getContainer() instanceof CraftingMenu) {
                unlockAllModRecipes(serverPlayer);
            }
        }

        @SubscribeEvent
        public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
                return;
            }
            if (!(event.player instanceof ServerPlayer serverPlayer)) {
                return;
            }
            if (!serverPlayer.isAlive() || serverPlayer.isSpectator()) {
                return;
            }

            IPlayerRoleData data = PlayerRoleCapability.get(serverPlayer).orElse(null);
            if (data == null) {
                return;
            }

            switch (data.getRole()) {
                case DISPATCHER -> tickDispatcher(serverPlayer, data);
                case DIVER -> tickDiver(serverPlayer, data);
                case NONE -> {
                    // No role modifiers applied.
                }
            }
        }
    }

    private static void tickDispatcher(ServerPlayer player, IPlayerRoleData data) {
        // Countdown portable Sky-Shield («Экран Купол») protection
        int shield = data.getSkyShieldTicks();
        if (shield > 0) {
            int next = shield - 1;
            data.setSkyShieldTicks(next);
            data.setExposureTickCounter(0);
            if (next % 20 == 0 || next == 0) {
                PlayerRoleCapability.sync(player);
            }
            if (next == 100) {
                player.displayClientMessage(Component.literal("⚠ Экран «Купол»: осталось 5 сек.!")
                        .withStyle(ChatFormatting.YELLOW), true);
                player.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.5F, 0.9F);
            } else if (next == 0) {
                player.displayClientMessage(Component.literal("🛡 Экран «Купол» разрядился — вернитесь под крышу!")
                        .withStyle(ChatFormatting.RED), true);
                player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.65F, 1.1F);
            }
            return;
        }
        if (com.deadreckoning.lobby.LobbyBuilder.isInsideLobby(player.blockPosition())
                || com.deadreckoning.world.DungeonManager.isInsideDungeon(player)) {
            data.setExposureTickCounter(0);
            if (player.tickCount % 20 == 0 && com.deadreckoning.world.DungeonManager.isInsideDungeon(player)) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 50, 1, true, false, true));
            }
            return;
        }
        ServerLevel level = player.serverLevel();
        // While the train is built as a VS2 ServerShip or TrainContraptionEntity (or parked with its roof),
        // its covered armored cars shield the Dispatcher even though VS2 roof blocks live in the shipyard!
        com.deadreckoning.world.GameStateSavedData gs = com.deadreckoning.world.GameStateSavedData.get(level);
        if (!gs.isDispatcherRadiationEnabled()) {
            data.setExposureTickCounter(0);
            return;
        }
        net.minecraft.world.phys.Vec3 wPos = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, player.position());
        boolean shelteredInTrain = (gs.isTrainAssembled() || gs.hasVsShip() || gs.isTrainBuilt())
                && (player.getVehicle() instanceof com.deadreckoning.train.TrainContraptionEntity
                || com.deadreckoning.compat.ValkyrienCompat.isMountedOnShip(player)
                || gs.isInsideTrainShelter(wPos.x, wPos.y, wPos.z));
        boolean exposed = !shelteredInTrain && isExposedToOpenSky(level, player);

        if (exposed) {
            int counter = data.getExposureTickCounter() + 1;
            data.setExposureTickCounter(counter);

            if (!player.isCreative()) {
                if (counter % 10 == 1) {
                    player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, true));
                    player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, false, false, true));
                }
                if (counter % 20 == 0) {
                    player.hurt(level.damageSources().magic(), 1.0F);
                    player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.45F, 0.7F);
                }
            }

            if (counter % 10 == 1) {
                player.displayClientMessage(
                        Component.literal("⚠ АГОРАФОБИЯ / РАДИАЦИЯ! Вернитесь в закрытую рубку!")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        true
                );
            }
        } else {
            if (data.getExposureTickCounter() > 0) {
                data.setExposureTickCounter(0);
                player.displayClientMessage(
                        Component.literal("✓ Вы под защитой корпуса рубки (Спешка II)")
                                .withStyle(ChatFormatting.GREEN),
                        true
                );
            }

            if (player.tickCount % 20 == 0) {
                // Amplifier 1 = Haste II
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 50, 1, true, false, true));
            }
        }
    }

    private static void tickDiver(ServerPlayer player, IPlayerRoleData data) {
        if (player.tickCount % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, 50, 0, true, false, true));
        }

        TetherManager.tickDiver(player, data);
    }

    /**
     * Checks whether the Dispatcher is outside under open sky or only beneath non-solid/transparent blocks
     * such as glass skylights. Requires at least one solid opaque roof block overhead.
     */
    private static boolean isExposedToOpenSky(ServerLevel level, ServerPlayer player) {
        BlockPos headPos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        if (level.canSeeSky(headPos)) {
            return true;
        }

        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, headPos.getX(), headPos.getZ());
        int maxScanY = Math.min(level.getMaxBuildHeight() - 1, Math.min(surfaceY, headPos.getY() + MAX_ROOF_SCAN_HEIGHT));

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = headPos.getY() + 1; y <= maxScanY; y++) {
            cursor.set(headPos.getX(), y, headPos.getZ());
            BlockState state = level.getBlockState(cursor);
            if (!state.isAir() && state.isSolidRender(level, cursor)) {
                return false;
            }
        }

        // If the world surface is far above our scan window (e.g. deep inside a massive cavern),
        // trust vanilla sky visibility since we already verified !level.canSeeSky(headPos).
        return surfaceY <= headPos.getY() + MAX_ROOF_SCAN_HEIGHT;
    }
}
