package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.network.LobbyActionPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.registry.ModSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

/**
 * Full-screen cinematic Russian Ending Lore Mini-Film («ПОСЛЕДНИЙ СИГНАЛ · КАНАЛ 04»).
 * <p>
 * Plays 8 hand-crafted painterly 1024×576 widescreen film frames with smooth cross-fades,
 * organic Ken Burns pan &amp; zoom camera work, dynamic mood particles (cold canyon ash,
 * rising purple Rift embers, cryo frost, rain streaks, warm golden dawn dust), 2.39:1
 * cinema letterboxing, film grain, subtle CRT scanlines, synchronized per-sentence Russian
 * subtitles, and a quiet, rough, calm, tired masculine voiceover ({@code ending_01..08.ogg}).
 * <p>
 * Concludes on an interactive Epilogue Dossier card with replay, return-to-lobby, and close buttons.
 */
public class EndingCutsceneScreen extends Screen {
    private static final int TEX_W = 1024;
    private static final int TEX_H = 576;

    // Subtle pitch drop (-6%) + intimate quiet volume for a deep, weathered, tired, calm radio voice.
    private static final float VOICE_PITCH = 0.94F;
    private static final float VOICE_VOLUME = 0.78F;
    private static final float CROSSFADE_SEC = 1.65F;

    private static final ResourceLocation FRAME_0 = DeadReckoningMod.id("textures/gui/cutscene/frame_0.png");
    private static final ResourceLocation FRAME_1 = DeadReckoningMod.id("textures/gui/cutscene/frame_1.png");
    private static final ResourceLocation FRAME_2 = DeadReckoningMod.id("textures/gui/cutscene/frame_2.png");
    private static final ResourceLocation FRAME_3 = DeadReckoningMod.id("textures/gui/cutscene/frame_3.png");
    private static final ResourceLocation FRAME_4 = DeadReckoningMod.id("textures/gui/cutscene/frame_4.png");
    private static final ResourceLocation FRAME_5 = DeadReckoningMod.id("textures/gui/cutscene/frame_5.png");
    private static final ResourceLocation FRAME_6 = DeadReckoningMod.id("textures/gui/cutscene/frame_6.png");
    private static final ResourceLocation FRAME_7 = DeadReckoningMod.id("textures/gui/cutscene/frame_7.png");

    private enum ParticleMood {
        ASH_GREY,
        RIFT_VIOLET,
        VOID_STORM,
        CRYO_FROST,
        RAIN_SLANT,
        MIST_RAIN,
        DAWN_GOLD,
        LANTERN_EMBER
    }

    private record SubtitleCue(float startSec, float endSec, String text) {}

    private record SceneDef(
            String chapterCode,
            String chapterTitle,
            ResourceLocation texture,
            Supplier<SoundEvent> voiceSound,
            float durationSec,
            float zoomStart,
            float zoomEnd,
            float panXStart,
            float panXEnd,
            float panYStart,
            float panYEnd,
            float tremor,
            int accentRgb,
            ParticleMood mood,
            SubtitleCue[] cues
    ) {}

