package com.deadreckoning.client;

import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.network.CabControlPacket;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.world.CanyonAnomalyType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * Clean, minimal HUD pills for Dispatcher & Diver:
 * compact fuel/O2 badge, dynamic anomaly & breakdown warnings, latched Rail Tick alert,
 * sector threat tier indicator, crosshair 3D device tooltip, and bottom-center cassette subtitles.
 */
public class SonarHudOverlay implements IGuiOverlay {
    public static final SonarHudOverlay OVERLAY = new SonarHudOverlay();

    private static final int COLOR_BRIGHT = 0xFF4CFF7E;
    private static final int COLOR_WARN = 0xFFFFCC33;
    private static final int COLOR_DANGER = 0xFFFF4444;
    private static final int COLOR_CYAN = 0xFF4CEEFF;
    private static final String[] TIER_ROMAN = {"I", "II", "III", "IV", "V", "VI", "MAX"};

    @Override
    public void render(ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        if (mc.screen instanceof IntroCutsceneScreen || mc.screen instanceof WorldWarmupScreen) return;

        PlayerRole role = ClientRoleState.getRole();
        int y = 6;

        if (role == PlayerRole.DISPATCHER && ClientTrainState.isTrainBuilt()) {
            y = renderDispatcherCompactPill(gg, mc.font);
        } else if (role == PlayerRole.DIVER) {
            y = renderDiverStatusBadge(gg, mc.font);
        }

        // Threat tier pill when deeper into the canyon (Tier >= 1)
        int tier = ClientTrainState.getThreatTier();
        if (ClientTrainState.isTrainBuilt() && tier > 0 && !LobbyBuilder.isInsideLobby(mc.player.blockPosition())) {
            String tStr = "УГРОЗА СЕКТОРА: " + TIER_ROMAN[Math.min(tier, TIER_ROMAN.length - 1)];
            int col = tier >= 4 ? COLOR_DANGER : COLOR_WARN;
            y = drawLeftPill(gg, mc.font, y + 3, tStr, 0xAA1C120E, col, col);
        }

        // Void Wall PAUSED indicator when any player is inside a subterranean dungeon!
        if (ClientTrainState.isTrainBuilt() && ClientTrainState.isWallActive() && ClientTrainState.getWallSpeedBps() <= 0.001F) {
            y = drawLeftPill(gg, mc.font, y + 3, "⏸ СТЕНА НА ПАУЗЕ (В ДАНЖЕ)", 0xCC0D2418, 0xFF55FF99, 0xFF88FFBB);
        }

        // Finite map finish target countdown pill
        if (ClientTrainState.isTrainBuilt() && !ClientLobbyState.isInfiniteMode() && !LobbyBuilder.isInsideLobby(mc.player.blockPosition())) {
            int rem = Math.max(0, ClientLobbyState.getTargetDistanceMeters() - ClientTrainState.getDistanceTraveled());
            String fTxt = rem <= 0 ? "★ ФИНИШ ДОСТИГНУТ! [K] Лобби" : ("★ ДО ФИНИША: " + rem + " м");
            y = drawLeftPill(gg, mc.font, y + 3, fTxt, 0xBB1E1908, rem <= 250 ? 0xFF66FFAA : 0xFFFFCC44, rem <= 250 ? 0xFF88FFBB : 0xFFFFE088);
        }

        // Active canyon weather / anomaly pill
        CanyonAnomalyType anomaly = ClientTrainState.getAnomalyType();
        if (anomaly != CanyonAnomalyType.NONE && ClientTrainState.isTrainBuilt()) {
            int sec = Math.max(1, (ClientTrainState.getAnomalyTicksRemaining() + 19) / 20);
            int col = 0xFF000000 | anomaly.getHudColor();
            y = drawLeftPill(gg, mc.font, y + 3, "⚠ " + anomaly.getTitleRu() + " · " + sec + "с", 0xCC181018, col, col);
        }

        // Latched Rail Tick saboteur warning pill
        int ticks = ClientTrainState.getLatchedTickCount();
        if (ticks > 0 && ClientTrainState.isTrainBuilt()) {
            boolean blink = ((System.currentTimeMillis() / 280L) & 1L) == 0L;
            y = drawLeftPill(gg, mc.font, y + 3, "🕷 КЛЕЩИ НА КОРПУСЕ: " + ticks + " (ПЕСОК)",
                    0xCC2C0B0A, blink ? COLOR_DANGER : COLOR_WARN, blink ? 0xFFFF9999 : COLOR_WARN);
        }

        // Compact breakdown alert if any subsystem drops below 50%
        int bHp = ClientTrainState.getBoilerHp();
        int brHp = ClientTrainState.getBrakesHp();
        int sHp = ClientTrainState.getSonarHp();
        if (ClientTrainState.isTrainBuilt() && (bHp < 50 || brHp < 50 || sHp < 50)) {
            StringBuilder sb = new StringBuilder("🔧");
            if (bHp < 50) sb.append(" КОТ:").append(bHp).append("%");
            if (brHp < 50) sb.append(" ТОРМ:").append(brHp).append("%");
            if (sHp < 50) sb.append(" СОН:").append(sHp).append("%");
            boolean crit = bHp <= 25 || brHp <= 25 || sHp <= 25;
            y = drawLeftPill(gg, mc.font, y + 3, sb.toString(), 0xCC221508, crit ? COLOR_DANGER : COLOR_WARN,
                    crit ? 0xFFFF8888 : COLOR_WARN);
        }

        // Active Sky-Shield countdown pill for Dispatcher
        int shieldTicks = ClientRoleState.getSkyShieldTicks();
        if (shieldTicks > 0) {
            int sec = Math.max(1, (shieldTicks + 19) / 20);
            int col = sec <= 8 ? COLOR_WARN : COLOR_CYAN;
            y = drawLeftPill(gg, mc.font, y + 3, "🛡 КУПОЛ: " + sec + "с", 0xBB061822, col, col);
        }

        // Downed teammate reminder pill
        String downedMate = ClientRoleState.getDownedMateName();
        if (!downedMate.isEmpty() && !ClientRoleState.isDowned()) {
            boolean blink = ((System.currentTimeMillis() / 420L) & 1L) == 0L;
            drawLeftPill(gg, mc.font, y + 3, "☠ " + downedMate + " повержен (Реаниматор)",
                    0xCC28080A, blink ? COLOR_DANGER : COLOR_WARN, blink ? 0xFFFF8888 : COLOR_WARN);
        }

        // Crosshair tooltip pill when aiming at 3D cab levers / switches / cassette deck / repair nodes
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        if (hover != null && mc.screen == null) {
            renderCabHoverTooltip(gg, mc.font, screenWidth, screenHeight, hover);
        }

        // Live Firearm Ammo Counter HUD pill (bottom-right above hotbar)
        net.minecraft.world.item.ItemStack mainHeld = mc.player.getMainHandItem();
        if (mainHeld.getItem() instanceof com.deadreckoning.gun.FirearmItem firearm && mc.screen == null) {
            int cur = firearm.getLoadedAmmo(mainHeld);
            int max = firearm.getEffectiveMagSize(mainHeld);
            int res = com.deadreckoning.gun.FirearmItem.countReserveAmmo(mc.player, firearm.getGunType().getAmmoItem());
            int attCnt = com.deadreckoning.gun.FirearmItem.countAttachments(mainHeld);
            String ammoTxt = cur + " / " + max + "  (+" + res + ")  " + firearm.getGunType().getAmmoLabelRu();
            String subTxt = "[ПКМ] Огонь · [R] Перезар." + (attCnt > 0 ? " · +" + attCnt + " обв." : "");
            int pw = Math.max(mc.font.width(ammoTxt), mc.font.width(subTxt)) + 16;
            int px = screenWidth - pw - 10;
            int py = screenHeight - 36;
            gg.fill(px, py, px + pw, py + 28, 0xCC10151C);
            gg.renderOutline(px, py, pw, 28, cur == 0 ? 0xFFFF4433 : 0xFFFFCC44);
            gg.drawString(mc.font, ammoTxt, px + 8, py + 4, cur == 0 ? 0xFFFF6655 : 0xFFFFE066, true);
            gg.drawString(mc.font, subTxt, px + 8, py + 15, 0xFF99AABB, false);
            int barW = Math.round((pw - 4) * (cur / (float) Math.max(1, max)));
            gg.fill(px + 2, py + 25, px + 2 + barW, py + 27, firearm.getGunType().isPlasma() ? 0xFFCE6BFF : 0xFFFFAA33);
        }

        // Voiced lore cassette subtitle strip (bottom-center above hotbar!)
        SmoothTrainClientHandler.SubtitleInfo sub = SmoothTrainClientHandler.getActiveSubtitle();
        if (sub != null) {
            renderCassetteSubtitle(gg, mc.font, screenWidth, screenHeight, sub);
        }

        // Concise top-center contextual banner
        if (ClientRoleState.isDowned()) {
            drawTopBanner(gg, mc.font, screenWidth, "☠ ВЫ ПОВЕРЖЕНЫ  •  Ожидайте реанимации от напарника",
                    0xCC28080A, COLOR_DANGER, 0xFFFFB0B0);
        } else if (ClientTrainState.isTrainBuilt() && ClientTrainState.isWallArmed() && !ClientTrainState.isWallActive()) {
            drawTopBanner(gg, mc.font, screenWidth, "DR-1047 НА СТАРТЕ  •  Стена Пустоты ждёт движения поезда",
                    0xCC1C140A, 0xFFFFB833, 0xFFFFE088);
        } else if (!ClientLobbyState.isGameStarted()
                && LobbyBuilder.isInsideLobby(mc.player.blockPosition())
                && mc.screen == null) {
            drawTopBanner(gg, mc.font, screenWidth, "ЛОББИ  •  ПКМ по панелям  или  [K] — Настройки",
                    0xCC180B0D, 0xFFCC3333, 0xFFFFD6CE);
        }
    }

