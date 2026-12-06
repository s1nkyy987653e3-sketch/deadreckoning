package com.deadreckoning.client;

import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.role.PlayerRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * Clean, minimal HUD badges for Dispatcher & Diver.
 * The full interactive radar terminal now lives in {@link SonarConsoleScreen}
 * (opened via RMB on the Sonar Console or cab CRT) so the corner of the screen stays unobstructed!
 */
public class SonarHudOverlay implements IGuiOverlay {
    public static final SonarHudOverlay OVERLAY = new SonarHudOverlay();

    private static final int COLOR_BRIGHT = 0xFF4CFF7E;
    private static final int COLOR_WARN = 0xFFFFCC33;
    private static final int COLOR_DANGER = 0xFFFF4444;
    private static final int COLOR_CYAN = 0xFF4CEEFF;

    @Override
    public void render(ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug) {
            return;
        }
        if (mc.screen instanceof IntroCutsceneScreen) {
            return;
        }

        PlayerRole role = ClientRoleState.getRole();
        int badgeBottomY = 6;

        if (role == PlayerRole.DISPATCHER && ClientTrainState.isTrainBuilt()) {
            badgeBottomY = renderDispatcherCompactPill(gg, mc.font);
        } else if (role == PlayerRole.DIVER) {
            badgeBottomY = renderDiverStatusBadge(gg, mc.font);
        }

        // Active Sky-Shield countdown pill for Dispatcher
        int shieldTicks = ClientRoleState.getSkyShieldTicks();
        if (shieldTicks > 0) {
            int sec = Math.max(1, (shieldTicks + 19) / 20);
            int col = sec <= 8 ? COLOR_WARN : COLOR_CYAN;
            String txt = "🛡 КУПОЛ: " + sec + "с";
            int w = mc.font.width(txt) + 12;
            gg.fill(6, badgeBottomY + 4, 6 + w, badgeBottomY + 18, 0xBB061822);
            drawRectBorder(gg, 6, badgeBottomY + 4, w, 14, col);
            gg.drawString(mc.font, txt, 12, badgeBottomY + 7, col, false);
            badgeBottomY += 18;
        }

        // Downed teammate reminder pill (visible so rescuer knows to use Revive Beacon)
        String downedMate = ClientRoleState.getDownedMateName();
        if (!downedMate.isEmpty() && !ClientRoleState.isDowned()) {
            boolean blink = ((System.currentTimeMillis() / 420L) & 1L) == 0L;
            String txt = "☠ " + downedMate + " повержен (Реаниматор)";
            int w = mc.font.width(txt) + 12;
            gg.fill(6, badgeBottomY + 4, 6 + w, badgeBottomY + 18, 0xCC28080A);
            drawRectBorder(gg, 6, badgeBottomY + 4, w, 14, blink ? COLOR_DANGER : COLOR_WARN);
            gg.drawString(mc.font, txt, 12, badgeBottomY + 7, blink ? 0xFFFF8888 : COLOR_WARN, false);
        }

        // Crosshair tooltip pill when aiming at cab levers / switches / CRT
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        if (hover != null && mc.screen == null) {
            renderCabHoverTooltip(gg, mc.font, screenWidth, screenHeight, hover);
        }

        // Concise top-center contextual banner
        if (ClientRoleState.isDowned()) {
            String msg = "☠ ВЫ ПОВЕРЖЕНЫ  •  Ожидайте реанимации от напарника";
            drawTopBanner(gg, mc.font, screenWidth, msg, 0xCC28080A, COLOR_DANGER, 0xFFFFB0B0);
        } else if (ClientTrainState.isTrainBuilt() && ClientTrainState.isWallArmed() && !ClientTrainState.isWallActive()) {
            String msg = "DR-1047 НА СТАРТЕ  •  Стена Пустоты ждёт движения поезда";
            drawTopBanner(gg, mc.font, screenWidth, msg, 0xCC1C140A, 0xFFFFB833, 0xFFFFE088);
        } else if (!ClientLobbyState.isGameStarted()
                && LobbyBuilder.isInsideLobby(mc.player.blockPosition())
                && mc.screen == null) {
            String hint = "ЛОББИ  •  ПКМ по панелям  или  [K] — Настройки";
            drawTopBanner(gg, mc.font, screenWidth, hint, 0xCC180B0D, 0xFFCC3333, 0xFFFFD6CE);
        }
    }

    private static int renderDispatcherCompactPill(GuiGraphics gg, Font font) {
        int fuel = ClientTrainState.getFuel();
        int maxFuel = Math.max(1, ClientTrainState.getMaxFuel());
        int spd = Math.round(ClientTrainState.getSmoothSpeedKmh());
        int fuelCol = fuel <= 35 ? COLOR_DANGER : (fuel <= 80 ? COLOR_WARN : COLOR_BRIGHT);

        int x = 6;
        int y = 6;
        int w = 138;
        int h = 24;
        gg.fill(x, y, x + w, y + h, 0xAA06160C);
        drawRectBorder(gg, x, y, w, h, fuel <= 35 ? COLOR_DANGER : 0xFF28D860);

        gg.drawString(font, spd + " км/ч", x + 5, y + 4, 0xFFD8FFE4, false);
        String fTxt = "ТОПЛ " + fuel;
        gg.drawString(font, fTxt, x + w - font.width(fTxt) - 5, y + 4, fuelCol, false);

        int bx = x + 5;
        int by = y + 15;
        int bw = w - 10;
        int fill = Mth.clamp(Math.round(bw * (fuel / (float) maxFuel)), 0, bw);
        gg.fill(bx, by, bx + bw, by + 5, 0xFF0E2614);
        if (fill > 0) {
            gg.fill(bx, by, bx + fill, by + 5, fuelCol);
        }
        return y + h;
    }

    private static int renderDiverStatusBadge(GuiGraphics gg, Font font) {
        int ox = Math.round(ClientRoleState.getOxygen());
        boolean tethered = ClientRoleState.isTethered();
        boolean winching = ClientRoleState.isWinching();

        String status = winching ? "ЛЕБЁДКА!" : (tethered ? "ТРОС ОК" : "БЕЗ ТРОСА");
        int barColor = ox <= 20 ? COLOR_DANGER : (ox <= 50 ? COLOR_WARN : COLOR_CYAN);

        int x = 6;
        int y = 6;
        int w = 132;
        int h = 24;

        gg.fill(x, y, x + w, y + h, 0xAA06161C);
        drawRectBorder(gg, x, y, w, h, tethered ? 0xFF33D6FF : 0xFFFF6644);

        gg.drawString(font, "O2 " + ox + "%", x + 5, y + 4, barColor, false);
        gg.drawString(font, status, x + w - font.width(status) - 5, y + 4, tethered ? COLOR_BRIGHT : COLOR_WARN, false);

        int barX = x + 5;
        int barY = y + 15;
        int barW = w - 10;
        int fillW = Mth.clamp(Math.round(barW * (ox / 100.0F)), 0, barW);
        gg.fill(barX, barY, barX + barW, barY + 5, 0xFF0E2933);
        if (fillW > 0) {
            gg.fill(barX, barY, barX + fillW, barY + 5, barColor);
        }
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
        int border = switch (hover.target()) {
            case THROTTLE -> 0xFF38FF70;
            case BRAKE -> 0xFFFF4D3D;
            case CRT_SCREEN -> 0xFF4CFF7E;
            default -> 0xFFFFC844;
        };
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
