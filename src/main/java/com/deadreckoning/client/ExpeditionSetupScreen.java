package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.compat.ValkyrienCompat;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.world.ExpeditionDifficulty;
import com.deadreckoning.world.PendingExpeditionConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Custom expedition mode & difficulty screen opened when clicking «ИГРАТЬ».
 * Completely replaces the vanilla Minecraft worlds list: select Solo or Co-op LAN,
 * choose difficulty & canyon parameters, then launch straight onto DR-1047 through
 * our custom atmospheric loading screen and voiced intro mini-film cutscene!
 */
public class ExpeditionSetupScreen extends Screen {
    private static final int COL_PANEL  = 0xE60D1118;
    private static final int COL_CARD   = 0xCC131923;
    private static final int COL_BORDER = 0xFF2D3746;
    private static final int COL_AMBER  = 0xFFFFB23C;
    private static final int COL_GREEN  = 0xFF4BE88A;
    private static final int COL_CYAN   = 0xFF46D4FF;

    private final Screen parent;
    private final long openedMs = System.currentTimeMillis();

    // User selections
    private int setupTab = 0; // 0 = Основные, 1 = Карта, баланс и наборы
    private boolean coopLan = false;
    private PlayerRole preferredRole = PlayerRole.DISPATCHER;
    private ExpeditionDifficulty difficulty = ExpeditionDifficulty.NORMAL;
    private PendingExpeditionConfig.AnomalyPreset anomalyPreset = PendingExpeditionConfig.AnomalyPreset.STANDARD;
    private boolean switchesEnabled = true;
    private boolean rainEnabled = true;
    private boolean trapsEnabled = true;
    private boolean dungeonsEnabled = true;
    private boolean radiationEnabled = true;
    private boolean playCutscene = true;
    private boolean infiniteMode = true;
    private int targetDistanceMeters = 3000;
    private int startFuel = ExpeditionDifficulty.NORMAL.getStartFuel();
    private int wallSpeedPreset = 1;
    private int mobStatPreset = 2;
    private int lootMultPreset = 1;
    private com.deadreckoning.world.StarterKitPreset dispatcherKit = com.deadreckoning.world.StarterKitPreset.STANDARD;
    private com.deadreckoning.world.StarterKitPreset diverKit = com.deadreckoning.world.StarterKitPreset.STANDARD;

    @Nullable
    private String latestExpeditionFolder = null;
    private boolean launching = false;
    @Nullable
    private String errorMessage = null;

    private final List<ClickZone> zones = new ArrayList<>();

