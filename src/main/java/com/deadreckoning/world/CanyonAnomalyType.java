package com.deadreckoning.world;

/**
 * Dynamic atmospheric & anomalous events occurring in the Abyssal Canyon during active runs.
 */
public enum CanyonAnomalyType {
    NONE(0, "", "", 0xFF8899AA),
    ASH_STORM(1, "ПЕПЕЛЬНАЯ БУРЯ", "Помехи на сонаре · слабая видимость", 0xFFD8A055),
    LAVA_SURGE(2, "ЛАВОВЫЙ ПРИЛИВ", "Жар на дальних мостах · вернитесь на виадук", 0xFFFF5A28),
    VOID_ECHO(3, "ЭХО ПУСТОТЫ", "Ложные метки на радаре · пульсация тьмы", 0xFFD24CFF);

    private final int id;
    private final String titleRu;
    private final String descRu;
    private final int color;

    CanyonAnomalyType(int id, String titleRu, String descRu, int color) {
        this.id = id;
        this.titleRu = titleRu;
        this.descRu = descRu;
        this.color = color;
    }

    public int getId() { return id; }
    public String getTitleRu() { return titleRu; }
    public String getDescRu() { return descRu; }
    public int getColor() { return color; }
    public int getHudColor() { return color; }

    public static CanyonAnomalyType byId(int id) {
        for (CanyonAnomalyType t : values()) {
            if (t.id == id) return t;
        }
        return NONE;
    }
}
