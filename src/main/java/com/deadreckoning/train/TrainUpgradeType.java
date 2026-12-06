package com.deadreckoning.train;

/**
 * Persistent cooperative upgrades installed at the Train Upgrade Station inside Car 2.
 */
public enum TrainUpgradeType {
    TETHER(0, "Удлинитель троса", "Дальность троса + быстрая лебёдка",
            new int[]{6, 12, 18}, new int[]{0, 1, 2},
            new String[]{"60м", "75м", "90м", "110м"}),
    BOILER(1, "Усиленный котёл", "Макс. топливо, скорость и экономия",
            new int[]{8, 14, 22}, new int[]{1, 2, 3},
            new String[]{"База", "+10% / 620", "+20% / 760", "+30% / 920"}),
    HEADLIGHT(2, "Дуговой прожектор", "Дальность радара + ослабление мобов",
            new int[]{6, 10, 16}, new int[]{0, 1, 2},
            new String[]{"100м", "125м", "150м", "180м"}),
    HULL(3, "Бронеобшивка", "Стойкость узлов к поломкам и клещам",
            new int[]{8, 14, 20}, new int[]{0, 1, 2},
            new String[]{"0%", "-25% износа", "-45% износа", "-65% износа"}),
    OXYGEN(4, "Компрессор O₂", "Экономия кислорода Ныряльщика",
            new int[]{6, 12, 18}, new int[]{0, 1, 2},
            new String[]{"База", "-20% O₂", "-35% O₂", "-50% O₂"});

    public static final int MAX_LEVEL = 3;

    private final int index;
    private final String titleRu;
    private final String descRu;
    private final int[] scrapCost;
    private final int[] coreCost;
    private final String[] tierLabels;

    TrainUpgradeType(int index, String titleRu, String descRu, int[] scrapCost, int[] coreCost, String[] tierLabels) {
        this.index = index;
        this.titleRu = titleRu;
        this.descRu = descRu;
        this.scrapCost = scrapCost;
        this.coreCost = coreCost;
        this.tierLabels = tierLabels;
    }

    public int getIndex() { return index; }
    public String getTitleRu() { return titleRu; }
    public String getDescRu() { return descRu; }

    public int getScrapCost(int nextLevel) {
        if (nextLevel < 1 || nextLevel > MAX_LEVEL) return 0;
        return scrapCost[nextLevel - 1];
    }

    public int getCoreCost(int nextLevel) {
        if (nextLevel < 1 || nextLevel > MAX_LEVEL) return 0;
        return coreCost[nextLevel - 1];
    }

    public String getTierLabel(int level) {
        int l = Math.max(0, Math.min(MAX_LEVEL, level));
        return tierLabels[l];
    }

    public static TrainUpgradeType byIndex(int idx) {
        for (TrainUpgradeType t : values()) {
            if (t.index == idx) return t;
        }
        return TETHER;
    }
}
