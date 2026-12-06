package com.deadreckoning.client;

import com.deadreckoning.registry.ModItems;
import com.deadreckoning.registry.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

/**
 * Two-act voiced Russian cinematic mini-film (~83 seconds total):
 * <ul>
 *   <li><b>Act I (0.0 – 41.6s, {@code intro_narration.ogg}):</b> Animated backstory of the Rift,
 *       the Void Wall, toxic canyon skies, watchtowers, and armored locomotive DR-1047.</li>
 *   <li><b>Act II (41.6 – 82.9s, {@code intro_briefing.ogg}):</b> Interactive illustrated equipment &
 *       onboard systems briefing showing every custom mod item icon and role tip.</li>
 * </ul>
 * Supports {@code ← / →} or clickable tabs to jump between acts/slides, {@code P} to pause,
 * and {@code SPACE / ESC} (or right-click) to enter the expedition immediately.
 */
public class IntroCutsceneScreen extends Screen {
    private static final float ACT1_DURATION = 41.6F;
    private static final float ACT2_DURATION = 41.3F;
    private static final float TOTAL_DURATION = ACT1_DURATION + ACT2_DURATION + 1.4F;

    private static final ChapterCard[] ACT1_CARDS = {
            new ChapterCard(0.5F, 8.8F, "АРХИВНАЯ ЗАПИСЬ  ·  ГОД V",
                    "Пятый год после разлома…", 0),
            new ChapterCard(9.2F, 18.5F, "ОБЪЕКТ: СТЕНА ПУСТОТЫ",
                    "Западный горизонт стёрт. Она не останавливается.", 1),
            new ChapterCard(19.0F, 28.0F, "НЕБО НАД КАНЬОНОМ",
                    "Излучение убивает без бронированного купола и скафандра.", 2),
            new ChapterCard(28.5F, 36.2F, "ЭКИПАЖ СОСТАВА DR-1047",
                    "Диспетчер ведёт локомотив. Ныряльщик добывает топливо на тросе.", 3),
            new ChapterCard(36.6F, 41.5F, "ДИРЕКТИВА ПОСЛЕДНЕГО РЕЙСА",
                    "Рельсы ведут только на восток.", 4)
    };