    // Scene durations match exact measured Ogg Vorbis durations divided by VOICE_PITCH (0.94F) + natural breath pause!
    private static final SceneDef[] SCENES = {
            new SceneDef(
                    "АКТ I / VIII", "КОНЕЧНАЯ СТАНЦИЯ", FRAME_0, ModSounds.ENDING_01, 20.8F,
                    1.04F, 1.15F, 14.0F, -18.0F, 6.0F, -6.0F, 0.0F, 0xE8B464, ParticleMood.ASH_GREY,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 4.8F, "Вот и всё. Конечная. Рельсы обрываются…"),
                            new SubtitleCue(4.9F, 10.6F, "…а я ведь правда думал, что этот каньон никогда нас не отпустит."),
                            new SubtitleCue(10.7F, 15.0F, "Глуши котёл, напарник. Просто послушай."),
                            new SubtitleCue(15.1F, 20.1F, "Первый раз за пять лет… тишина. Без гула рельсов. Без воя Стены.")
                    }
            ),
            new SceneDef(
                    "АКТ II / VIII", "ПЯТЫЙ СЕКТОР", FRAME_2, ModSounds.ENDING_02, 19.2F,
                    1.03F, 1.17F, -6.0F, 4.0F, 10.0F, -8.0F, 0.35F, 0xB87CFF, ParticleMood.RIFT_VIOLET,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 5.1F, "Когда-то, почти сорок лет, здесь шла обычная горная ветка."),
                            new SubtitleCue(5.2F, 10.3F, "Мы тянули руду, ставили реакторы, спускались всё глубже в базальт."),
                            new SubtitleCue(10.4F, 13.6F, "Казалось, у этой земли нет дна."),
                            new SubtitleCue(13.7F, 18.6F, "Пока пять лет назад буры в пятом секторе не вскрыли то, что должно было спать.")
                    }
            ),
            new SceneDef(
                    "АКТ III / VIII", "РАЗЛОМ И СТЕНА", FRAME_1, ModSounds.ENDING_03, 21.6F,
                    1.17F, 1.04F, -20.0F, 18.0F, -6.0F, 6.0F, 0.75F, 0xA468F0, ParticleMood.VOID_STORM,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 5.0F, "В отчётах это назвали Разломом. Не было ни взрыва, ни огня."),
                            new SubtitleCue(5.1F, 11.4F, "Просто чёрная полоса на западном горизонте… и небо, от которого начала сгорать кожа."),
                            new SubtitleCue(11.5F, 16.4F, "Стена не торопилась. Она просто стирала всё подряд."),
                            new SubtitleCue(16.5F, 20.9F, "Камень. Сталь. Голоса в эфире.")
                    }
            ),
            new SceneDef(
                    "АКТ IV / VIII", "ПОДЗЕМНЫЕ АРХИВЫ", FRAME_3, ModSounds.ENDING_04, 20.5F,
                    1.04F, 1.16F, 16.0F, -14.0F, 4.0F, -4.0F, 0.15F, 0x62DCE8, ParticleMood.CRYO_FROST,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 3.8F, "Станции гасли одна за другой."),
                            new SubtitleCue(3.9F, 10.2F, "Люди уходили под землю… в крио-архивы, в старые шахты, за двери оружейных бункеров."),
                            new SubtitleCue(10.3F, 15.6F, "Они надеялись переждать. Но темнота изменила каждого, кто остался внизу."),
                            new SubtitleCue(15.7F, 19.9F, "И теперь там ходят только тени и железо.")
                    }
            ),
            new SceneDef(
                    "АКТ V / VIII", "ПРОТОКОЛ «СЧИСЛЕНИЕ»", FRAME_4, ModSounds.ENDING_05, 19.5F,
                    1.14F, 1.04F, -14.0F, 16.0F, -8.0F, 10.0F, 0.25F, 0xD8A860, ParticleMood.RAIN_SLANT,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 4.5F, "Тогда запустили последний протокол. «Счисление пути»."),
                            new SubtitleCue(4.6F, 9.5F, "По верхнему виадуку на восток отправили сотни бронепоездов."),
                            new SubtitleCue(9.6F, 15.2F, "Все те чёрные ящики и кассеты, что мы находили по дороге… это были их последние сообщения."),
                            new SubtitleCue(15.3F, 18.9F, "Доходил… никто.")
                    }
            ),
            new SceneDef(
                    "АКТ VI / VIII", "ОДИН ТРОС", FRAME_5, ModSounds.ENDING_06, 15.3F,
                    1.05F, 1.14F, -18.0F, 18.0F, 3.0F, -3.0F, 0.10F, 0x66E498, ParticleMood.MIST_RAIN,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 2.7F, "Кроме нашего состава."),
                            new SubtitleCue(2.8F, 7.6F, "Один держит тормоз, смотрит в зелёный экран сонара и не отпускает лебёдку."),
                            new SubtitleCue(7.7F, 12.1F, "Другой спускается в холодную бездну на одном стальном тросе и честном слове."),
                            new SubtitleCue(12.2F, 14.9F, "Иначе эту проклятую дорогу не пройти.")
                    }
            ),
            new SceneDef(
                    "АКТ VII / VIII", "ВОРОТА НАВЕРХ", FRAME_6, ModSounds.ENDING_07, 18.6F,
                    1.03F, 1.16F, 0.0F, 0.0F, 8.0F, -6.0F, 0.0F, 0xFFD278, ParticleMood.DAWN_GOLD,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 4.1F, "Смотри. Ворота терминала всё-таки открылись."),
                            new SubtitleCue(4.2F, 9.6F, "Там, за бетоном, больше нет угля, нет сирены и нет радиации."),
                            new SubtitleCue(9.7F, 13.8F, "Только холодный ветер, спокойное серое небо…"),
                            new SubtitleCue(13.9F, 18.0F, "…и место, где не нужно каждую минуту оглядываться на запад.")
                    }
            ),
            new SceneDef(
                    "АКТ VIII / VIII", "КОНЕЦ ПЕРЕДАЧИ", FRAME_7, ModSounds.ENDING_08, 17.8F,
                    1.13F, 1.02F, 10.0F, -8.0F, -4.0F, 4.0F, 0.0F, 0xFFBC6B, ParticleMood.LANTERN_EMBER,
                    new SubtitleCue[]{
                            new SubtitleCue(0.2F, 3.1F, "Я отключаю четвёртый канал."),
                            new SubtitleCue(3.2F, 8.5F, "Запиши в бортовой журнал: состав тысяча сорок семь… прибыл на конечную."),
                            new SubtitleCue(8.6F, 11.4F, "Экипаж… живой."),
                            new SubtitleCue(11.5F, 15.6F, "Хватит на сегодня. Пойдём домой.")
                    }
            )
    };

    private static final float TOTAL_DURATION;
    private static final float[] SCENE_STARTS;
    static {
        SCENE_STARTS = new float[SCENES.length];
        float acc = 0.0F;
        for (int i = 0; i < SCENES.length; i++) {
            SCENE_STARTS[i] = acc;
            acc += SCENES[i].durationSec();
        }
        TOTAL_DURATION = acc;
    }

    private final int distanceMeters;
    private final int targetMeters;
    private final String difficultyLabel;
    private final int crewCount;

    private int sceneIndex = 0;
    private float sceneTime = 0.0F;
    private float totalVisualTime = 0.0F;
    private int prevSceneIndex = -1;
    private float crossfadeTime = CROSSFADE_SEC;
    private float prevSceneExitProgress = 1.0F;

    private boolean paused = false;
    private boolean epilogueMode = false;
    private float epilogueAlpha = 0.0F;
    private long lastTickMs = 0L;

    private SoundInstance activeVoice;

    // Epilogue button bounds cached per render
    private int btnY, btnW, btnH, btn1X, btn2X, btn3X;

    public EndingCutsceneScreen(int distanceMeters, int targetMeters, String difficultyLabel, int crewCount) {
        super(Component.literal("Dead Reckoning — Финал"));
        this.distanceMeters = distanceMeters;
        this.targetMeters = targetMeters;
        this.difficultyLabel = difficultyLabel == null ? "ЭКСПЕДИЦИЯ" : difficultyLabel;
        this.crewCount = Math.max(1, crewCount);
    }

    @Override
    protected void init() {
        super.init();
        if (lastTickMs == 0L) {
            lastTickMs = System.currentTimeMillis();
            startScene(0, false);
        }
    }

    private void startScene(int idx, boolean withCrossfade) {
        int clamped = Mth.clamp(idx, 0, SCENES.length - 1);
        if (withCrossfade && clamped != sceneIndex) {
            this.prevSceneIndex = this.sceneIndex;
            this.prevSceneExitProgress = Mth.clamp(this.sceneTime / SCENES[this.sceneIndex].durationSec(), 0.0F, 1.0F);
            this.crossfadeTime = 0.0F;
        } else {
            this.prevSceneIndex = -1;
            this.crossfadeTime = CROSSFADE_SEC;
        }
        this.sceneIndex = clamped;
        this.sceneTime = 0.0F;
        this.epilogueMode = false;
        this.paused = false;
        playSceneVoice(clamped);
    }

    private void playSceneVoice(int idx) {
        stopActiveVoice();
        if (this.minecraft == null) return;
        SoundEvent ev = SCENES[idx].voiceSound().get();
        this.activeVoice = SimpleSoundInstance.forUI(ev, VOICE_PITCH, VOICE_VOLUME);
        this.minecraft.getSoundManager().play(this.activeVoice);
    }

    private void stopActiveVoice() {
        if (this.minecraft != null && this.activeVoice != null) {
            this.minecraft.getSoundManager().stop(this.activeVoice);
            this.activeVoice = null;
        }
    }

    private void enterEpilogue() {
        stopActiveVoice();
        if (!this.epilogueMode) {
            this.epilogueMode = true;
            this.epilogueAlpha = 0.0F;
            if (this.minecraft != null) {
                // Soft quiet radio click-off
                this.minecraft.getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, 0.55F, 0.28F));
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1F, Math.max(0.0F, (now - lastTickMs) * 0.001F));
        lastTickMs = now;
        totalVisualTime += dt;

        int w = this.width;
        int h = this.height;
        g.fill(0, 0, w, h, 0xFF030406);

        if (epilogueMode) {
            epilogueAlpha = Math.min(1.0F, epilogueAlpha + dt * 0.85F);
            renderEpilogue(g, w, h, mouseX, mouseY);
            return;
        }

        if (!paused) {
            sceneTime += dt;
            if (crossfadeTime < CROSSFADE_SEC) {
                crossfadeTime = Math.min(CROSSFADE_SEC, crossfadeTime + dt);
            }
            if (sceneTime >= SCENES[sceneIndex].durationSec()) {
                if (sceneIndex + 1 < SCENES.length) {
                    startScene(sceneIndex + 1, true);
                } else {
                    enterEpilogue();
                    return;
                }
            }
        }

        SceneDef cur = SCENES[sceneIndex];
        float curProg = Mth.clamp(sceneTime / cur.durationSec(), 0.0F, 1.0F);

        // Smooth fade-in on Scene 0 opening & gentle melancholic fade-out at the very end of Scene 7
        float masterFade = 1.0F;
        if (sceneIndex == 0 && sceneTime < 1.8F) {
            masterFade = smoothstep(sceneTime / 1.8F);
        } else if (sceneIndex == SCENES.length - 1 && sceneTime > cur.durationSec() - 2.4F) {
            masterFade = smoothstep((cur.durationSec() - sceneTime) / 2.4F);
        }

        // Cross-fade outgoing scene underneath incoming scene
        if (prevSceneIndex >= 0 && crossfadeTime < CROSSFADE_SEC) {
            float blend = smoothstep(crossfadeTime / CROSSFADE_SEC);
            SceneDef prev = SCENES[prevSceneIndex];
            drawFilmFrame(g, w, h, prev, Math.min(1.0F, prevSceneExitProgress + (1.0F - blend) * 0.02F), (1.0F - blend) * masterFade);
            drawFilmFrame(g, w, h, cur, curProg, blend * masterFade);
        } else {
            drawFilmFrame(g, w, h, cur, curProg, masterFade);
        }

        // Atmospheric particles suited to each lore chapter
        renderMoodParticles(g, w, h, cur.mood(), masterFade);

        // Soft film vignette (top, bottom, left/right mood darken)
        int vigH = Math.max(40, h / 4);
        int vigA = Math.round(masterFade * 170);
        g.fillGradient(0, 0, w, vigH, (vigA << 24) | 0x030508, 0x00030508);
        g.fillGradient(0, h - vigH - 22, w, h, 0x00030508, (Math.min(230, vigA + 45) << 24) | 0x030508);

        // Ultra-subtle film grain / CRT scanlines for gritty industrial analog feel
        renderFilmTextureOverlay(g, w, h, masterFade);

        // 2.39:1 cinematic widescreen letterbox bars
        int topBar = Math.max(24, Math.min(44, h / 9));
        int botBar = Math.max(46, Math.min(68, h / 5));
        g.fill(0, 0, w, topBar, 0xFF030406);
        g.fill(0, h - botBar, w, h, 0xFF030406);
        int sepA = Math.round(masterFade * 70);
        g.fill(0, topBar, w, topBar + 1, (sepA << 24) | (cur.accentRgb() & 0xFFFFFF));
        g.fill(0, h - botBar - 1, w, h - botBar, (sepA << 24) | (cur.accentRgb() & 0xFFFFFF));

        // Top bar: Chapter slate left + Radio recorder indicator right
        float slateIn = smoothstep(Mth.clamp((sceneTime - 0.15F) / 0.85F, 0.0F, 1.0F)) * masterFade;
        int slA = Math.max(6, Math.round(slateIn * 235));
        int midTopY = (topBar - 8) / 2;
        g.drawString(this.font, cur.chapterCode(), 16, midTopY, (slA << 24) | (cur.accentRgb() & 0xFFFFFF), false);
        int codeW = this.font.width(cur.chapterCode());
        g.drawString(this.font, "  ·  " + cur.chapterTitle(), 16 + codeW, midTopY, (slA << 24) | 0xD8E0EA, false);

        // Blinking subtle warm-red REC dot right side
        boolean blink = ((int) (totalVisualTime * 1.4F) & 1) == 0;
        String recTxt = (paused ? "⏸ ПАУЗА  ·  " : (blink ? "● " : "○ ")) + "КАНАЛ 04 · DR-1047";
        int recCol = paused ? 0xFFE8C858 : (blink ? 0xFFD96459 : 0xFF7D8996);
        g.drawString(this.font, recTxt, w - this.font.width(recTxt) - 16, midTopY,
                (Math.max(10, Math.round(masterFade * 210)) << 24) | (recCol & 0xFFFFFF), false);

        // Opening film title splash over Scene 0 (first 5.2s)
        if (sceneIndex == 0 && sceneTime < 5.5F) {
            float tAlpha = sceneTime < 1.2F ? smoothstep(sceneTime / 1.2F)
                    : (sceneTime > 4.0F ? smoothstep((5.5F - sceneTime) / 1.5F) : 1.0F);
            int ta = Math.round(tAlpha * 230);
            if (ta > 8) {
                PoseStack p = g.pose();
                p.pushPose();
                float s = 1.85F;
                p.translate(w / 2.0F, topBar + (h - topBar - botBar) * 0.24F, 0);
                p.scale(s, s, 1.0F);
                g.drawCenteredString(this.font, "DEAD RECKONING", 0, -5, (ta << 24) | 0xF0DFC0);
                p.popPose();
                String sub = "ЭПИЛОГ · ПОСЛЕДНИЙ СИГНАЛ";
                g.drawCenteredString(this.font, sub, w / 2,
                        topBar + (int) ((h - topBar - botBar) * 0.24F) + 16, (ta << 24) | 0xA8B6C6);
            }
        }

        // Bottom letterbox: Synchronized cinema subtitles
        renderSubtitles(g, w, h, botBar, cur, sceneTime, masterFade);

        // Thin timeline progress bar + clickable 8-chapter dots + control hint
        renderTimelineBar(g, w, h, botBar, mouseX, mouseY, cur.accentRgb());
    }

    private void drawFilmFrame(GuiGraphics g, int screenW, int screenH, SceneDef sc, float progress, float alpha) {
        if (alpha <= 0.005F) return;
        // Aspect-preserving cover crop so the frame fills the entire viewport with ZERO gaps
        float scaleX = (float) screenW / TEX_W;
        float scaleY = (float) screenH / TEX_H;
        float baseScale = Math.max(scaleX, scaleY);
        int drawW = Math.round(TEX_W * baseScale);
        int drawH = Math.round(TEX_H * baseScale);

        // Smooth ease-in-out Ken Burns curve
        float eased = progress * 0.82F + smoothstep(progress) * 0.18F;
        float zoom = Mth.lerp(eased, sc.zoomStart(), sc.zoomEnd());
        float panX = Mth.lerp(eased, sc.panXStart(), sc.panXEnd()) * (screenW / 640.0F);
        float panY = Mth.lerp(eased, sc.panYStart(), sc.panYEnd()) * (screenH / 360.0F);

        if (sc.tremor() > 0.0F && !paused) {
            panX += (float) Math.sin(totalVisualTime * 2.7F) * sc.tremor();
            panY += (float) Math.cos(totalVisualTime * 3.4F) * sc.tremor();
        }

        // Slight brightness dim so subtitles & atmosphere pop like a graded cinema print
        float grade = (sc.mood() == ParticleMood.DAWN_GOLD) ? 0.96F : 0.88F;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(grade, grade, grade, Mth.clamp(alpha, 0.0F, 1.0F));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(screenW * 0.5F + panX, screenH * 0.5F + panY, 0.0F);
        pose.scale(zoom, zoom, 1.0F);
        g.blit(sc.texture(), -drawW / 2, -drawH / 2, drawW, drawH, 0.0F, 0.0F, TEX_W, TEX_H, TEX_W, TEX_H);
        pose.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void renderMoodParticles(GuiGraphics g, int w, int h, ParticleMood mood, float alpha) {
        int count = (mood == ParticleMood.RAIN_SLANT || mood == ParticleMood.MIST_RAIN) ? 46 : 28;
        float t = totalVisualTime;
        for (int i = 0; i < count; i++) {
            float seed1 = frac((float) Math.sin(i * 127.1F + 19.3F) * 43758.5F);
            float seed2 = frac((float) Math.sin(i * 269.5F + 73.1F) * 28461.7F);
            float speed = 0.025F + seed1 * 0.055F;

            if (mood == ParticleMood.RAIN_SLANT || mood == ParticleMood.MIST_RAIN) {
                float rSpd = (mood == ParticleMood.RAIN_SLANT) ? (0.55F + seed1 * 0.45F) : (0.30F + seed1 * 0.25F);
                float py = frac(seed2 + t * rSpd) * h;
                float px = frac(seed1 - t * rSpd * 0.14F) * w;
                int len = mood == ParticleMood.RAIN_SLANT ? 9 : 5;
                int a = Math.round(alpha * (mood == ParticleMood.RAIN_SLANT ? 52 : 30));
                int col = (a << 24) | 0x9EB4C8;
                g.fill((int) px, (int) py, (int) px + 1, (int) py + len, col);
                continue;
            }

            float px, py;
            int rgb;
            int maxA;
            switch (mood) {
                case RIFT_VIOLET -> {
                    px = frac(seed1 + (float) Math.sin(t * 0.6F + i) * 0.02F) * w;
                    py = frac(seed2 - t * speed * 1.15F) * h;
                    rgb = (i % 3 == 0) ? 0xD89CFF : 0x8F4CE8;
                    maxA = 95;
                }
                case VOID_STORM -> {
                    px = frac(seed1 - t * (0.09F + seed2 * 0.08F)) * w;
                    py = frac(seed2 + (float) Math.sin(t + i) * 0.025F) * h;
                    rgb = (i % 2 == 0) ? 0x9C6EE0 : 0x5E5278;
                    maxA = 85;
                }
                case CRYO_FROST -> {
                    px = frac(seed1 + (float) Math.sin(t * 0.45F + i * 1.7F) * 0.03F) * w;
                    py = frac(seed2 + t * speed * 0.7F) * h;
                    rgb = 0x8CECF8;
                    maxA = 78;
                }
                case DAWN_GOLD -> {
                    px = frac(seed1 + t * speed * 0.45F) * w;
                    py = frac(seed2 - t * speed * 0.35F + (float) Math.sin(t * 0.5F + i) * 0.015F) * h;
                    rgb = 0xFFE2A2;
                    maxA = 90;
                }
                case LANTERN_EMBER -> {
                    px = frac(seed1 + (float) Math.sin(t * 0.7F + i) * 0.015F) * w;
                    py = frac(seed2 - t * speed * 0.55F) * h;
                    rgb = 0xFFAE52;
                    maxA = 88;
                }
                default -> { // ASH_GREY
                    px = frac(seed1 + t * speed * 0.55F) * w;
                    py = frac(seed2 + t * speed * 0.40F) * h;
                    rgb = 0xB8C2CC;
                    maxA = 62;
                }
            }
            float twinkle = 0.45F + 0.55F * (float) Math.sin(t * (1.2F + seed1 * 2.0F) + i);
            int a = Math.round(alpha * maxA * twinkle);
            if (a > 6) {
                int sz = (seed2 > 0.72F) ? 2 : 1;
                g.fill((int) px, (int) py, (int) px + sz, (int) py + sz, (a << 24) | rgb);
            }
        }
    }

    private void renderFilmTextureOverlay(GuiGraphics g, int w, int h, float alpha) {
        int scanA = Math.max(1, Math.round(alpha * 11));
        int scanCol = (scanA << 24);
        for (int y = 0; y < h; y += 3) {
            g.fill(0, y, w, y + 1, scanCol);
        }
    }

    private void renderSubtitles(GuiGraphics g, int w, int h, int botBar, SceneDef sc, float t, float masterFade) {
        SubtitleCue active = null;
        for (SubtitleCue cue : sc.cues()) {
            if (t >= cue.startSec() && t <= cue.endSec()) {
                active = cue;
                break;
            }
        }
        if (active == null) return;

        float inA = Mth.clamp((t - active.startSec()) / 0.45F, 0.0F, 1.0F);
        float outA = Mth.clamp((active.endSec() - t) / 0.45F, 0.0F, 1.0F);
        float a = smoothstep(Math.min(inA, outA)) * masterFade;
        int alphaByte = Math.round(a * 245);
        if (alphaByte < 8) return;

        int maxLineW = Math.min(w - 48, 430);
        List<FormattedCharSequence> lines = this.font.split(Component.literal(active.text()), maxLineW);

        // Subtle speaker label above subtitle lines
        int speakerA = Math.round(a * 165);
        int textAreaTop = h - botBar + 5;
        String speaker = "СТАРЫЙ ДИСПЕТЧЕР";
        g.drawCenteredString(this.font, speaker, w / 2, textAreaTop, (speakerA << 24) | (sc.accentRgb() & 0xFFFFFF));

        int startY = textAreaTop + 12 + (lines.size() == 1 ? 4 : 0);
        int textCol = (alphaByte << 24) | 0xF2EDE4;
        for (int i = 0; i < lines.size() && i < 2; i++) {
            FormattedCharSequence seq = lines.get(i);
            int lw = this.font.width(seq);
            g.drawString(this.font, seq, (w - lw) / 2, startY + i * 11, textCol, true);
        }
    }

    private void renderTimelineBar(GuiGraphics g, int w, int h, int botBar, int mouseX, int mouseY, int accentRgb) {
        int barY = h - 10;
        int margin = 18;
        int barW = w - margin * 2;
        if (barW <= 40) return;

        float elapsedTotal = SCENE_STARTS[sceneIndex] + sceneTime;
        float globalFrac = Mth.clamp(elapsedTotal / TOTAL_DURATION, 0.0F, 1.0F);

        g.fill(margin, barY, margin + barW, barY + 2, 0xFF202630);
        g.fill(margin, barY, margin + Math.round(barW * globalFrac), barY + 2, 0xCC000000 | (accentRgb & 0xFFFFFF));

        // Chapter divider pips (clickable to jump!)
        for (int i = 0; i < SCENES.length; i++) {
            int px = margin + Math.round(barW * (SCENE_STARTS[i] / TOTAL_DURATION));
            boolean isCur = (i == sceneIndex);
            boolean hov = Math.abs(mouseX - px) <= 6 && Math.abs(mouseY - barY) <= 6;
            int r = (isCur || hov) ? 3 : 2;
            int col = isCur ? (0xFF000000 | accentRgb) : (hov ? 0xFFE8EEF5 : 0xFF566270);
            g.fill(px - r / 2, barY - r / 2 + 1, px + r / 2 + 1, barY + r / 2 + 2, col);
        }

        // Quiet control legend top-right of bottom bar
        String hint = "[←/→] Кадр  ·  [P] Пауза  ·  [ESC] К итогам";
        g.drawString(this.font, hint, w - this.font.width(hint) - 14, h - 20, 0x779AA6B4, false);
        String timeStr = formatTime(elapsedTotal) + " / " + formatTime(TOTAL_DURATION);
        g.drawString(this.font, timeStr, 14, h - 20, 0x779AA6B4, false);
    }

    private void renderEpilogue(GuiGraphics g, int w, int h, int mouseX, int mouseY) {
        // Gentle dimmed closing cab frame behind dossier
        drawFilmFrame(g, w, h, SCENES[SCENES.length - 1], 1.0F, 0.42F * epilogueAlpha);
        renderMoodParticles(g, w, h, ParticleMood.LANTERN_EMBER, 0.75F * epilogueAlpha);

        int overlayA = Math.round(epilogueAlpha * 175);
        g.fill(0, 0, w, h, (overlayA << 24) | 0x05070B);

        int a = Math.max(8, Math.round(epilogueAlpha * 255));
        int panelW = Math.min(w - 28, 360);
        int panelH = 196;
        int px = (w - panelW) / 2;
        int py = (h - panelH) / 2;

        g.fill(px, py, px + panelW, py + panelH, (Math.round(epilogueAlpha * 228) << 24) | 0x0B0F16);
        g.renderOutline(px, py, panelW, panelH, (Math.round(epilogueAlpha * 185) << 24) | 0xC89A54);
        g.fill(px + 1, py + 1, px + panelW - 1, py + 3, (a << 24) | 0xE6B566);

        int y = py + 16;
        g.drawCenteredString(this.font, "★  ЭКСПЕДИЦИЯ ЗАВЕРШЕНА  ★", w / 2, y, (a << 24) | 0xFFD278);
        y += 16;

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(w / 2.0F, y + 4, 0);
        pose.scale(1.45F, 1.45F, 1.0F);
        g.drawCenteredString(this.font, "DEAD RECKONING", 0, -4, (a << 24) | 0xF4EFE6);
        pose.popPose();
        y += 22;

        g.drawCenteredString(this.font, "«Состав DR-1047 прибыл на конечную. Экипаж живой.»",
                w / 2, y, (Math.round(epilogueAlpha * 195) << 24) | 0xAAB6C4);
        y += 18;

        // Horizontal rule
        g.fill(px + 24, y, px + panelW - 24, y + 1, (Math.round(epilogueAlpha * 95) << 24) | 0x566474);
        y += 12;

        // Run summary table (2 columns)
        int leftCol = px + 28;
        int rightCol = px + panelW / 2 + 10;
        drawStatRow(g, leftCol, y, "ПРОЙДЕНО:", distanceMeters + " / " + targetMeters + " м", 0x62E8A4, a);
        drawStatRow(g, rightCol, y, "СЛОЖНОСТЬ:", difficultyLabel, 0xFFD278, a);
        y += 22;
        drawStatRow(g, leftCol, y, "ЭКИПАЖ:", crewCount + " чел. (эвакуированы)", 0x7CE4FF, a);
        drawStatRow(g, rightCol, y, "СТЕНА ПУСТОТЫ:", "ОСТАНОВЛЕНА", 0xFF8877, a);
        y += 28;

        g.drawCenteredString(this.font, "[ ЗАПИСЬ СОХРАНЕНА · КАНАЛ 04 ОТКЛЮЧЁН ]",
                w / 2, y, (Math.round(epilogueAlpha * 145) << 24) | 0x788696);
        y += 20;

        // 3 Action buttons
        int gap = 8;
        btnW = (panelW - 32 - gap * 2) / 3;
        btnH = 24;
        btnY = py + panelH - btnH - 14;
        btn1X = px + 16;
        btn2X = btn1X + btnW + gap;
        btn3X = btn2X + btnW + gap;

        drawActionBtn(g, btn1X, btnY, btnW, btnH, "↻ Повтор", mouseX, mouseY, 0xFF3E4E62, 0xFFD8E4F0);
        drawActionBtn(g, btn2X, btnY, btnW, btnH, "◀ В лобби", mouseX, mouseY, 0xFF8C6B2E, 0xFFFFDF94);
        drawActionBtn(g, btn3X, btnY, btnW, btnH, "✕ Закрыть", mouseX, mouseY, 0xFF2D5E46, 0xFF9AF0C2);
    }

    private void drawStatRow(GuiGraphics g, int x, int y, String label, String val, int valRgb, int alpha) {
        g.drawString(this.font, label, x, y, (Math.round(alpha * 0.65F) << 24) | 0x90A0B2, false);
        g.drawString(this.font, val, x, y + 9, (alpha << 24) | (valRgb & 0xFFFFFF), false);
    }

    private void drawActionBtn(GuiGraphics g, int x, int y, int w, int h, String label,
                               int mx, int my, int borderCol, int textCol) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1F2836 : 0xFF131922);
        g.renderOutline(x, y, w, h, hov ? textCol : borderCol);
        g.drawCenteredString(this.font, label, x + w / 2, y + (h - 8) / 2, textCol);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (epilogueMode && button == 0) {
            if (inBox(mx, my, btn1X, btnY, btnW, btnH)) {
                playUiClick(1.0F);
                startScene(0, false);
                return true;
            }
            if (inBox(mx, my, btn2X, btnY, btnW, btnH)) {
                playUiClick(0.9F);
                ModNetwork.sendToServer(new LobbyActionPacket(LobbyActionPacket.Action.RETURN_TO_LOBBY, 0));
                this.onClose();
                return true;
            }
            if (inBox(mx, my, btn3X, btnY, btnW, btnH)) {
                playUiClick(1.1F);
                this.onClose();
                return true;
            }
            return true;
        }

        // Click on timeline bar to jump straight to that lore chapter
        int barY = this.height - 10;
        int margin = 18;
        int barW = this.width - margin * 2;
        if (button == 0 && Math.abs(my - barY) <= 10 && mx >= margin - 6 && mx <= margin + barW + 6) {
            float frac = Mth.clamp((float) (mx - margin) / Math.max(1, barW), 0.0F, 0.999F);
            float targetSec = frac * TOTAL_DURATION;
            int targetIdx = 0;
            for (int i = 0; i < SCENES.length; i++) {
                if (targetSec >= SCENE_STARTS[i]) targetIdx = i;
            }
            playUiClick(0.85F);
            startScene(targetIdx, true);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (epilogueMode) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_ENTER) {
                this.onClose();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_R) {
                startScene(0, false);
                return true;
            }
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_SPACE) {
            enterEpilogue();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) {
            if (sceneIndex + 1 < SCENES.length) {
                startScene(sceneIndex + 1, true);
            } else {
                enterEpilogue();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) {
            startScene(Math.max(0, sceneIndex - 1), true);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_P) {
            paused = !paused;
            if (paused) stopActiveVoice();
            else playSceneVoice(sceneIndex);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        stopActiveVoice();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void playUiClick(float pitch) {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
        }
    }

    private static boolean inBox(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static float smoothstep(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    private static String formatTime(float sec) {
        int s = Math.max(0, (int) sec);
        return String.format("%d:%02d", s / 60, s % 60);
    }
}
