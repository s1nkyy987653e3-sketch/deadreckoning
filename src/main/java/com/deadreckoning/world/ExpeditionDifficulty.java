package com.deadreckoning.world;

import net.minecraft.world.Difficulty;

/**
 * Expedition difficulty presets selected from the custom main menu before boarding DR-1047.
 */
public enum ExpeditionDifficulty {
    EASY(
            0, "easy", "РАЗВЕДКА", "Лёгкая",
            "Умеренная стена · мягкий износ · спокойные вылазки",
            0xFF55E088,
            Difficulty.EASY,
            false,
            0.50D,   // wallSpeedBps
            220,     // startFuel (out of 500)
            0.85F,   // fuelBurnMult
            0.80F,   // wearMult
            0.80F,   // mobStatMult
            1.25F,   // anomalyCooldownMult (longer = calmer)
            1.10F    // poiLootMult
    ),
    NORMAL(
            1, "normal", "ЭКСПЕДИЦИЯ", "Стандарт",
            "Напряжённое выживание · цена каждой пули · кооп",
            0xFFFFB844,
            Difficulty.NORMAL,
            false,
            0.85D,
            160,
            1.15F,
            1.15F,
            1.10F,
            0.92F,
            0.95F
    ),
    HARD(
            2, "hard", "БЕЗДНА", "Хардкор",
            "Стремительная стена · беспощадные враги · дефицит",
            0xFFFF4C44,
            Difficulty.HARD,
            false, // keep custom downed/revive flow working cleanly
            1.35D,
            120,
            1.40F,
            1.50F,
            1.45F,
            0.68F,
            0.80F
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
            case EASY -> 1;   // 0.65 m/s
            case NORMAL -> 2; // 0.90 m/s
            case HARD -> 3;   // 1.30 m/s
        };
    }

    public static ExpeditionDifficulty byIndex(int idx) {
        for (ExpeditionDifficulty d : values()) {
            if (d.index == idx) return d;
        }
        return NORMAL;
    }
}