    private static int drawLeftPill(GuiGraphics gg, Font font, int y, String text, int bg, int border, int fg) {
        int w = font.width(text) + 10;
        gg.fill(6, y, 6 + w, y + 13, bg);
        drawRectBorder(gg, 6, y, w, 13, border);
        gg.drawString(font, text, 11, y + 3, fg, false);
        return y + 13;
    }

    private static void renderCassetteSubtitle(GuiGraphics gg, Font font, int sw, int sh,
                                               SmoothTrainClientHandler.SubtitleInfo sub) {
        int stripe = 0xFF000000 | sub.stripeColor();
        int w = Math.max(font.width("📼 " + sub.title()), font.width(sub.line())) + 22;
        int h = 28;
        int x = (sw - w) / 2;
        int y = sh - 68;
        gg.fill(x, y, x + w, y + h, 0xD60C0E12);
        drawRectBorder(gg, x, y, w, h, stripe);
        gg.fill(x + 1, y + 1, x + 4, y + h - 1, stripe);
        gg.drawCenteredString(font, "📼 " + sub.title(), sw / 2, y + 4, stripe);
        gg.drawCenteredString(font, sub.line(), sw / 2, y + 15, 0xFFF4EDE4);
        int pw = Math.round((w - 2) * sub.progress());
        gg.fill(x + 1, y + h - 2, x + 1 + pw, y + h - 1, stripe);
    }

