package com.deadreckoning.train;

import net.minecraft.util.StringRepresentable;

/**
 * The three maintainable onboard subsystems of Armored Train DR-1047.
 */
public enum RepairNodeType implements StringRepresentable {
    BOILER("boiler", "КОТЁЛ", "Снижает тягу и повышает расход топлива"),
    BRAKES("brakes", "ТОРМОЗА", "Ослабляет тормозную магистраль"),
    SONAR("sonar", "СОНАР", "Сильные помехи на экране радара");

    private final String id;
    private final String labelRu;
    private final String penaltyRu;

    RepairNodeType(String id, String labelRu, String penaltyRu) {
        this.id = id;
        this.labelRu = labelRu;
        this.penaltyRu = penaltyRu;
    }

    @Override
    public String getSerializedName() { return id; }
    public String getLabelRu() { return labelRu; }
    public String getPenaltyRu() { return penaltyRu; }
    public int getAccentColor() {
        return switch (this) {
            case BOILER -> 0xFFE67E22;
            case BRAKES -> 0xFFD9382E;
            case SONAR -> 0xFF34D87A;
        };
    }

    public static RepairNodeType byId(String id) {
        for (RepairNodeType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return BOILER;
    }
}
