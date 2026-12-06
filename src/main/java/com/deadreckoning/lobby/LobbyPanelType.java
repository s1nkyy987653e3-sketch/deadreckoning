package com.deadreckoning.lobby;

import net.minecraft.util.StringRepresentable;

public enum LobbyPanelType implements StringRepresentable {
    START("start"),
    SPEED_SLOW("speed_slow"),
    SPEED_NORMAL("speed_normal"),
    SPEED_FAST("speed_fast"),
    SPEED_INSANE("speed_insane"),
    TOGGLE_PVP("toggle_pvp"),
    TOGGLE_SWITCHES("toggle_switches"),
    TOGGLE_TRAPS("toggle_traps"),
    CYCLE_FUEL("cycle_fuel"),
    ROLE_DISPATCHER("role_dispatcher"),
    ROLE_DIVER("role_diver"),
    OPEN_MENU("open_menu"),
    RULES("rules"),
    INFO("info"),
    BANNER_SPEED("banner_speed"),
    BANNER_SETTINGS("banner_settings");

    private final String serialized;

    LobbyPanelType(String serialized) {
        this.serialized = serialized;
    }

    @Override
    public String getSerializedName() {
        return serialized;
    }

    public static LobbyPanelType byName(String name) {
        for (LobbyPanelType t : values()) {
            if (t.serialized.equals(name)) {
                return t;
            }
        }
        return OPEN_MENU;
    }
}
