package com.deadreckoning.client;

import com.deadreckoning.role.PlayerRole;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

public final class ClientRoleState {
    private static PlayerRole role = PlayerRole.NONE;
    private static float oxygen = 100.0F;
    private static boolean tethered = false;
    @Nullable
    private static BlockPos tetherPos = null;
    private static boolean winching = false;
    private static boolean sonarHudEnabled = false;
    private static int skyShieldTicks = 0;
    private static boolean downed = false;
    private static String downedMateName = "";

    private ClientRoleState() {
    }

    public static void update(
            PlayerRole newRole,
            float newOxygen,
            boolean newTethered,
            @Nullable BlockPos newTetherPos,
            boolean newWinching,
            boolean newSonarHudEnabled,
            int newSkyShieldTicks,
            boolean newDowned,
            String newDownedMateName
    ) {
        role = newRole == null ? PlayerRole.NONE : newRole;
        oxygen = newOxygen;
        tethered = newTethered && newTetherPos != null;
        tetherPos = tethered ? newTetherPos : null;
        winching = newWinching && tethered;
        sonarHudEnabled = newSonarHudEnabled;
        skyShieldTicks = Math.max(0, newSkyShieldTicks);
        downed = newDowned;
        downedMateName = newDownedMateName == null ? "" : newDownedMateName;
    }

    public static void reset() {
        role = PlayerRole.NONE;
        oxygen = 100.0F;
        tethered = false;
        tetherPos = null;
        winching = false;
        sonarHudEnabled = false;
        skyShieldTicks = 0;
        downed = false;
        downedMateName = "";
    }

    public static PlayerRole getRole() { return role; }
    public static float getOxygen() { return oxygen; }
    public static boolean isTethered() { return tethered; }
    @Nullable public static BlockPos getTetherPos() { return tetherPos; }
    public static boolean isWinching() { return winching; }
    public static boolean isSonarHudEnabled() { return sonarHudEnabled; }
    public static int getSkyShieldTicks() { return skyShieldTicks; }
    public static boolean isDowned() { return downed; }
    public static String getDownedMateName() { return downedMateName; }
}