    private static final BriefingSlide[] SLIDES = {
            new BriefingSlide(0.0F, 8.6F, "I · МЕДИЦИНА И СПАСЕНИЕ",
                    "Экипировка выживания при столкновении с тварями каньона",
                    new ItemCard[]{
                            new ItemCard(ModItems.MED_INJECTOR, "Мед-инъектор", "Срабатывает АВТО при уроне", "или ПКМ для экстренного хила", 0xFF44EE88),
                            new ItemCard(ModItems.REVIVE_BEACON, "Маяк-реаниматор", "Возвращает павшего напарника", "Крафт: 2 Ядра + Ячейка", 0xFFFF6677),
                            new ItemCard(ModItems.RATION_PACK, "Сухпаёк DR", "Сытный армейский рацион", "Восстанавливает голод в пути", 0xFFE8B860)
                    }),
            new BriefingSlide(8.6F, 17.2F, "II · ЗАЩИТА, ВОЗДУХ И СВЯЗЬ",
                    "Незаменимо для вылазок на боковые мосты и работы Диспетчера",
                    new ItemCard[]{
                            new ItemCard(ModItems.SKY_SHIELD_VISOR, "Экран «Купол»", "Защищает Диспетчера от неба", "30 сек щита на каждый заряд", 0xFF4CEEFF),
                            new ItemCard(ModItems.OXYGEN_CANISTER, "Баллон O₂", "+55% кислорода Ныряльщику", "Спасёт при обрыве троса", 0xFF55DDFF),
                            new ItemCard(ModItems.SIGNAL_FLARE, "Сигнальный маяк", "Помечает точку на сонаре", "Ориентир для экипажа в дыму", 0xFFFFD24A)
                    }),
            new BriefingSlide(17.2F, 24.4F, "III · ИНСТРУМЕНТЫ И БОЙ",
                    "Промышленный сплав Бездны против Сталкеров, Призраков и Клещей",
                    new ItemCard[]{
                            new ItemCard(ModItems.WRENCH_BLADE, "Ключ-тесак", "Тяжёлый клинок ближнего боя", "ПКМ по узлу поезда: +18% ремонта", 0xFFFF9944),
                            new ItemCard(ModItems.RIVET_PICK, "Заклёпочная кирка", "Быстрая добыча руды и камня", "Работает в глубоких гротах", 0xFFB0C8DC)
                    }),
            new BriefingSlide(24.4F, 33.2F, "IV · ТОПЛИВО И РЕСУРСЫ",
                    "Заправляйте топку локомотива и собирайте сырьё в хранилищах",
                    new ItemCard[]{
                            new ItemCard(ModItems.COAL_BRIQUETTE, "Угольный брикет", "Основное топливо для топки", "ПКМ по топке (Shift — всё)", 0xFFD49250),
                            new ItemCard(ModItems.REFINED_FUEL_CELL, "Топливная ячейка", "Концентрированный заряд", "Даёт большой запас хода", 0xFF66FFAA),
                            new ItemCard(ModItems.ABYSS_SCRAP, "Лом Бездны", "Ремонт узлов (+50%) и апгрейды", "Выпадает с мобов и ящиков", 0xFFAABBCC),
                            new ItemCard(ModItems.ABYSS_CORE, "Ядро Бездны", "Редкое ядро для улучшений", "и крафта Реаниматора", 0xFFC866FF)
                    }),
            new BriefingSlide(33.2F, 42.0F, "V · БОРТ ПОЕЗДА И ЧЁРНЫЕ ЯЩИКИ",
                    "Следите за узлами, сбрасывайте клещей песком [SAND] и слушайте архив",
                    new ItemCard[]{
                            new ItemCard(ModItems.REPAIR_NODE_ITEM, "Узлы ремонта", "Котёл, тормоза и сонар", "Чините Ломом Бездны (+50%)", 0xFFFF8833),
                            new ItemCard(ModItems.UPGRADE_STATION_ITEM, "Станция апгрейда", "5 веток улучшений во 2-м вагоне", "Трос, котёл, свет, броня, O₂", 0xFFFFC840),
                            new ItemCard(ModItems.BLACK_BOX_ITEM, "Чёрный ящик", "Ищите в хранилищах каньона", "Внутри кассета и ресурсы", 0xFFFF6622),
                            new ItemCard(ModItems.CASSETTE_DECK_ITEM, "Кассетник", "Вставьте кассету ПКМ в рубке", "Прослушайте записи рейсов", 0xFF66EE99)
                    })
    };

    private float elapsedSec = 0.0F;
    private long lastTickMs = 0L;
    private boolean paused = false;
    private boolean act1Started = false;
    private boolean act2Started = false;
    private SoundInstance activeSound;

    public IntroCutsceneScreen() {
        super(Component.literal("Dead Reckoning — Мини-фильм"));
    }

    @Override
    protected void init() {
        super.init();
        if (lastTickMs == 0L) {
            lastTickMs = System.currentTimeMillis();
            playActSound(1);
        }
    }

    private void playActSound(int act) {
        stopActiveSound();
        if (this.minecraft == null) return;
        if (act == 1) {
            act1Started = true;
            this.activeSound = SimpleSoundInstance.forUI(ModSounds.INTRO_NARRATION.get(), 1.0F, 1.0F);
        } else {
            act2Started = true;
            this.activeSound = SimpleSoundInstance.forUI(ModSounds.INTRO_BRIEFING.get(), 1.0F, 1.0F);
        }
        this.minecraft.getSoundManager().play(this.activeSound);
    }