    private static int renderDispatcherCompactPill(GuiGraphics gg, Font font) {
        int fuel = ClientTrainState.getFuel();
        int maxFuel = Math.max(1, ClientTrainState.getMaxFuel());
        int spd = Math.round(ClientTrainState.getSmoothSpeedKmh());
        int fuelCol = fuel <= 35 ? COLOR_DANGER : (fuel <= 80 ? COLOR_WARN : COLOR_BRIGHT);

        int x = 6, y = 6, w = 138, h = 24;
        gg.fill(x, y, x + w, y + h, 0xAA06160C);
        drawRectBorder(gg, x, y, w, h, fuel <= 35 ? COLOR_DANGER : 0xFF28D860);

        gg.drawString(font, spd + " км/ч", x + 5, y + 4, 0xFFD8FFE4, false);
        String fTxt = "ТОПЛ " + fuel;
        gg.drawString(font, fTxt, x + w - font.width(fTxt) - 5, y + 4, fuelCol, false);

        int bx = x + 5, by = y + 15, bw = w - 10;
        int fill = Mth.clamp(Math.round(bw * (fuel / (float) maxFuel)), 0, bw);
        gg.fill(bx, by, bx + bw, by + 5, 0xFF0E2614);
        if (fill > 0) gg.fill(bx, by, bx + fill, by + 5, fuelCol);
        return y + h;
    }

