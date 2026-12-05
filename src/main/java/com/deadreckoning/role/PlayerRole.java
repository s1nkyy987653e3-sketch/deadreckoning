package com.deadreckoning.role;

import java.util.Locale;

public enum PlayerRole {
    NONE("none", "Без роли"),
    DISPATCHER("dispatcher", "Диспетчер"),
    DIVER("diver", "Ныряльщик");

    private final String id;
    private final String displayName;

    PlayerRole(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static PlayerRole fromId(String id) {
        if (id == null || id.isEmpty()) {
            return NONE;
        }
        String normalized = id.toLowerCase(Locale.ROOT).trim();
        for (PlayerRole role : values()) {
            if (role.id.equals(normalized)) {
                return role;
            }
        }
        return NONE;
    }
}
