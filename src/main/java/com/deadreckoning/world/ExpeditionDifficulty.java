package com.deadreckoning.world;

import net.minecraft.world.Difficulty;

/**
 * Expedition difficulty presets selected from the custom main menu before boarding DR-1047.
 */
public enum ExpeditionDifficulty {
    EASY(
            0, "easy", "РАЗВЕДКА", "Лёгкая",
            "Медленная стена · мягкий износ · щадящие мобы",
            0xFF55E088,
            Difficulty.EASY,
            false,
            0.55D,   // wallSpeedBps
            200,     // startFuel (out of 500)
            0.80F,   // fuelBurnMult
            0.70F,   // wearMult
            0.78F,   // mobStatMult
            1.25F,   // anomalyCooldownMult (longer = calmer)
            1.15F    // poiLootMult
    ),
    NORMAL(
            1, "normal", "ЭКСПЕДИЦИЯ", "Стандарт",
            "Честный дефицит · апгрейды за лут POI · баланс",
            0xFFFFB844,
            Difficulty.NORMAL,
            false,
            0.85D,
            155,
            1.00F,
            1.00F,
            1.00F,
            1.00F,
            1.00F
    ),
    HARD(
            2, "hard", "БЕЗДНА", "Хардкор",
            "Быстрая стена · минимум запасов · лютые бури",
            0xFFFF4C44,
            Difficulty.HARD,
            false, // keep custom downed/revive flow working cleanly
            1.25D,
            115,
            1.25F,
            1.38F,
            1.28F,
            0.72F,
            0.82F
    );

    private final int index;
    private final String id;
    private final String titleRu;
    private final String tagRu;
    private final String descRu;
    private final int accentColor;
    private final Difficulty vanillaDifficulty;
    private final boolean hardcore;
    private final double wallSpeedBps;
    private final int startFuel;
    private final float fuelBurnMult;
    private final float wearMult;
    private final float mobStatMult;
    private final float anomalyCooldownMult;
    private final float poiLootMult;

    ExpeditionDifficulty(
            int index, String id, String titleRu, String tagRu, String descRu, int accentColor,
            Difficulty vanillaDifficulty, boolean hardcore,
            double wallSpeedBps, int startFuel, float fuelBurnMult, float wearMult,
            float mobStatMult, float anomalyCooldownMult, float poiLootMult
    ) {
        this.index = index;
        this.id = id;
        this.titleRu = titleRu;
        this.tagRu = tagRu;
        this.descRu = descRu;
        this.accentColor = accentColor;
        this.vanillaDifficulty = vanillaDifficulty;
        this.hardcore = hardcore;
        this.wallSpeedBps = wallSpeedBps;
        this.startFuel = startFuel;
        this.fuelBurnMult = fuelBurnMult;
        this.wearMult = wearMult;
        this.mobStatMult = mobStatMult;
        this.anomalyCooldownMult = anomalyCooldownMult;
        this.poiLootMult = poiLootMult;
    }

    public int getIndex() { return index; }
    public String getId() { return id; }
    public String getTitleRu() { return titleRu; }
    public String getTagRu() { return tagRu; }
    public String getDescRu() { return descRu; }
    public int getAccentColor() { return accentColor; }
    public Difficulty getVanillaDifficulty() { return vanillaDifficulty; }
    public boolean isHardcore() { return hardcore; }
    public double getWallSpeedBps() { return wallSpeedBps; }
    public int getStartFuel() { return startFuel; }
    public float getFuelBurnMult() { return fuelBurnMult; }
    public float getWearMult() { return wearMult; }
    public float getMobStatMult() { return mobStatMult; }
    public float getAnomalyCooldownMult() { return anomalyCooldownMult; }
    public float getPoiLootMult() { return poiLootMult; }

    public int toWallSpeedPreset() {
        return switch (this) {
            case EASY -> 0;
            case NORMAL -> 1;
            case HARD -> 2;
        };
    }

    public static ExpeditionDifficulty byIndex(int idx) {
        for (ExpeditionDifficulty d : values()) {
            if (d.index == idx) return d;
        }
        return NORMAL;
    }
}
