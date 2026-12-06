package com.deadreckoning.world;

import com.deadreckoning.role.PlayerRole;
import org.jetbrains.annotations.Nullable;

/**
 * Thread-safe launch handshake written by the custom main menu right before opening an expedition world,
 * then consumed once by the integrated server on first player join so the player spawns directly inside
 * Armored Train DR-1047 with the chosen difficulty, mode, role, and intro mini-film cutscene.
 */
public final class PendingExpeditionConfig {
    public static final String WORLD_PREFIX = "dr_expedition_";

    public enum AnomalyPreset {
        RARE(0, "РЕДКО", 1.55F),
        STANDARD(1, "СТАНДАРТ", 1.00F),
        STORM(2, "ШТОРМ", 0.58F);

        private final int index;
        private final String labelRu;
        private final float cooldownMult;

        AnomalyPreset(int index, String labelRu, float cooldownMult) {
            this.index = index;
            this.labelRu = labelRu;
            this.cooldownMult = cooldownMult;
        }

        public int getIndex() { return index; }
        public String getLabelRu() { return labelRu; }
        public float getCooldownMult() { return cooldownMult; }

        public static AnomalyPreset byIndex(int i) {
            for (AnomalyPreset p : values()) {
                if (p.index == i) return p;
            }
            return STANDARD;
        }
    }

    public record LaunchSpec(
            boolean coopLan,
            PlayerRole preferredRole,
            ExpeditionDifficulty difficulty,
            AnomalyPreset anomalyPreset,
            boolean switchesEnabled,
            boolean rainEnabled,
            boolean playCutscene,
            String worldFolder,
            boolean infiniteMode,
            int targetDistanceMeters,
            int startFuel,
            int wallSpeedPreset,
            int mobStatPreset,
            int lootMultPreset,
            boolean trapsEnabled,
            boolean dungeonsEnabled,
            boolean radiationEnabled,
            StarterKitPreset dispatcherKit,
            StarterKitPreset diverKit
    ) {
        /** Backward-compatible 8-arg constructor with balanced v2.5 defaults. */
        public LaunchSpec(
                boolean coopLan, PlayerRole preferredRole, ExpeditionDifficulty difficulty,
                AnomalyPreset anomalyPreset, boolean switchesEnabled, boolean rainEnabled,
                boolean playCutscene, String worldFolder
        ) {
            this(coopLan, preferredRole, difficulty, anomalyPreset, switchesEnabled, rainEnabled,
                    playCutscene, worldFolder,
                    true, 3000, difficulty.getStartFuel(), difficulty.toWallSpeedPreset(),
                    2, 1, true, true, true,
                    StarterKitPreset.STANDARD, StarterKitPreset.STANDARD);
        }
    }

    @Nullable
    private static volatile LaunchSpec pendingServerSpec = null;
    private static volatile boolean pendingOpenLan = false;
    private static volatile String loadingStatusSubtitle = "Подготовка пути в Каньоне Бездны...";
    private static volatile ExpeditionDifficulty loadingDifficulty = ExpeditionDifficulty.NORMAL;

    private PendingExpeditionConfig() {
    }

    public static void armNewExpedition(LaunchSpec spec) {
        pendingServerSpec = spec;
        pendingOpenLan = spec.coopLan();
        loadingDifficulty = spec.difficulty();
        loadingStatusSubtitle = spec.coopLan()
                ? "Сборка DR-1047 · Кооператив (LAN) · " + spec.difficulty().getTitleRu()
                : "Сборка DR-1047 · Одиночный рейс · " + spec.difficulty().getTitleRu();
    }

    public static void armContinueExpedition(String folder) {
        pendingServerSpec = null;
        pendingOpenLan = false;
        loadingStatusSubtitle = "Восстановление бортового журнала DR-1047...";
    }

    @Nullable
    public static LaunchSpec consumeServerSpec() {
        LaunchSpec s = pendingServerSpec;
        pendingServerSpec = null;
        return s;
    }

    public static boolean consumePendingOpenLan() {
        boolean v = pendingOpenLan;
        pendingOpenLan = false;
        return v;
    }

    public static void clear() {
        pendingServerSpec = null;
        pendingOpenLan = false;
    }

    public static String getLoadingStatusSubtitle() {
        return loadingStatusSubtitle;
    }

    public static ExpeditionDifficulty getLoadingDifficulty() {
        return loadingDifficulty;
    }
}