    private static int renderDiverStatusBadge(GuiGraphics gg, Font font) {
        int ox = Math.round(ClientRoleState.getOxygen());
        boolean tethered = ClientRoleState.isTethered();
        boolean winching = ClientRoleState.isWinching();

        String status = winching ? "ЛЕБЁДКА!" : (tethered ? "ТРОС ОК" : "БЕЗ ТРОСА");
        int barColor = ox <= 20 ? COLOR_DANGER : (ox <= 50 ? COLOR_WARN : COLOR_CYAN);

        int x = 6, y = 6, w = 132, h = 24;
        gg.fill(x, y, x + w, y + h, 0xAA06161C);
        drawRectBorder(gg, x, y, w, h, tethered ? 0xFF33D6FF : 0xFFFF6644);

        gg.drawString(font, "O2 " + ox + "%", x + 5, y + 4, barColor, false);
        gg.drawString(font, status, x + w - font.width(status) - 5, y + 4, tethered ? COLOR_BRIGHT : COLOR_WARN, false);

        int barX = x + 5, barY = y + 15, barW = w - 10;
        int fillW = Mth.clamp(Math.round(barW * (ox / 100.0F)), 0, barW);
        gg.fill(barX, barY, barX + barW, barY + 5, 0xFF0E2933);
        if (fillW > 0) gg.fill(barX, barY, barX + fillW, barY + 5, barColor);
        return y + h;
    }

    private static void drawTopBanner(GuiGraphics gg, Font font, int sw, String msg, int bg, int border, int fg) {
        int tw = font.width(msg) + 14;
        int bx = (sw - tw) / 2;
        gg.fill(bx, 6, bx + tw, 20, bg);
        drawRectBorder(gg, bx, 6, tw, 14, border);
        gg.drawCenteredString(font, msg, sw / 2, 9, fg);
    }

    private static void renderCabHoverTooltip(GuiGraphics gg, Font font, int sw, int sh,
                                              CabControlClientHandler.HoveredControl hover) {
        int w = Math.max(font.width(hover.title()), font.width(hover.hint())) + 18;
        int h = 28;
        int x = (sw - w) / 2;
        int y = sh / 2 + 16;
        gg.fill(x, y, x + w, y + h, 0xDD081012);
        int border = 0xFFFFC844;
        CabControlPacket.ControlTarget ct = hover.target();
        if (ct != null) {
            border = switch (ct) {
                case THROTTLE -> 0xFF38FF70;
                case BRAKE -> 0xFFFF4D3D;
                case CRT_SCREEN -> 0xFF4CFF7E;
                default -> 0xFFFFC844;
            };
        } else if (hover.title().startsWith("КАССЕТ")) {
            border = 0xFF66EE99;
        } else if (hover.title().startsWith("УЗЕЛ")) {
            border = 0xFFFF9830;
        } else if (hover.title().startsWith("ЧЁРНЫЙ")) {
            border = 0xFFFF6622;
        }
        drawRectBorder(gg, x, y, w, h, border);
        gg.drawCenteredString(font, hover.title(), sw / 2, y + 5, 0xFFFFFFFF);
        gg.drawCenteredString(font, hover.hint(), sw / 2, y + 16, 0xFFAAC0B5);
    }

    private static void drawRectBorder(GuiGraphics gg, int x, int y, int w, int h, int col) {
        gg.fill(x, y, x + w, y + 1, col);
        gg.fill(x, y + h - 1, x + w, y + h, col);
        gg.fill(x, y, x + 1, y + h, col);
        gg.fill(x + w - 1, y, x + w, y + h, col);
    }
}
