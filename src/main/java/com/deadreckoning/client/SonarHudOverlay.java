package com.deadreckoning.client;

import com.deadreckoning.network.SyncSonarDataPacket;
import com.deadreckoning.network.SyncSonarDataPacket.BlipContact;
import com.deadreckoning.network.SyncSonarDataPacket.BlipType;
import com.deadreckoning.network.SyncSonarDataPacket.DiverContact;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.sonar.SonarScanner;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SonarHudOverlay implements IGuiOverlay {
    public static final SonarHudOverlay OVERLAY = new SonarHudOverlay();

    private static final int COLOR_BG = 0xCC041208;
    private static final int COLOR_SCOPE_BG = 0xEE020C05;
    private static final int COLOR_SCANLINE = 0x220E4A22;
    private static final int COLOR_BORDER_OUTER = 0xFF1EFF62;
    private static final int COLOR_BORDER_INNER = 0xFF0B5C24;
    private static final int COLOR_GRID = 0x55168A38;
    private static final int COLOR_TEXT_BRIGHT = 0xFF4CFF7E;
    private static final int COLOR_TEXT_DIM = 0xFF1FA64B;
    private static final int COLOR_TEXT_WARN = 0xFFFFCC33;
    private static final int COLOR_TEXT_DANGER = 0xFFFF4444;
    private static final int COLOR_TEXT_CYAN = 0xFF4CEEFF;
    private static final int COLOR_TEXT_GOLD = 0xFFFFD84C;
    private static final int COLOR_TEXT_ORANGE = 0xFFFF8822;
    private static final int COLOR_WALL_FILL = 0x44AA1144;
    private static final int COLOR_WALL_LINE = 0xFFFF2266;
    private static final int COLOR_ORE = 0xFFA6FF66;

    @Override
    public void render(ForgeGui gui, GuiGraphics guiGraphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug) {
            return;
        }

        PlayerRole role = ClientRoleState.getRole();
        if (role == PlayerRole.DISPATCHER && ClientRoleState.isSonarHudEnabled()) {
            renderDispatcherSonar(guiGraphics, mc.font, screenWidth, screenHeight);
        } else if (role == PlayerRole.DIVER) {
            renderDiverStatusBadge(guiGraphics, mc.font);
        }

        // Crosshair tooltip pill when aiming at Dispatcher cab levers / 8 switches / CRT monitor
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        if (hover != null && mc.screen == null) {
            renderCabHoverTooltip(guiGraphics, mc.font, screenWidth, screenHeight, hover);
        }

        // Compact top-center banner when train is built & Void Wall is waiting for first move
        if (ClientTrainState.isTrainBuilt() && ClientTrainState.isWallArmed() && !ClientTrainState.isWallActive()) {
            String msg = "DR-1047 НА СТАРТЕ  •  Стена Пустоты ждёт, пока Диспетчер двинет рычаг ТЯГИ";
            int tw = mc.font.width(msg) + 16;
            int bx = (screenWidth - tw) / 2;
            guiGraphics.fill(bx, 6, bx + tw, 20, 0xCC1C140A);
            drawRectBorder(guiGraphics, bx, 6, tw, 14, 0xFFFFB833);
            guiGraphics.drawCenteredString(mc.font, msg, screenWidth / 2, 9, 0xFFFFE088);
        } else if (!ClientLobbyState.isGameStarted()
                && com.deadreckoning.lobby.LobbyBuilder.isInsideLobby(mc.player.blockPosition())
                && mc.screen == null) {
            String hint = "ЛОББИ  •  ПКМ по панелям на стене  или  [K] — Меню настроек";
            int tw = mc.font.width(hint) + 14;
            int bx = (screenWidth - tw) / 2;
            guiGraphics.fill(bx, 6, bx + tw, 20, 0xCC180B0D);
            drawRectBorder(guiGraphics, bx, 6, tw, 14, 0xFFCC3333);
            guiGraphics.drawCenteredString(mc.font, hint, screenWidth / 2, 9, 0xFFFFD6CE);
        }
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

    private static void renderDispatcherSonar(GuiGraphics gg, Font font, int screenWidth, int screenHeight) {
        SyncSonarDataPacket scan = ClientSonarState.getLatestScan();
        long now = System.currentTimeMillis();
        boolean pulseFast = ((now / 260L) & 1L) == 0L;
        boolean pulseSlow = ((now / 520L) & 1L) == 0L;

        float scale = (screenWidth < 460 || screenHeight < 260) ? 0.65F : 0.78F;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(6.0F, 6.0F, 0.0F);
        pose.scale(scale, scale, 1.0F);

        final int panelW = 204;
        final int scopeSize = 90;
        final int scopeX = (panelW - scopeSize) / 2;
        final int scopeY = 18;

        List<TelemetryLine> lines = buildTelemetryLines(scan, pulseFast);
        int textStartY = scopeY + scopeSize + 8;
        int panelH = textStartY + lines.size() * 10 + 16;

        // Outer phosphor casing
        gg.fill(0, 0, panelW, panelH, COLOR_BG);
        drawBorder(gg, 0, 0, panelW, panelH, COLOR_BORDER_OUTER);
        drawBorder(gg, 2, 2, panelW - 4, panelH - 4, COLOR_BORDER_INNER);

        // Header bar
        gg.fill(3, 3, panelW - 3, 14, 0xCC0A2E14);
        String radiusTag = scan != null ? ("R=" + scan.getScanRadius() + "м") : "ПОИСК...";
        gg.drawString(font, "[ СОНАР :: DEAD RECKONING ]", 6, 5, COLOR_TEXT_BRIGHT, false);
        int rWidth = font.width(radiusTag);
        gg.drawString(font, radiusTag, panelW - rWidth - 6, 5, COLOR_TEXT_DIM, false);

        // Radar scope viewport
        gg.fill(scopeX, scopeY, scopeX + scopeSize, scopeY + scopeSize, COLOR_SCOPE_BG);
        for (int sy = scopeY; sy < scopeY + scopeSize; sy += 2) {
            gg.fill(scopeX, sy, scopeX + scopeSize, sy + 1, COLOR_SCANLINE);
        }

        int cx = scopeX + scopeSize / 2;
        int cy = scopeY + scopeSize / 2;
        int maxR = scopeSize / 2 - 4;

        // Void Wall danger zone (-X left side of scope)
        if (scan != null && scan.isWallInitialized()) {
            double dxWall = scan.getWallX() - scan.getOrigin().getX();
            float normX = (float) (dxWall / Math.max(1, scan.getScanRadius()));
            int wallPx = cx + Math.round(normX * maxR);
            int clampedLine = Mth.clamp(wallPx, scopeX, scopeX + scopeSize - 1);
            if (wallPx >= scopeX) {
                gg.fill(scopeX, scopeY, clampedLine, scopeY + scopeSize, COLOR_WALL_FILL);
                int lineCol = pulseFast ? COLOR_WALL_LINE : 0xFFAA1144;
                gg.fill(clampedLine, scopeY, Math.min(scopeX + scopeSize, clampedLine + 2), scopeY + scopeSize, lineCol);
            }
        }

        // Crosshair axes & concentric range rings
        gg.fill(scopeX + 2, cy, scopeX + scopeSize - 2, cy + 1, COLOR_GRID);
        gg.fill(cx, scopeY + 2, cx + 1, scopeY + scopeSize - 2, COLOR_GRID);
        drawCircle(gg, cx, cy, maxR / 3, COLOR_GRID);
        drawCircle(gg, cx, cy, (maxR * 2) / 3, COLOR_GRID);
        drawCircle(gg, cx, cy, maxR, 0xAA1EFF62);

        // Rotating phosphor sweep line with short afterglow trail
        double sweepAngle = ((now % 3200L) / 3200.0D) * (Math.PI * 2.0D);
        for (int trail = 5; trail >= 0; trail--) {
            double a = sweepAngle - trail * 0.065D;
            int alpha = trail == 0 ? 0xDD : (0x66 - trail * 0x10);
            int sweepColor = (alpha << 24) | 0x22FF66;
            int ex = cx + (int) Math.round(Math.sin(a) * maxR);
            int ey = cy - (int) Math.round(Math.cos(a) * maxR);
            drawPixelLine(gg, cx, cy, ex, ey, sweepColor);
        }

        // Compass labels around the scope
        gg.drawString(font, "С", cx - 2, scopeY + 2, COLOR_TEXT_DIM, false);
        gg.drawString(font, "Ю", cx - 2, scopeY + scopeSize - 9, COLOR_TEXT_DIM, false);
        gg.drawString(font, "З", scopeX + 2, cy - 4, COLOR_TEXT_DIM, false);
        gg.drawString(font, "В", scopeX + scopeSize - 8, cy - 4, COLOR_TEXT_DIM, false);

        // Plot contacts on the radar scope
        if (scan != null) {
            BlockPos origin = scan.getOrigin();
            float radius = Math.max(1.0F, scan.getScanRadius());

            // 1. Loot & Ore blips (bottom layer)
            for (BlipContact blip : scan.getBlips()) {
                if (blip.type() == BlipType.LOOT) {
                    int[] pt = projectToScope(cx, cy, maxR, blip.x() - origin.getX(), blip.z() - origin.getZ(), radius, false);
                    if (pt != null) {
                        gg.fill(pt[0] - 1, pt[1] - 1, pt[0] + 1, pt[1] + 1, COLOR_TEXT_BRIGHT);
                    }
                } else if (blip.type() == BlipType.ORE) {
                    int[] pt = projectToScope(cx, cy, maxR, blip.x() - origin.getX(), blip.z() - origin.getZ(), radius, false);
                    if (pt != null) {
                        gg.fill(pt[0], pt[1], pt[0] + 2, pt[1] + 2, COLOR_ORE);
                    }
                }
            }

            // 2. Cliff hazards ahead on +X
            for (BlipContact blip : scan.getBlips()) {
                if (blip.type() == BlipType.CLIFF) {
                    int[] pt = projectToScope(cx, cy, maxR, blip.x() - origin.getX(), blip.z() - origin.getZ(), radius, true);
                    if (pt != null) {
                        int col = pulseFast ? COLOR_TEXT_ORANGE : 0xFF994411;
                        gg.fill(pt[0] - 1, pt[1] - 2, pt[0] + 2, pt[1] + 2, col);
                    }
                }
            }

            // 3. Active Radio Flares (clamped to rim if outside 100m so always visible!)
            for (BlipContact blip : scan.getBlips()) {
                if (blip.type() == BlipType.FLARE) {
                    int[] pt = projectToScope(cx, cy, maxR, blip.x() - origin.getX(), blip.z() - origin.getZ(), radius, true);
                    if (pt != null) {
                        int col = pulseSlow ? COLOR_TEXT_GOLD : 0xFFCC8800;
                        gg.fill(pt[0] - 2, pt[1], pt[0] + 3, pt[1] + 1, col);
                        gg.fill(pt[0], pt[1] - 2, pt[0] + 1, pt[1] + 3, col);
                    }
                }
            }

            // 4. Hostile mobs near Diver
            for (BlipContact blip : scan.getBlips()) {
                if (blip.type() == BlipType.HOSTILE) {
                    int[] pt = projectToScope(cx, cy, maxR, blip.x() - origin.getX(), blip.z() - origin.getZ(), radius, false);
                    if (pt != null) {
                        int col = pulseFast ? COLOR_TEXT_DANGER : 0xFFAA1111;
                        gg.fill(pt[0] - 1, pt[1] - 1, pt[0] + 2, pt[1] + 2, col);
                    }
                }
            }

            // 5. Diver contact + tether line
            DiverContact diver = scan.getDiver();
            if (diver != null) {
                int[] pt = projectToScope(cx, cy, maxR, diver.x() - origin.getX(), diver.z() - origin.getZ(), radius, true);
                if (pt != null) {
                    if (diver.tethered()) {
                        int lineCol = diver.winching() ? 0xDDFFCC33 : 0x884CEEFF;
                        drawPixelLine(gg, cx, cy, pt[0], pt[1], lineCol);
                    }
                    int dCol = diver.winching() && pulseFast ? COLOR_TEXT_GOLD : COLOR_TEXT_CYAN;
                    gg.fill(pt[0] - 2, pt[1] - 1, pt[0] + 3, pt[1] + 2, dCol);
                    gg.fill(pt[0] - 1, pt[1] - 2, pt[0] + 2, pt[1] + 3, dCol);
                }
            }
        }

        // Base center marker (+)
        gg.fill(cx - 2, cy, cx + 3, cy + 1, 0xFFFFFFFF);
        gg.fill(cx, cy - 2, cx + 1, cy + 3, 0xFFFFFFFF);

        drawBorder(gg, scopeX, scopeY, scopeSize, scopeSize, COLOR_BORDER_INNER);

        // Divider above ASCII telemetry readout
        gg.fill(5, textStartY - 4, panelW - 5, textStartY - 3, COLOR_BORDER_INNER);

        int ty = textStartY;
        for (TelemetryLine line : lines) {
            gg.drawString(font, line.text(), 6, ty, line.color(), false);
            ty += 10;
        }

        // Compact legend footer with crisp pixel swatches
        gg.fill(5, panelH - 13, panelW - 5, panelH - 12, COLOR_BORDER_INNER);
        int ly = panelH - 10;
        gg.fill(6, ly + 2, 10, ly + 6, COLOR_TEXT_CYAN);
        gg.drawString(font, "Ныр", 12, ly, COLOR_TEXT_CYAN, false);
        gg.fill(40, ly + 2, 44, ly + 6, COLOR_TEXT_DANGER);
        gg.drawString(font, "Враг", 46, ly, COLOR_TEXT_DANGER, false);
        gg.fill(78, ly + 2, 82, ly + 6, COLOR_TEXT_GOLD);
        gg.drawString(font, "Маяк", 84, ly, COLOR_TEXT_GOLD, false);
        gg.fill(118, ly + 2, 122, ly + 6, COLOR_TEXT_BRIGHT);
        gg.drawString(font, "Лут", 124, ly, COLOR_TEXT_BRIGHT, false);
        gg.fill(152, ly + 2, 156, ly + 6, COLOR_TEXT_ORANGE);
        gg.drawString(font, "Обрыв", 158, ly, COLOR_TEXT_ORANGE, false);

        pose.popPose();
    }

    private static List<TelemetryLine> buildTelemetryLines(SyncSonarDataPacket scan, boolean pulseFast) {
        List<TelemetryLine> lines = new ArrayList<>();
        if (scan == null) {
            lines.add(new TelemetryLine("Ожидание сигнала сонара...", COLOR_TEXT_DIM));
            lines.add(new TelemetryLine("ПКМ по Консоли Сонара для скан.", COLOR_TEXT_DIM));
            return lines;
        }

        BlockPos origin = scan.getOrigin();

        // 1. Void Wall distance & ETA
        if (!scan.isWallInitialized()) {
            lines.add(new TelemetryLine("СТЕНА: НЕ АКТИВНА", COLOR_TEXT_DIM));
        } else {
            double dist = origin.getX() - scan.getWallX();
            String eta = SonarScanner.formatEta(dist, scan.getWallSpeed(), scan.isWallActive());
            if (dist <= 0.0D) {
                lines.add(new TelemetryLine(
                        String.format(Locale.ROOT, "СТЕНА: ПРОРЫВ! (%.0fм)", dist),
                        pulseFast ? COLOR_TEXT_DANGER : COLOR_TEXT_WARN
                ));
            } else {
                String state = scan.isWallActive()
                        ? String.format(Locale.ROOT, "%.1fм/с", scan.getWallSpeed())
                        : "ПАУЗА";
                int col = dist < 25.0D
                        ? (pulseFast ? COLOR_TEXT_DANGER : COLOR_TEXT_WARN)
                        : (dist < 60.0D ? COLOR_TEXT_WARN : COLOR_TEXT_BRIGHT);
                lines.add(new TelemetryLine(
                        String.format(Locale.ROOT, "СТЕНА: %.0fм (%s) %s", dist, eta, state),
                        col
                ));
            }
        }

        // 2. Diver contact
        DiverContact diver = scan.getDiver();
        if (diver != null) {
            String bearing = SonarScanner.formatBearing(diver.x() - origin.getX(), diver.z() - origin.getZ());
            String shortName = truncate(diver.name(), 11);
            lines.add(new TelemetryLine(
                    String.format(Locale.ROOT, "[DIVER] %s %.0fм %s", shortName, diver.distance(), bearing),
                    COLOR_TEXT_CYAN
            ));

            int ox = Math.round(diver.oxygen());
            String tetherTag = diver.winching() ? "ЛЕБЁДКА!" : (diver.tethered() ? "ТРОС" : "ОТЦЕПЛЕН!");
            int oxCol = ox <= 25 ? COLOR_TEXT_DANGER : (diver.tethered() ? COLOR_TEXT_CYAN : COLOR_TEXT_WARN);
            lines.add(new TelemetryLine(
                    "  O2: " + ox + "% " + asciiBar(ox, 8) + " " + tetherTag,
                    oxCol
            ));
        } else {
            lines.add(new TelemetryLine("[DIVER] нет сигнала", COLOR_TEXT_DIM));
        }

        // Group blips by category
        List<BlipContact> hostiles = new ArrayList<>();
        List<BlipContact> flares = new ArrayList<>();
        List<BlipContact> loot = new ArrayList<>();
        List<BlipContact> ores = new ArrayList<>();
        for (BlipContact b : scan.getBlips()) {
            switch (b.type()) {
                case HOSTILE -> hostiles.add(b);
                case FLARE -> flares.add(b);
                case LOOT -> loot.add(b);
                case ORE -> ores.add(b);
                case CLIFF -> {
                    // Handled via dedicated cliffDistanceAhead / cliffDropDepth fields
                }
            }
        }

        // 3. Hostiles near Diver
        if (hostiles.isEmpty()) {
            lines.add(new TelemetryLine("[HOSTILE] Чисто", COLOR_TEXT_DIM));
        } else {
            BlipContact near = hostiles.get(0);
            int refX = diver != null ? diver.x() : origin.getX();
            int refZ = diver != null ? diver.z() : origin.getZ();
            String hDir = SonarScanner.formatBearing(near.x() - refX, near.z() - refZ);
            lines.add(new TelemetryLine(
                    String.format(Locale.ROOT, "[HOSTILE] %d | ближ. %.0fм %s", hostiles.size(), near.distance(), hDir),
                    COLOR_TEXT_DANGER
            ));
        }

        // 4. Active Flares
        if (flares.isEmpty()) {
            lines.add(new TelemetryLine("[FLARE] Активных маяков: 0", COLOR_TEXT_DIM));
        } else {
            int maxShow = Math.min(2, flares.size());
            for (int i = 0; i < maxShow; i++) {
                BlipContact f = flares.get(i);
                String fDir = SonarScanner.formatBearing(f.x() - origin.getX(), f.z() - origin.getZ());
                String prefix = i == 0 ? "[FLARE] " : "  + ";
                lines.add(new TelemetryLine(
                        prefix + truncate(f.label(), 10) + " " + Math.round(f.distance()) + "м " + fDir,
                        COLOR_TEXT_GOLD
                ));
            }
            if (flares.size() > 2) {
                lines.add(new TelemetryLine("  ...и ещё маяков: " + (flares.size() - 2), COLOR_TEXT_GOLD));
            }
        }

        // 5. Loot & Ores
        String lootText = "[LOOT] Сунд: " + loot.size() + " | Руды: " + ores.size();
        if (!loot.isEmpty()) {
            BlipContact c = loot.get(0);
            String lDir = SonarScanner.formatBearing(c.x() - origin.getX(), c.z() - origin.getZ());
            lootText += " (" + Math.round(c.distance()) + "м " + lDir.split(" ")[0] + ")";
        }
        lines.add(new TelemetryLine(lootText, loot.isEmpty() && ores.isEmpty() ? COLOR_TEXT_DIM : COLOR_TEXT_BRIGHT));

        // 6. Cliff hazard 30m ahead along +X
        if (scan.hasCliffHazard()) {
            lines.add(new TelemetryLine(
                    "[КУРС +X] ⚠ ОБРЫВ -" + scan.getCliffDropDepth() + "м через " + scan.getCliffDistanceAhead() + "м!",
                    pulseFast ? COLOR_TEXT_ORANGE : COLOR_TEXT_WARN
            ));
        } else {
            lines.add(new TelemetryLine("[КУРС +X] Путь чист (30м В)", COLOR_TEXT_DIM));
        }

        // 7. Mobile Walker Base fuel & distance telemetry
        if (scan.isWalkerBuilt()) {
            int maxF = Math.max(1, scan.getWalkerMaxFuel());
            int fuelPct = Mth.clamp(Math.round((scan.getWalkerFuel() * 100.0F) / maxF), 0, 100);
            String autoTag = scan.isAutoDrive() ? " [АВТО]" : "";
            int fCol = scan.getWalkerFuel() <= 16
                    ? (pulseFast ? COLOR_TEXT_DANGER : COLOR_TEXT_WARN)
                    : (scan.isAutoDrive() ? COLOR_TEXT_GOLD : COLOR_TEXT_BRIGHT);
            lines.add(new TelemetryLine(
                    "ХОД: " + scan.getWalkerFuel() + "/" + maxF + " " + asciiBar(fuelPct, 6)
                            + " +" + scan.getDistanceTraveled() + "м" + autoTag,
                    fCol
            ));
        }

        return lines;
    }

    private static void renderDiverStatusBadge(GuiGraphics gg, Font font) {
        int ox = Math.round(ClientRoleState.getOxygen());
        boolean tethered = ClientRoleState.isTethered();
        boolean winching = ClientRoleState.isWinching();

        String status = winching ? "ЛЕБЁДКА!" : (tethered ? "ТРОС ОК" : "БЕЗ ТРОСА");
        int barColor = ox <= 20 ? COLOR_TEXT_DANGER : (ox <= 50 ? COLOR_TEXT_WARN : COLOR_TEXT_CYAN);

        int x = 6;
        int y = 6;
        int w = 132;
        int h = 24;

        gg.fill(x, y, x + w, y + h, 0xAA06161C);
        drawBorder(gg, x, y, w, h, tethered ? 0xFF33D6FF : 0xFFFF6644);

        gg.drawString(font, "O2 " + ox + "%", x + 5, y + 4, barColor, false);
        int statusW = font.width(status);
        gg.drawString(font, status, x + w - statusW - 5, y + 4, tethered ? COLOR_TEXT_BRIGHT : COLOR_TEXT_WARN, false);

        int barX = x + 5;
        int barY = y + 15;
        int barW = w - 10;
        int fillW = Mth.clamp(Math.round(barW * (ox / 100.0F)), 0, barW);
        gg.fill(barX, barY, barX + barW, barY + 5, 0xFF0E2933);
        if (fillW > 0) {
            gg.fill(barX, barY, barX + fillW, barY + 5, barColor);
        }
    }

    private static int[] projectToScope(int cx, int cy, int maxR, int dx, int dz, float radius, boolean clampToRim) {
        double nx = dx / (double) radius;
        double nz = dz / (double) radius;
        double len = Math.sqrt(nx * nx + nz * nz);
        if (len > 1.0D) {
            if (!clampToRim) {
                return null;
            }
            nx /= len;
            nz /= len;
        }
        int px = cx + (int) Math.round(nx * (maxR - 1));
        int py = cy + (int) Math.round(nz * (maxR - 1));
        return new int[]{px, py};
    }

    private static void drawBorder(GuiGraphics gg, int x, int y, int w, int h, int color) {
        gg.fill(x, y, x + w, y + 1, color);
        gg.fill(x, y + h - 1, x + w, y + h, color);
        gg.fill(x, y, x + 1, y + h, color);
        gg.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawCircle(GuiGraphics gg, int cx, int cy, int r, int color) {
        if (r <= 0) {
            return;
        }
        int x = r;
        int y = 0;
        int err = 1 - r;
        while (x >= y) {
            plot(gg, cx + x, cy + y, color);
            plot(gg, cx + y, cy + x, color);
            plot(gg, cx - y, cy + x, color);
            plot(gg, cx - x, cy + y, color);
            plot(gg, cx - x, cy - y, color);
            plot(gg, cx - y, cy - x, color);
            plot(gg, cx + y, cy - x, color);
            plot(gg, cx + x, cy - y, color);
            y++;
            if (err < 0) {
                err += 2 * y + 1;
            } else {
                x--;
                err += 2 * (y - x + 1);
            }
        }
    }

    private static void drawPixelLine(GuiGraphics gg, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int x = x0;
        int y = y0;
        while (true) {
            plot(gg, x, y, color);
            if (x == x1 && y == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
    }

    private static void plot(GuiGraphics gg, int x, int y, int color) {
        gg.fill(x, y, x + 1, y + 1, color);
    }

    private static String asciiBar(int percent, int width) {
        int filled = Mth.clamp(Math.round((percent / 100.0F) * width), 0, width);
        StringBuilder sb = new StringBuilder(width + 2);
        sb.append('[');
        for (int i = 0; i < width; i++) {
            sb.append(i < filled ? '#' : '-');
        }
        sb.append(']');
        return sb.toString();
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 1) + ".";
    }

    private record TelemetryLine(String text, int color) {
    }
}