    public ExpeditionSetupScreen(Screen parent) {
        super(Component.literal("ПОДГОТОВКА РЕЙСА"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        findLatestExpedition();
    }

    private void findLatestExpedition() {
        latestExpeditionFolder = null;
        try {
            LevelStorageSource src = Minecraft.getInstance().getLevelSource();
            LevelStorageSource.LevelCandidates candidates = src.findLevelCandidates();
            List<LevelSummary> summaries = src.loadLevelSummaries(candidates).join();
            summaries.stream()
                    .filter(s -> s.getLevelId().startsWith(PendingExpeditionConfig.WORLD_PREFIX))
                    .max(Comparator.comparingLong(LevelSummary::getLastPlayed))
                    .ifPresent(s -> latestExpeditionFolder = s.getLevelId());
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = (System.currentTimeMillis() - openedMs) / 1000.0F;
        DeadReckoningTitleScreen.renderCanyonDiorama(g, this.width, this.height, t);
        g.fill(0, 0, this.width, this.height, 0x6606080D);

        zones.clear();

        int pw = Math.min(540, this.width - 28);
        int ph = Math.min(312, this.height - 24);
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2;

        // Outer industrial dossier panel
        g.fill(px, py, px + pw, py + ph, COL_PANEL);
        drawBorder(g, px, py, pw, ph, COL_BORDER);
        g.fill(px, py, px + pw, py + 3, COL_AMBER);

        // Header
        g.drawString(this.font, "ПОДГОТОВКА РЕЙСА  //  DR-1047", px + 16, py + 10, COL_AMBER, true);
        boolean vs2 = ValkyrienCompat.isLoaded();
        String badge = vs2 ? "VS2 ✓" : "STD ФИЗИКА";
        int bw = this.font.width(badge);
        g.drawString(this.font, badge, px + pw - bw - 16, py + 10, vs2 ? COL_GREEN : 0xFFE5B454, false);

        int innerX = px + 16;
        int innerW = pw - 32;
        int tabW = (innerW - 8) / 2;
        drawActionButton(g, mouseX, mouseY, innerX, py + 23, tabW, 18,
                (setupTab == 0 ? "▶ " : "") + "1. ОСНОВНЫЕ И СЛОЖНОСТЬ",
                setupTab == 0 ? 0xEE2B1E0E : 0xDD141A24,
                setupTab == 0 ? COL_AMBER : COL_BORDER,
                setupTab == 0 ? 0xFFFFDC88 : 0xFFAAB7C6,
                () -> { click(1.1F); setupTab = 0; });
        drawActionButton(g, mouseX, mouseY, innerX + tabW + 8, py + 23, tabW, 18,
                (setupTab == 1 ? "▶ " : "") + "2. КАРТА, БАЛАНС И НАБОРЫ",
                setupTab == 1 ? 0xEE112826 : 0xDD141A24,
                setupTab == 1 ? COL_CYAN : COL_BORDER,
                setupTab == 1 ? 0xFFA6F7FF : 0xFFAAB7C6,
                () -> { click(1.1F); setupTab = 1; });

        int y = py + 48;
        if (setupTab == 1) {
            renderExtendedSetupTab(g, mouseX, mouseY, innerX, y, innerW);
        } else {
        // ── SECTION 1: GAME MODE & ROLE ──
        g.drawString(this.font, "1. РЕЖИМ ЭКСПЕДИЦИИ", innerX, y, 0xFF9FB0C4, false);
        y += 11;
        int halfW = (innerW - 10) / 2;
        drawSelectCard(g, mouseX, mouseY, innerX, y, halfW, 34, !coopLan, COL_AMBER,
                "ОДИНОЧНЫЙ РЕЙС", "Соло · полный доступ к кабине и вылазкам",
                () -> { coopLan = false; preferredRole = PlayerRole.DISPATCHER; });
        drawSelectCard(g, mouseX, mouseY, innerX + halfW + 10, y, halfW, 34, coopLan, COL_CYAN,
                "КООПЕРАТИВ (LAN)", "Авто-открытие сети для друзей после старта",
                () -> coopLan = true);
        y += 46;

        // ── SECTION 2: DIFFICULTY PRESETS ──
        g.drawString(this.font, "2. СЛОЖНОСТЬ И БАЛАНС", innerX, y, 0xFF9FB0C4, false);
        y += 12;
        int thirdW = (innerW - 16) / 3;
        ExpeditionDifficulty[] diffs = ExpeditionDifficulty.values();
        for (int i = 0; i < diffs.length; i++) {
            ExpeditionDifficulty d = diffs[i];
            int cx = innerX + i * (thirdW + 8);
            boolean sel = this.difficulty == d;
            boolean hov = inRect(mouseX, mouseY, cx, y, thirdW, 66);
            int bg = sel ? 0xEE1F222A : (hov ? 0xDD181F2A : COL_CARD);
            int brd = sel ? d.getAccentColor() : (hov ? 0xFF607085 : COL_BORDER);

            g.fill(cx, y, cx + thirdW, y + 66, bg);
            drawBorder(g, cx, y, thirdW, 66, brd);
            g.fill(cx, y, cx + thirdW, y + (sel ? 3 : 2), sel ? d.getAccentColor() : 0xFF333D4C);

            g.drawString(this.font, d.getTitleRu(), cx + 8, y + 8, d.getAccentColor(), true);
            g.drawString(this.font, d.getTagRu(), cx + thirdW - this.font.width(d.getTagRu()) - 8, y + 8, 0xFF8C9BAE, false);
            g.drawString(this.font, "Стена: " + String.format("%.2f м/с", d.getWallSpeedBps()), cx + 8, y + 23, 0xFFD5DDE6, false);
            g.drawString(this.font, "Топливо: " + d.getStartFuel() + " / 500", cx + 8, y + 35, 0xFFD5DDE6, false);
            String wearStr = "Износ: " + Math.round(d.getWearMult() * 100) + "% · Мобы: " + Math.round(d.getMobStatMult() * 100) + "%";
            g.drawString(this.font, wearStr, cx + 8, y + 48, 0xFF91A0B2, false);

            final ExpeditionDifficulty picked = d;
            Runnable pickAction = () -> {
                click(1.15F);
                this.difficulty = picked;
                this.startFuel = picked.getStartFuel();
                this.wallSpeedPreset = picked.toWallSpeedPreset();
            };
            zones.add(new ClickZone(cx, y, thirdW, 66, pickAction, pickAction));
        }
        y += 76;

        // ── SECTION 3: CANYON PARAMETERS ──
        g.drawString(this.font, "3. ПАРАМЕТРЫ КАНЬОНА", innerX, y, 0xFF9FB0C4, false);
        y += 12;
        int cellW = (innerW - 12) / 2;
        drawToggleRow(g, mouseX, mouseY, innerX, y, cellW, 24,
                "Аномалии каньона", anomalyPreset.getLabelRu(),
                anomalyPreset == PendingExpeditionConfig.AnomalyPreset.STORM ? 0xFFFF6655
                        : (anomalyPreset == PendingExpeditionConfig.AnomalyPreset.RARE ? COL_GREEN : COL_AMBER),
                () -> {
                    int next = (anomalyPreset.getIndex() + 1) % PendingExpeditionConfig.AnomalyPreset.values().length;
                    anomalyPreset = PendingExpeditionConfig.AnomalyPreset.byIndex(next);
                });
        drawToggleRow(g, mouseX, mouseY, innerX + cellW + 12, y, cellW, 24,
                "Семафорные заставы", switchesEnabled ? "ВКЛ" : "ВЫКЛ",
                switchesEnabled ? COL_GREEN : 0xFF8896A6,
                () -> switchesEnabled = !switchesEnabled);
        y += 30;
        drawToggleRow(g, mouseX, mouseY, innerX, y, cellW, 24,
                "Дождь и пепел", rainEnabled ? "ВКЛ" : "ВЫКЛ",
                rainEnabled ? COL_CYAN : 0xFF8896A6,
                () -> rainEnabled = !rainEnabled);
        drawToggleRow(g, mouseX, mouseY, innerX + cellW + 12, y, cellW, 24,
                "Вводная кат-сцена", playCutscene ? "ВКЛ" : "ВЫКЛ",
                playCutscene ? COL_AMBER : 0xFF8896A6,
                () -> playCutscene = !playCutscene);

        if (coopLan) {
            y += 28;
            drawToggleRow(g, mouseX, mouseY, innerX, y, innerW, 20,
                    "Стартовая роль хоста (друзья зайдут Ныряльщиками)",
                    preferredRole == PlayerRole.DIVER ? "НЫРЯЛЬЩИК" : "ДИСПЕТЧЕР",
                    preferredRole == PlayerRole.DIVER ? COL_CYAN : COL_GREEN,
                    () -> preferredRole = (preferredRole == PlayerRole.DISPATCHER ? PlayerRole.DIVER : PlayerRole.DISPATCHER));
        }
        } // end setupTab == 0

        if (errorMessage != null) {
            g.drawCenteredString(this.font, errorMessage, this.width / 2, py + ph - 52, 0xFFFF6655);
        } else {
            String mapNote = infiniteMode ? "Карта: бесконечная" : ("Финиш: " + targetDistanceMeters + " м");
            String note = mapNote + " · Наборы: " + dispatcherKit.getTitleRu() + " / " + diverKit.getTitleRu() + " · [K] лобби в игре";
            g.drawCenteredString(this.font, note, this.width / 2, py + ph - 50, 0xFF8AA0B6);
        }

        // ── BOTTOM ACTION BAR ──
        int btnY = py + ph - 36;
        int btnH = 26;
        drawActionButton(g, mouseX, mouseY, innerX, btnY, 92, btnH, "◀ НАЗАД", 0xFF151B24, COL_BORDER, 0xFFD0D9E4,
                () -> { click(0.9F); onClose(); });

        if (latestExpeditionFolder != null) {
            int contW = 148;
            drawActionButton(g, mouseX, mouseY, innerX + 100, btnY, contW, btnH, "↺ ПРОДОЛЖИТЬ РЕЙС",
                    0xDD13221A, 0xFF3FA86E, COL_GREEN, this::continueLatestExpedition);
        }

        int startW = latestExpeditionFolder != null ? Math.max(150, innerW - 256) : Math.max(190, innerW - 102);
        int startX = innerX + innerW - startW;
        drawActionButton(g, mouseX, mouseY, startX, btnY, startW, btnH,
                launching ? "ЗАПУСК..." : "▶  ЗАПУСТИТЬ СОСТАВ",
                0xEE2B1E0E, COL_AMBER, 0xFFFFDC88, this::launchFreshExpedition);

        DeadReckoningTitleScreen.renderScanlines(g, this.width, this.height);
    }

    private void launchFreshExpedition() {
        if (launching) return;
        launching = true;
        errorMessage = null;
        click(1.3F);

        try {
            Minecraft mc = Minecraft.getInstance();
            long now = System.currentTimeMillis();
            String folder = PendingExpeditionConfig.WORLD_PREFIX + (now / 1000L);
            String title = "DR-1047 · " + difficulty.getTitleRu();

            PendingExpeditionConfig.LaunchSpec spec = new PendingExpeditionConfig.LaunchSpec(
                    coopLan, preferredRole, difficulty, anomalyPreset,
                    switchesEnabled, rainEnabled, playCutscene, folder,
                    infiniteMode, targetDistanceMeters, startFuel, wallSpeedPreset,
                    mobStatPreset, lootMultPreset, trapsEnabled, dungeonsEnabled, radiationEnabled,
                    dispatcherKit, diverKit
            );
            PendingExpeditionConfig.armNewExpedition(spec);

            GameRules rules = new GameRules();
            LevelSettings settings = new LevelSettings(
                    title,
                    GameType.SURVIVAL,
                    difficulty.isHardcore(),
                    difficulty.getVanillaDifficulty(),
                    true,
                    rules,
                    WorldDataConfiguration.DEFAULT
            );
            long seed = new Random().nextLong();
            WorldOptions options = new WorldOptions(seed, true, false);
            ResourceKey<WorldPreset> canyonPreset = ResourceKey.create(
                    Registries.WORLD_PRESET,
                    new ResourceLocation(DeadReckoningMod.MOD_ID, "abyss_canyon")
            );

            mc.createWorldOpenFlows().createFreshLevel(
                    folder,
                    settings,
                    options,
                    regAccess -> regAccess.registryOrThrow(Registries.WORLD_PRESET)
                            .getOptional(canyonPreset)
                            .map(WorldPreset::createWorldDimensions)
                            .orElseGet(() -> WorldPresets.createNormalWorldDimensions(regAccess))
            );
        } catch (Throwable t) {
            DeadReckoningMod.LOGGER.error("Failed to launch expedition world", t);
            PendingExpeditionConfig.clear();
            errorMessage = "Ошибка запуска: " + t.getMessage();
            launching = false;
        }
    }

    private void continueLatestExpedition() {
        if (launching || latestExpeditionFolder == null) return;
        launching = true;
        click(1.2F);
        try {
            PendingExpeditionConfig.armContinueExpedition(latestExpeditionFolder);
            Minecraft.getInstance().createWorldOpenFlows().loadLevel(this, latestExpeditionFolder);
        } catch (Throwable t) {
            DeadReckoningMod.LOGGER.error("Failed to load saved expedition", t);
            errorMessage = "Не удалось открыть рейс: " + t.getMessage();
            launching = false;
        }
    }

    private void drawSelectCard(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                                boolean selected, int accent, String title, String sub, Runnable action) {
        boolean hov = inRect(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, selected ? 0xEE211E17 : (hov ? 0xDD18202B : COL_CARD));
        drawBorder(g, x, y, w, h, selected ? accent : (hov ? 0xFF607085 : COL_BORDER));
        g.fill(x + 1, y + 1, x + (selected ? 5 : 3), y + h - 1, selected ? accent : 0xFF394454);
        g.drawString(this.font, (selected ? "● " : "○ ") + title, x + 11, y + 9, selected ? accent : 0xFFD0D9E4, true);
        g.drawString(this.font, sub, x + 11, y + 22, 0xFF8B99AB, false);
        zones.add(new ClickZone(x, y, w, h, () -> { click(1.1F); action.run(); }, () -> { click(1.1F); action.run(); }));
    }

    private void renderExtendedSetupTab(GuiGraphics g, int mx, int my, int x, int y, int w) {
        int cw = (w - 10) / 2;
        g.drawString(this.font, "КАРТА И ФИНИШ  (по кнопке длины: ПКМ +500м | ЛКМ −500м)", x, y, 0xFF9FB0C4, false);
        y += 11;
        drawToggleRow(g, mx, my, x, y, cw, 22,
                "Режим карты", infiniteMode ? "БЕСКОНЕЧНАЯ" : "ДО ФИНИША",
                infiniteMode ? COL_CYAN : COL_AMBER,
                () -> infiniteMode = !infiniteMode);
        drawDualRow(g, mx, my, x + cw + 10, y, cw, 22,
                "Длина (ПКМ +500)", infiniteMode ? (targetDistanceMeters + "м (выкл)") : (targetDistanceMeters + " м"),
                infiniteMode ? 0xFF7D8C9F : 0xFFFFDD66,
                () -> {
                    infiniteMode = false;
                    targetDistanceMeters -= com.deadreckoning.world.GameStateSavedData.TARGET_DISTANCE_STEP;
                    if (targetDistanceMeters < com.deadreckoning.world.GameStateSavedData.MIN_TARGET_DISTANCE)
                        targetDistanceMeters = com.deadreckoning.world.GameStateSavedData.MAX_TARGET_DISTANCE;
                },
                () -> {
                    infiniteMode = false;
                    targetDistanceMeters += com.deadreckoning.world.GameStateSavedData.TARGET_DISTANCE_STEP;
                    if (targetDistanceMeters > com.deadreckoning.world.GameStateSavedData.MAX_TARGET_DISTANCE)
                        targetDistanceMeters = com.deadreckoning.world.GameStateSavedData.MIN_TARGET_DISTANCE;
                });

        y += 28;
        g.drawString(this.font, "БАЛАНС И ПРАВИЛА  (ПКМ + | ЛКМ −)", x, y, 0xFF9FB0C4, false);
        y += 11;
        String spdStr = String.format(java.util.Locale.ROOT, "%s (%.2f)",
                com.deadreckoning.world.GameStateSavedData.WALL_SPEED_LABELS[wallSpeedPreset],
                com.deadreckoning.world.GameStateSavedData.WALL_SPEED_PRESETS[wallSpeedPreset]);
        drawDualRow(g, mx, my, x, y, cw, 20, "Скорость стены", spdStr, 0xFFFF7766,
                () -> wallSpeedPreset = Math.floorMod(wallSpeedPreset - 1, com.deadreckoning.world.GameStateSavedData.WALL_SPEED_PRESETS.length),
                () -> wallSpeedPreset = Math.floorMod(wallSpeedPreset + 1, com.deadreckoning.world.GameStateSavedData.WALL_SPEED_PRESETS.length));
        drawDualRow(g, mx, my, x + cw + 10, y, cw, 20, "Старт. топливо", startFuel + " / 500", COL_AMBER,
                () -> startFuel = startFuel <= 100 ? 500 : startFuel - 50,
                () -> startFuel = startFuel >= 500 ? 100 : startFuel + 50);
        y += 24;
        drawDualRow(g, mx, my, x, y, cw, 20, "Сила мобов",
                com.deadreckoning.world.GameStateSavedData.MOB_STAT_LABELS[mobStatPreset], 0xFFFF8866,
                () -> mobStatPreset = Math.floorMod(mobStatPreset - 1, com.deadreckoning.world.GameStateSavedData.MOB_STAT_PRESETS.length),
                () -> mobStatPreset = Math.floorMod(mobStatPreset + 1, com.deadreckoning.world.GameStateSavedData.MOB_STAT_PRESETS.length));
        drawDualRow(g, mx, my, x + cw + 10, y, cw, 20, "Множитель лута",
                com.deadreckoning.world.GameStateSavedData.LOOT_MULT_LABELS[lootMultPreset], COL_GREEN,
                () -> lootMultPreset = Math.floorMod(lootMultPreset - 1, com.deadreckoning.world.GameStateSavedData.LOOT_MULT_PRESETS.length),
                () -> lootMultPreset = Math.floorMod(lootMultPreset + 1, com.deadreckoning.world.GameStateSavedData.LOOT_MULT_PRESETS.length));
        y += 24;
        drawToggleRow(g, mx, my, x, y, cw, 20, "Данжи и боссы", dungeonsEnabled ? "ВКЛ" : "ВЫКЛ",
                dungeonsEnabled ? 0xFFD06BFF : 0xFF8896A6, () -> dungeonsEnabled = !dungeonsEnabled);
        drawToggleRow(g, mx, my, x + cw + 10, y, cw, 20, "Радиация Дисп.", radiationEnabled ? "ВКЛ" : "ВЫКЛ",
                radiationEnabled ? COL_AMBER : COL_GREEN, () -> radiationEnabled = !radiationEnabled);

        y += 27;
        g.drawString(this.font, "СТАРТОВЫЕ НАБОРЫ РЕСУРСОВ  (ЛКМ / ПКМ — сменить)", x, y, COL_AMBER, false);
        y += 11;
        drawDualRow(g, mx, my, x, y, w, 24,
                "ДИСПЕТЧЕР · " + dispatcherKit.getSummaryRu(), dispatcherKit.getTitleRu(), dispatcherKit.getAccentColor(),
                () -> dispatcherKit = dispatcherKit.step(-1), () -> dispatcherKit = dispatcherKit.step(1));
        y += 27;
        drawDualRow(g, mx, my, x, y, w, 24,
                "НЫРЯЛЬЩИК · " + diverKit.getSummaryRu(), diverKit.getTitleRu(), diverKit.getAccentColor(),
                () -> diverKit = diverKit.step(-1), () -> diverKit = diverKit.step(1));
    }

    private void drawDualRow(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                             String label, String val, int valColor, Runnable left, Runnable right) {
        boolean hov = inRect(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hov ? 0xEE1A222E : COL_CARD);
        drawBorder(g, x, y, w, h, hov ? valColor : COL_BORDER);
        g.drawString(this.font, label, x + 8, y + (h - 8) / 2, 0xFFC5D0DC, false);
        int vw = this.font.width(val);
        g.drawString(this.font, val, x + w - vw - 8, y + (h - 8) / 2, valColor, true);
        zones.add(new ClickZone(x, y, w, h,
                () -> { click(1.0F); left.run(); },
                () -> { click(1.3F); right.run(); }));
    }

    private void drawToggleRow(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                               String label, String val, int valColor, Runnable action) {
        drawDualRow(g, mx, my, x, y, w, h, label, val, valColor, action, action);
    }

    private void drawActionButton(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                                  String label, int bg, int border, int textCol, Runnable action) {
        boolean hov = inRect(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hov ? brighten(bg) : bg);
        drawBorder(g, x, y, w, h, hov ? textCol : border);
        g.drawCenteredString(this.font, label, x + w / 2, y + (h - 8) / 2, hov ? 0xFFFFFFFF : textCol);
        zones.add(new ClickZone(x, y, w, h, action, action));
    }

    private static int brighten(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 22);
        int gr = Math.min(255, ((argb >>> 8) & 0xFF) + 22);
        int b = Math.min(255, (argb & 0xFF) + 22);
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 || button == 1) {
            for (ClickZone z : zones) {
                if (inRect(mouseX, mouseY, z.x, z.y, z.w, z.h)) {
                    if (button == 1) z.rightAction.run();
                    else z.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    private record ClickZone(int x, int y, int w, int h, Runnable action, Runnable rightAction) {
    }
}