    private void stopActiveSound() {
        if (this.minecraft != null && this.activeSound != null) {
            this.minecraft.getSoundManager().stop(this.activeSound);
            this.activeSound = null;
        }
    }

    private void jumpToAct2Slide(int slideIdx) {
        int clamped = Mth.clamp(slideIdx, 0, SLIDES.length - 1);
        boolean wasAct1 = elapsedSec < ACT1_DURATION;
        elapsedSec = ACT1_DURATION + SLIDES[clamped].startSec() + 0.05F;
        if (wasAct1 || !act2Started) {
            playActSound(2);
        }
    }

    private int currentSlideIndex() {
        float t2 = elapsedSec - ACT1_DURATION;
        for (int i = 0; i < SLIDES.length; i++) {
            if (t2 >= SLIDES[i].startSec() && t2 < SLIDES[i].endSec()) return i;
        }
        return SLIDES.length - 1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1F, (now - lastTickMs) * 0.001F);
        lastTickMs = now;
        if (!paused) {
            elapsedSec += dt;
        }

        if (!act2Started && elapsedSec >= ACT1_DURATION) {
            playActSound(2);
        }
        if (elapsedSec >= TOTAL_DURATION) {
            this.onClose();
            return;
        }

        float globalAlpha = 1.0F;
        if (elapsedSec < 1.1F) {
            globalAlpha = elapsedSec / 1.1F;
        } else if (elapsedSec > TOTAL_DURATION - 1.2F) {
            globalAlpha = Mth.clamp((TOTAL_DURATION - elapsedSec) / 1.2F, 0.0F, 1.0F);
        }

        int w = this.width;
        int h = this.height;
        int barH = Math.max(26, Math.min(38, h / 9));

        int bgA = Math.round(globalAlpha * 244);
        g.fill(0, 0, w, h, (bgA << 24) | 0x06080C);

        boolean inAct2 = elapsedSec >= ACT1_DURATION;
        if (!inAct2) {
            renderAct1Story(g, w, h, barH, elapsedSec, globalAlpha);
        } else {
            renderAct2Briefing(g, w, h, barH, elapsedSec - ACT1_DURATION, globalAlpha);
        }

        // Subtle CRT film scanlines
        int scanCol = (Math.round(globalAlpha * 11) << 24) | 0xFFFFFF;
        for (int sy = barH; sy < h - barH; sy += 4) {
            g.fill(0, sy, w, sy + 1, scanCol);
        }

        // Cinema letterbox bars
        int barCol = (Math.round(globalAlpha * 255) << 24);
        g.fill(0, 0, w, barH, barCol);
        g.fill(0, h - barH, w, h, barCol);
        int borderAccent = inAct2 ? 0x3A9C6A : 0x8E2B2B;
        int lineCol = (Math.round(globalAlpha * 130) << 24) | borderAccent;
        g.fill(0, barH, w, barH + 1, lineCol);
        g.fill(0, h - barH - 1, w, h - barH, lineCol);

        // Top recording & act bar
        int textA = Math.max(12, Math.round(globalAlpha * 240));
        boolean recBlink = !paused && ((int) (elapsedSec * 2.0F) & 1) == 0;
        g.fill(14, barH / 2 - 2, 19, barH / 2 + 3, (textA << 24) | (paused ? 0xFFCC33 : (recBlink ? (inAct2 ? 0x33EE88 : 0xFF3328) : 0x442020)));
        String header = inAct2 ? "АКТ II / II  ·  ИНСТРУКТАЖ ПО СНАРЯЖЕНИЮ DR-1047" : "АКТ I / II  ·  БОРТОВОЙ САМОПИСЕЦ DR-1047";
        g.drawString(this.font, paused ? header + "  [ПАУЗА]" : header, 26, barH / 2 - 4,
                (textA << 24) | (inAct2 ? 0xA8F0C4 : 0xD4C5B8), false);

