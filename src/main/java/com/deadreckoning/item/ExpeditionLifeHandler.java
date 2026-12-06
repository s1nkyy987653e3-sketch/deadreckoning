package com.deadreckoning.item;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.BroodMatriarchEntity;
import com.deadreckoning.entity.CinderStalkerEntity;
import com.deadreckoning.entity.CryoShadeEntity;
import com.deadreckoning.entity.RailTickEntity;
import com.deadreckoning.entity.RailWraithEntity;
import com.deadreckoning.entity.SlagBruteEntity;
import com.deadreckoning.world.DungeonManager;
import com.deadreckoning.world.MobScalingHelper;
import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.lobby.LobbyManager;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.registry.ModWorldGen;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.train.TrainBuilder;
import com.deadreckoning.wall.VoidWallSavedData;
import com.deadreckoning.world.AbyssCanyonChunkGenerator;
import com.deadreckoning.world.GameStateSavedData;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles v2.1 survival mechanics:
 * <ul>
 *   <li>Auto-triggering {@link MedInjectorItem} when taking damage from hostile mobs.</li>
 *   <li>Clean Downed/Spectator state when a player falls during an expedition so teammates
 *       can revive them with {@link ReviveBeaconItem} — eliminating infinite Void Wall respawn loops!</li>
 *   <li>Automatic clean expedition end & return to Lobby if the whole crew (or solo player) falls.</li>
 *   <li>Blocking vanilla Minecraft hostile mobs inside the Abyssal Canyon so only custom entities spawn.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ExpeditionLifeHandler {
    private ExpeditionLifeHandler() {
    }

    /**
     * Suppress vanilla hostile mobs in the Abyssal Canyon dimension/world preset.
     */
    @SubscribeEvent
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        if (mob instanceof CinderStalkerEntity || mob instanceof RailWraithEntity || mob instanceof RailTickEntity
                || mob instanceof SlagBruteEntity || mob instanceof CryoShadeEntity || mob instanceof BroodMatriarchEntity) {
            if (event.getLevel() instanceof ServerLevel sl && mob instanceof net.minecraft.world.entity.monster.Monster monster) {
                MobScalingHelper.applyScaling(sl, monster, monster.blockPosition().getX());
            }
            return;
        }
        if (!(mob instanceof Enemy)) {
            return;
        }
        if (event.getLevel() instanceof ServerLevel sl) {
            boolean isCanyon = sl.dimension().equals(ModWorldGen.ABYSS_CANYON_LEVEL)
                    || sl.getChunkSource().getGenerator() instanceof AbyssCanyonChunkGenerator;
            if (isCanyon) {
                event.setSpawnCancelled(true);
            }
        }
    }

    /**
     * Auto-injects a MedInjector when a player takes mob damage (from melee or projectile).
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPlayerDamaged(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isSpectator() || event.getAmount() <= 0.5F) {
            return;
        }
        // Only auto-heal on damage caused by mobs (not Void Wall instant tick spam)
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof Mob)) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(ModItems.MED_INJECTOR.get())) {
            return;
        }
        float predictedHp = player.getHealth() - event.getAmount();
        if (predictedHp > 14.0F) {
            return; // Don't waste an injector at nearly full HP
        }

        ItemStack injector = findInjector(player);
        if (injector.isEmpty()) {
            return;
        }

        // Prevent lethal mob blow if injector keeps player alive!
        if (predictedHp <= 0.0F && predictedHp + MedInjectorItem.INSTANT_HEAL_AMOUNT > 0.0F) {
            event.setAmount(Math.max(0.0F, player.getHealth() - 1.0F));
        }
        MedInjectorItem.applyInjection(player, injector, true);
    }

    /**
     * Intercepts lethal death during an active train expedition:
     * - If a teammate is still alive: places player into Downed Spectator mode near the train/teammate.
     * - If all players are down (or solo): cleanly ends the run and returns everyone to the safe Lobby!
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) {
            return;
        }
        ServerLevel level = victim.serverLevel();
        if (LobbyBuilder.isInsideLobby(victim.blockPosition())) {
            event.setCanceled(true);
            victim.setHealth(victim.getMaxHealth());
            return;
        }
        GameStateSavedData state = GameStateSavedData.get(level);
        // Always clear inventory on death so no stale items survive (only Lobby Remote remains after respawn/wipe!)
        if (!state.isGameStarted() || !state.isTrainBuilt()) {
            victim.getInventory().clearContent();
            return;
        }

        event.setCanceled(true);
        victim.stopRiding();
        victim.setHealth(victim.getMaxHealth());
        victim.getFoodData().setFoodLevel(20);
        victim.resetFallDistance();
        victim.removeAllEffects();
        LobbyManager.wipeInventoryToLobbyRemoteOnly(victim);

        IPlayerRoleData vData = PlayerRoleCapability.get(victim).orElse(null);
        if (vData != null) {
            if (vData.isTethered()) {
                TetherManager.detachAndUpdateAnchor(victim, vData);
            }
            vData.setDowned(true);
            vData.setSkyShieldTicks(0);
            PlayerRoleCapability.sync(victim);
        }

        // Check if any teammate is still alive & not downed
        List<ServerPlayer> allPlayers = new ArrayList<>(level.getServer().getPlayerList().getPlayers());
        ServerPlayer livingMate = null;
        for (ServerPlayer cand : allPlayers) {
            if (cand == victim) {
                continue;
            }
            if (LobbyBuilder.isInsideLobby(cand.blockPosition())) {
                continue;
            }
            IPlayerRoleData cd = PlayerRoleCapability.get(cand).orElse(null);
            if (cd != null && !cd.isDowned() && cand.isAlive() && !cand.isSpectator()) {
                livingMate = cand;
                break;
            }
        }

        if (livingMate != null) {
            // Put fallen player into downed spectator state right beside the living teammate
            victim.setGameMode(GameType.SPECTATOR);
            victim.teleportTo(level, livingMate.getX(), livingMate.getY() + 1.5D, livingMate.getZ(), victim.getYRot(), 15.0F);
            victim.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.85F, 0.55F);
            victim.displayClientMessage(Component.literal(
                    "☠ ВЫ ПОВЕРЖЕНЫ — дождитесь, пока напарник применит Реаниматор"
            ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);

            for (ServerPlayer sp : allPlayers) {
                if (sp != victim) {
                    sp.sendSystemMessage(Component.literal(
                            "☠ " + victim.getScoreboardName() + " повержен! Нужен Реаниматор."
                    ).withStyle(ChatFormatting.RED));
                    sp.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8F, 0.65F);
                }
                PlayerRoleCapability.sync(sp);
            }
        } else {
            // Entire crew lost (or solo run failed) — clear inventories to ONLY Lobby Remote & return to safe Start Lobby!
            int dist = state.getDistanceTraveled();
            for (ServerPlayer sp : allPlayers) {
                PlayerRoleCapability.get(sp).ifPresent(d -> d.setDowned(false));
                sp.setGameMode(GameType.SURVIVAL);
                LobbyManager.wipeInventoryToLobbyRemoteOnly(sp);
                sp.sendSystemMessage(Component.literal(
                        "☠ Рейс окончен. Пройдено: " + dist + " м. Инвентарь очищен, возврат в лобби."
                ).withStyle(ChatFormatting.RED));
                sp.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 0.45F, 0.75F);
            }
            LobbyManager.returnAllToLobby(level.getServer(), false);
            for (ServerPlayer sp : allPlayers) {
                LobbyManager.wipeInventoryToLobbyRemoteOnly(sp);
            }
        }
    }

    /**
     * Safety net for vanilla /kill or unexpected respawns: wipe inventory to ONLY Lobby Remote
     * and never respawn behind an active Void Wall!
     */
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LobbyManager.wipeInventoryToLobbyRemoteOnly(player);
        ServerLevel level = player.serverLevel();
        VoidWallSavedData wall = VoidWallSavedData.get(level);
        GameStateSavedData state = GameStateSavedData.get(level);

        double px = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, player.position()).x;
        if (wall.isActive() && px <= wall.getWallX() + 4.0D) {
            if (state.isTrainBuilt() && state.getTrainOrigin() != null
                    && state.getTrainOrigin().getX() > wall.getWallX() + 6.0D) {
                BlockPos safe = state.getTrainOrigin().offset(TrainBuilder.OFFSET_DIVER_SPAWN);
                player.teleportTo(level, safe.getX() + 0.5D, safe.getY() + 0.1D, safe.getZ() + 0.5D, -90.0F, 0.0F);
            } else {
                LobbyManager.sendPlayerToLobby(player);
                LobbyManager.wipeInventoryToLobbyRemoteOnly(player);
            }
        }
    }

    /**
     * Server-side per-player tick:
     * 1) Instant lethal death when falling into the deep Abyssal Canyon chasm ({@code y <= 18.0}).
     * 2) Armor set bonuses (Tier 1 {@code RAIL_SCRAP}, Tier 2 {@code ABYSS_EXO}).
     * 3) Keeps downed spectators gently near their living teammate.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (!(event.player instanceof ServerPlayer sp)) {
            return;
        }
        ServerLevel sl = sp.serverLevel();

        // 1) Instant abyss chasm kill (every 5 ticks, ignoring creative/spectator, lobby & sealed dungeons!)
        if (sp.tickCount % 5 == 0 && sp.isAlive() && !sp.isCreative() && !sp.isSpectator()) {
            boolean isCanyon = sl.dimension().equals(ModWorldGen.ABYSS_CANYON_LEVEL)
                    || sl.getChunkSource().getGenerator() instanceof AbyssCanyonChunkGenerator;
            if (isCanyon && !LobbyBuilder.isInsideLobby(sp.blockPosition()) && !DungeonManager.isInsideDungeon(sp)) {
                double wy = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(sl, sp.position()).y;
                if (wy <= 18.0D) {
                    sp.displayClientMessage(Component.literal("☠ Вы сорвались в расщелину Бездны!")
                            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
                    sp.hurt(sl.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                    return;
                }
            }
        }

        if (sp.tickCount % 20 != 0) {
            return;
        }

        // 2) Armor set bonuses (every 20 ticks)
        if (sp.isAlive() && !sp.isSpectator()) {
            if (ExpeditionArmorItem.hasFullSet(sp, ModArmorMaterials.ABYSS_EXO)) {
                sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 55, 0, true, false, true));
                sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 55, 0, true, false, true));
                sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false, false));
            } else if (ExpeditionArmorItem.hasFullSet(sp, ModArmorMaterials.RAIL_SCRAP)) {
                sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 55, 0, true, false, true));
            }
        }

        IPlayerRoleData data = PlayerRoleCapability.get(sp).orElse(null);
        if (data == null || !data.isDowned()) {
            return;
        }
        ServerPlayer mate = null;
        for (ServerPlayer cand : sl.players()) {
            if (cand != sp && !cand.isSpectator() && cand.isAlive()) {
                IPlayerRoleData cd = PlayerRoleCapability.get(cand).orElse(null);
                if (cd != null && !cd.isDowned()) {
                    mate = cand;
                    break;
                }
            }
        }
        if (mate != null && sp.distanceToSqr(mate) > 38.0D * 38.0D) {
            sp.teleportTo(sl, mate.getX(), mate.getY() + 2.0D, mate.getZ(), sp.getYRot(), sp.getXRot());
        }
        sp.displayClientMessage(Component.literal("☠ Ожидание реанимации… (напарник должен применить Реаниматор)")
                .withStyle(ChatFormatting.RED), true);
    }

    private static ItemStack findInjector(ServerPlayer player) {
        ItemStack off = player.getOffhandItem();
        if (off.is(ModItems.MED_INJECTOR.get())) {
            return off;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(ModItems.MED_INJECTOR.get())) {
                return st;
            }
        }
        return ItemStack.EMPTY;
    }
}
