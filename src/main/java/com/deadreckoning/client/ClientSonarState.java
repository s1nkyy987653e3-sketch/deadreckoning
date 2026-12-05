package com.deadreckoning.client;

import com.deadreckoning.network.SyncSonarDataPacket;
import org.jetbrains.annotations.Nullable;

public final class ClientSonarState {
    @Nullable
    private static SyncSonarDataPacket latestScan = null;
    private static long lastReceivedMillis = 0L;

    private ClientSonarState() {
    }

    public static void update(SyncSonarDataPacket packet) {
        latestScan = packet;
        lastReceivedMillis = System.currentTimeMillis();
    }

    public static void reset() {
        latestScan = null;
        lastReceivedMillis = 0L;
    }

    @Nullable
    public static SyncSonarDataPacket getLatestScan() {
        return latestScan;
    }

    public static long getLastReceivedMillis() {
        return lastReceivedMillis;
    }
}