        float durTotal = ACT1_DURATION + ACT2_DURATION;
        String timer = String.format("%02d:%02d / %02d:%02d",
                (int) Math.min(elapsedSec, durTotal) / 60, (int) Math.min(elapsedSec, durTotal) % 60,
                (int) durTotal / 60, (int) durTotal % 60);
        g.drawString(this.font, timer, w - this.font.width(timer) - 14, barH / 2 - 4, (textA << 24) | 0x908A84, false);

        // Bottom live dual-segment progress bar (red Act I + emerald Act II)
        int act1W = Math.round(w * (ACT1_DURATION / durTotal));
        int progW = Math.round(w * Mth.clamp(elapsedSec / durTotal, 0.0F, 1.0F));
        g.fill(0, h - 3, Math.min(progW, act1W), h, (textA << 24) | 0xCC3328);
        if (progW > act1W) {
            g.fill(act1W, h - 3, progW, h, (textA << 24) | 0x34D87A);
        }
        g.fill(act1W, h - 5, act1W + 1, h, (textA << 24) | 0xFFFFFF);

        // Bottom controls bar
        String nextLabel = inAct2
                ? (currentSlideIndex() < SLIDES.length - 1 ? "[→] След. слайд" : "[→] В игру")
                : "[→] К предметам";
        String hint = "[←] Назад   •   " + nextLabel + "   •   [P] Пауза   •   [SPACE / ESC] Пропустить";
        g.drawCenteredString(this.font, hint, w / 2, h - barH / 2 - 4,
                (Math.max(12, Math.round(globalAlpha * 185)) << 24) | 0xAAA4A0);
    }

    private void renderAct1Story(GuiGraphics g, int w, int h, int barH, float t, float alpha) {
        int horizonY = h / 2 + 12;

        // Animated canyon cliffs silhouette in background
        int cliffA = Math.round(alpha * 95);
        for (int i = 0; i < 12; i++) {
            int cx = ((i * (w / 10)) - (int) ((t * 14.0F) % (w / 10)));
            int ch = 26 + ((i * 37) % 44);
            g.fill(cx, horizonY - ch, cx + w / 9, horizonY, (cliffA << 24) | 0x10151E);
        }

        // Slanted canyon rain streaks
        int rainA = Math.round(alpha * 42);
        int rainCol = (rainA << 24) | 0x8AA6C0;
        for (int r = 0; r < 34; r++) {
            int rx = (r * 73 + (int) (t * 95)) % w;
            int ry = barH + ((r * 59 + (int) (t * 210)) % Math.max(10, h - barH * 2));
            g.fill(rx, ry, rx + 1, ry + 7, rainCol);
        }

        // Approaching crimson-violet Void Wall on the left
        int wallSpread = (int) (w * Mth.clamp(0.15F + (t / ACT1_DURATION) * 0.25F, 0.15F, 0.40F));
        float pulse = 0.80F + 0.20F * Mth.sin(t * 2.6F);
        for (int i = 0; i < 6; i++) {
            int bandW = wallSpread - i * (wallSpread / 7);
            int a = Math.round(alpha * pulse * (15 + i * 7));
            g.fill(0, barH, bandW, h - barH, (a << 24) | (i > 3 ? 0x7A1434 : 0x2E0A22));
        }

        // Glowing toxic sky band during card #2 (19..28s)
        if (t > 17.5F && t < 29.0F) {
            float skyGlow = Mth.sin(Mth.clamp((t - 17.5F) / 11.5F, 0.0F, 1.0F) * (float) Math.PI);
            int sa = Math.round(alpha * skyGlow * 48);
            g.fill(0, barH, w, barH + (h - barH * 2) / 3, (sa << 24) | 0x3A8866);
        }

        // Viaduct arch pillars & receding steel rails
        int pillarCol = (Math.round(alpha * 70) << 24) | 0x222832;
        int pOff = (int) ((t * 24.0F) % 68.0F);
        for (int px = -pOff; px < w; px += 68) {
            g.fill(px, horizonY + 10, px + 10, h - barH, pillarCol);
        }
        g.fill(0, horizonY, w, horizonY + 2, (Math.round(alpha * 115) << 24) | 0x6A7888);
        g.fill(0, horizonY + 8, w, horizonY + 10, (Math.round(alpha * 115) << 24) | 0x525E6B);
        int tieOff = (int) ((t * 42.0F) % 20.0F);
        for (int tx = -tieOff; tx < w; tx += 20) {
            g.fill(tx, horizonY + 2, tx + 4, horizonY + 8, (Math.round(alpha * 65) << 24) | 0x464E59);
        }

        // 3-car armored locomotive DR-1047 silhouette with steam plume & headlight cone!
        int locoX = (int) (w * (0.26F + 0.46F * Mth.clamp(t / ACT1_DURATION, 0.0F, 1.0F)));
        int la = Math.round(alpha * 225);
        // Car 3 flatcar + Car 2 workshop + Car 1 locomotive
        g.fill(locoX - 88, horizonY - 5, locoX - 66, horizonY, (la << 24) | 0x1A1E24);
        g.fill(locoX - 88, horizonY - 7, locoX - 85, horizonY - 5, (la << 24) | 0xEE2222); // red tail lamp
        g.fill(locoX - 62, horizonY - 12, locoX - 32, horizonY, (la << 24) | 0x1D2228);
        g.fill(locoX - 60, horizonY - 5, locoX - 34, horizonY - 3, (la << 24) | 0x9C2022);
        // Warm glowing windows on Car 2
        g.fill(locoX - 55, horizonY - 9, locoX - 49, horizonY - 6, (la << 24) | 0xFFCC66);
        g.fill(locoX - 44, horizonY - 9, locoX - 38, horizonY - 6, (la << 24) | 0xFFCC66);
        // Locomotive cab & boiler
        g.fill(locoX - 28, horizonY - 14, locoX, horizonY, (la << 24) | 0x1B2026);
        g.fill(locoX - 27, horizonY - 6, locoX - 1, horizonY - 4, (la << 24) | 0xB82426);
        g.fill(locoX - 10, horizonY - 11, locoX - 3, horizonY - 8, (la << 24) | 0xFFEE88);
        // Rising white steam puffs
        for (int s = 0; s < 5; s++) {
            float sp = ((t * 1.4F + s * 0.2F) % 1.0F);
            int sx = locoX - 22 - (int) (sp * 36);
            int sy = horizonY - 16 - (int) (sp * 20);
            int sr = 2 + (int) (sp * 4);
            int sa = Math.round(alpha * (1.0F - sp) * 110);
            g.fill(sx - sr, sy - sr, sx + sr, sy + sr, (sa << 24) | 0xD0DAE4);
        }
        // Headlight cone ahead (+X)
        for (int b = 0; b < 6; b++) {
            int ba = Math.round(alpha * (58 - b * 9));
            g.fill(locoX + b * 15, horizonY - 10 - b, locoX + (b + 1) * 15, horizonY + 1 + b, (ba << 24) | 0xFFCE6A);
        }

        // Distant twin red watchtower eyes
        int eyeA = Math.round(alpha * (145 + 65 * Mth.sin(t * 1.8F)));
        g.fill(w - w / 4, horizonY - 42, w - w / 4 + 3, horizonY - 39, (eyeA << 24) | 0xFF2822);
        g.fill(w - w / 4 + 8, horizonY - 42, w - w / 4 + 11, horizonY - 39, (eyeA << 24) | 0xFF2822);

        g.drawCenteredString(this.font, "DEAD RECKONING", w / 2, barH + 16,
                (Math.max(12, Math.round(alpha * 220)) << 24) | 0xEFE0D4);
        g.drawCenteredString(this.font, "ABYSSAL RAIL  ·  v2.2", w / 2, barH + 28,
                (Math.max(12, Math.round(alpha * 125)) << 24) | 0xC85A4A);

        for (ChapterCard card : ACT1_CARDS) {
            if (t >= card.startSec && t <= card.endSec) {
                float localA = 1.0F;
                if (t - card.startSec < 0.65F) localA = (t - card.startSec) / 0.65F;
                else if (card.endSec - t < 0.65F) localA = (card.endSec - t) / 0.65F;
                int ca = Math.max(12, Math.round(alpha * localA * 245));
                g.drawCenteredString(this.font, card.tag, w / 2, horizonY + 26, (ca << 24) | 0xD85A4A);
                g.drawCenteredString(this.font, card.caption, w / 2, horizonY + 40, (ca << 24) | 0xF4EAE0);
                break;
            }
        }

        drawWaveform(g, w, h - barH - 16, t, alpha, 0xD46A4A, !paused && t > 0.3F);
    }

    private void renderAct2Briefing(GuiGraphics g, int w, int h, int barH, float t2, float alpha) {
        // Subtle green-amber technical blueprint grid
        int gridCol = (Math.round(alpha * 18) << 24) | 0x38D882;
        for (int gx = 0; gx < w; gx += 28) g.fill(gx, barH, gx + 1, h - barH, gridCol);
        for (int gy = barH; gy < h - barH; gy += 28) g.fill(0, gy, w, gy + 1, gridCol);

        int idx = currentSlideIndex();
        BriefingSlide slide = SLIDES[idx];
        float localA = 1.0F;
        if (t2 - slide.startSec() < 0.35F) localA = Mth.clamp((t2 - slide.startSec()) / 0.35F, 0.0F, 1.0F);
        int ca = Math.max(16, Math.round(alpha * localA * 248));

        // Slide indicator pills at top
        int pillW = 24;
        int pillGap = 6;
        int totalPW = SLIDES.length * pillW + (SLIDES.length - 1) * pillGap;
        int px0 = (w - totalPW) / 2;
        int py0 = barH + 10;
        for (int i = 0; i < SLIDES.length; i++) {
            int col = i == idx ? 0xFF42F08C : (i < idx ? 0xFF1F6E42 : 0xFF1D2428);
            g.fill(px0 + i * (pillW + pillGap), py0, px0 + i * (pillW + pillGap) + pillW, py0 + 4, col);
        }

        // Slide title & subtitle
        g.drawCenteredString(this.font, slide.title(), w / 2, barH + 22, (ca << 24) | 0x56FF9A);
        g.drawCenteredString(this.font, slide.subtitle(), w / 2, barH + 35, (ca << 24) | 0xB8CCC0);

        // Render responsive grid of real 3D/2D item cards!
        ItemCard[] items = slide.items();
        int n = items.length;
        int cols = n <= 3 ? n : 2;
        int rows = (n + cols - 1) / cols;
        int cardW = Math.min(184, (w - 36 - (cols - 1) * 10) / cols);
        int cardH = rows == 1 ? 84 : 58;
        int gapX = 10;
        int gapY = 10;
        int gridW = cols * cardW + (cols - 1) * gapX;
        int gridH = rows * cardH + (rows - 1) * gapY;
        int startX = (w - gridW) / 2;
        int startY = barH + 50 + Math.max(0, (h - barH * 2 - 84 - gridH) / 2);

        for (int i = 0; i < n; i++) {
            ItemCard card = items[i];
            int col = i % cols;
            int row = i / cols;
            int cx = startX + col * (cardW + gapX);
            int cy = startY + row * (cardH + gapY);

            int cardBg = (Math.round(alpha * localA * 215) << 24) | 0x0A1512;
            int accent = (ca << 24) | (card.accentRgb() & 0xFFFFFF);
            g.fill(cx, cy, cx + cardW, cy + cardH, cardBg);
            drawBorder(g, cx, cy, cardW, cardH, accent);
            g.fill(cx + 1, cy + 1, cx + cardW - 1, cy + 4, accent);

            ItemStack stack = new ItemStack(card.item().get());
            if (rows == 1) {
                // Tall centered showcase card with 2× crisp scaled icon!
                g.pose().pushPose();
                g.pose().translate(cx + cardW / 2.0F - 16.0F, cy + 11.0F, 0.0F);
                g.pose().scale(2.0F, 2.0F, 1.0F);
                g.renderItem(stack, 0, 0);
                g.pose().popPose();

                g.drawCenteredString(this.font, card.name(), cx + cardW / 2, cy + 48, accent);
                g.drawCenteredString(this.font, card.line1(), cx + cardW / 2, cy + 60, (ca << 24) | 0xE6F2EC);
                g.drawCenteredString(this.font, card.line2(), cx + cardW / 2, cy + 71, (ca << 24) | 0x9BB4A8);
            } else {
                // Wide 2×2 card with 2× icon on left + crisp Russian text on right
                g.pose().pushPose();
                g.pose().translate(cx + 9.0F, cy + (cardH - 32) / 2.0F + 1.0F, 0.0F);
                g.pose().scale(2.0F, 2.0F, 1.0F);
                g.renderItem(stack, 0, 0);
                g.pose().popPose();

                int tx = cx + 46;
                g.drawString(this.font, card.name(), tx, cy + 11, accent, false);
                g.drawString(this.font, card.line1(), tx, cy + 25, (ca << 24) | 0xE6F2EC, false);
                g.drawString(this.font, card.line2(), tx, cy + 37, (ca << 24) | 0x9BB4A8, false);
            }
        }

        drawWaveform(g, w, h - barH - 14, t2, alpha, 0x3CE886, !paused && t2 < ACT2_DURATION);
    }

    private void drawWaveform(GuiGraphics g, int w, int cy, float t, float alpha, int rgb, boolean speaking) {
        int bars = 26;
        int wfW = bars * 5;
        int wfX = (w - wfW) / 2;
        int wa = Math.round(alpha * 150);
        for (int i = 0; i < bars; i++) {
            float wave = speaking
                    ? Math.abs(Mth.sin(t * 6.0F + i * 0.68F) * Mth.cos(t * 2.8F - i * 0.44F))
                    : 0.08F;
            int bh = Math.max(2, Math.round(wave * 10.0F));
            g.fill(wfX + i * 5, cy - bh / 2, wfX + i * 5 + 3, cy + bh / 2 + 1, (wa << 24) | rgb);
        }
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
            this.onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_P) {
            paused = !paused;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) {
            advanceStep();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) {
            rewindStep();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void advanceStep() {
        if (elapsedSec < ACT1_DURATION) {
            jumpToAct2Slide(0);
        } else {
            int cur = currentSlideIndex();
            if (cur < SLIDES.length - 1) {
                jumpToAct2Slide(cur + 1);
            } else {
                this.onClose();
            }
        }
    }

    private void rewindStep() {
        if (elapsedSec < ACT1_DURATION) {
            elapsedSec = 0.0F;
            playActSound(1);
        } else {
            int cur = currentSlideIndex();
            if (cur > 0) {
                jumpToAct2Slide(cur - 1);
            } else {
                elapsedSec = 0.0F;
                act2Started = false;
                playActSound(1);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            this.onClose();
            return true;
        }
        if (button == 0) {
            advanceStep();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        stopActiveSound();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record ChapterCard(float startSec, float endSec, String tag, String caption, int scene) {}
    private record BriefingSlide(float startSec, float endSec, String title, String subtitle, ItemCard[] items) {}
    private record ItemCard(Supplier<Item> item, String name, String line1, String line2, int accentRgb) {}
}
