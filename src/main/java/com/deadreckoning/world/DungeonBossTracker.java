package com.deadreckoning.world;

import com.deadreckoning.DeadReckoningMod;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Lightweight, persistent server-side Boss Bar tracker for named Large/Mega Dungeon Bosses!
 * Any mob stamped with NBT tag {@code dr_boss_color} automatically displays a crisp colored
 * Minecraft Boss Bar to players within 38 blocks.
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DungeonBossTracker {
    public static final String TAG_BOSS_COLOR = "dr_boss_color";
    private static final double RANGE_SQ = 38.0D * 38.0D;

    private static final Map<UUID, ServerBossEvent> ACTIVE_BARS = new HashMap<>();

    private DungeonBossTracker() {
    }

    public static void markAsBoss(Monster mob, Component title, BossEvent.BossBarColor color) {
        mob.setCustomName(title);
        mob.setCustomNameVisible(true);
        mob.getPersistentData().putInt(TAG_BOSS_COLOR, color.ordinal());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (!(event.level instanceof ServerLevel sl)) return;
        if (sl.getGameTime() % 5L != 0L) return;

        // Discover or update active bosses in this level
        for (Entity e : sl.getAllEntities()) {
            if (!(e instanceof Monster m) || !m.isAlive()) continue;
            if (!m.getPersistentData().contains(TAG_BOSS_COLOR)) continue;
            int cOrd = m.getPersistentData().getInt(TAG_BOSS_COLOR);
            BossEvent.BossBarColor[] cols = BossEvent.BossBarColor.values();
            BossEvent.BossBarColor col = cols[Math.floorMod(cOrd, cols.length)];
            ServerBossEvent bar = ACTIVE_BARS.computeIfAbsent(m.getUUID(), id ->
                    new ServerBossEvent(m.getDisplayName(), col, BossEvent.BossBarOverlay.NOTCHED_10));
            bar.setName(m.getDisplayName());
            bar.setProgress(Math.max(0.0F, Math.min(1.0F, m.getHealth() / Math.max(1.0F, m.getMaxHealth()))));

            for (ServerPlayer sp : sl.players()) {
                boolean inRange = sp.isAlive() && sp.distanceToSqr(m) <= RANGE_SQ;
                if (inRange) {
                    if (!bar.getPlayers().contains(sp)) bar.addPlayer(sp);
                } else {
                    bar.removePlayer(sp);
                }
            }
        }

        // Remove bars for dead or unloaded bosses
        Iterator<Map.Entry<UUID, ServerBossEvent>> it = ACTIVE_BARS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ServerBossEvent> entry = it.next();
            Entity e = sl.getEntity(entry.getKey());
            if (e == null || !e.isAlive()) {
                entry.getValue().removeAllPlayers();
                it.remove();
            }
        }
    }
}
