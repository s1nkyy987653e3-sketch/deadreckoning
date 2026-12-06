package com.deadreckoning.client;

import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SonarActionPacket;
import com.deadreckoning.network.SyncSonarDataPacket;
import com.deadreckoning.network.SyncSonarDataPacket.BlipContact;
import com.deadreckoning.network.SyncSonarDataPacket.BlipType;
import com.deadreckoning.network.SyncSonarDataPacket.DiverContact;
import com.deadreckoning.sonar.SonarScanner;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Clean, interactive CRT Sonar Terminal screen opened by right-clicking {@code sonar_console}
 * or the cab CRT monitor / RADAR switch — completely replacing the obstructive corner HUD!
 */
public class SonarConsoleScreen extends Screen {
    private static final int WIN_W = 396;
    private static final int WIN_H = 242;

    private static final int COL_BG = 0xF2041008;
    private static final int COL_SCOPE = 0xFF020B05;
    private static final int COL_BORDER = 0xFF28F06C;
    private static final int COL_BORDER_DIM = 0xFF0D5E29;
    private static final int COL_GRID = 0x55189940;
    private static final int COL_BRIGHT = 0xFF55FF88;
    private static final int COL_DIM = 0xFF229E4B;
    private static final int COL_WARN = 0xFFFFCC33;
    private static final int COL_DANGER = 0xFFFF4040;
    private static final int COL_CYAN = 0xFF4CEEFF;
    private static final int COL_GOLD = 0xFFFFD84C;
    private static final int COL_ORANGE = 0xFFFF8822;
    private static final int COL_ORE = 0xFFA6FF66;

    private int px;
    private int py;
    private boolean showLoot = true;
    private boolean showOres = true;
    private boolean showHostiles = true;
    private final List<Zone> zones = new ArrayList<>();

    public SonarConsoleScreen() {
        super(Component.literal("Консоль сонара DR-1047"));
    }

    @Override
    protected void init() {
        super.init();
        px = (this.width - WIN_W) / 2;
        py = (this.height - WIN_H) / 2;
        zones.clear();

        // Filter toggles under the circular radar scope
        int fx = px + 14;
        int fy = py + 190;
        zones.add(new Zone("flt_hostile", fx, fy, 52, 16, () -> showHostiles = !showHostiles));
        zones.add(new Zone("flt_loot", fx + 56, fy, 46, 16, () -> showLoot = !showLoot));
        zones.add(new Zone("flt_ores", fx + 106, fy, 46, 16, () -> showOres = !showOres));

        // Interactive action buttons along bottom right
        int bx = px + 178;
        int by = py + 184;
        zones.add(new Zone("ping", bx, by, 100, 22, () -> sendAction(SonarActionPacket.Action.PING)));
        zones.add(new Zone("winch", bx + 106, by, 98, 22, () -> sendAction(SonarActionPacket.Action.WINCH)));
        zones.add(new Zone("doors", bx, by + 27, 66, 20, () -> sendAction(SonarActionPacket.Action.TOGGLE_DOORS)));
        zones.add(new Zone("horn", bx + 71, by + 27, 62, 20, () -> sendAction(SonarActionPacket.Action.HORN)));
        zones.add(new Zone("close", bx + 138, by + 27, 66, 20, this::onClose));
    }

    private void sendAction(SonarActionPacket.Action action) {
        ModNetwork.sendToServer(new SonarActionPacket(action));
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.45F, 1.25F);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Zone z : zones) {
                if (z.hit(mouseX, mouseY)) {
                    z.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        SyncSonarDataPacket scan = ClientSonarState.getLatestScan();
        long now = System.currentTimeMillis();
        boolean pulseFast = ((now / 260L) & 1L) == 0L;
        boolean pulseSlow = ((now / 520L) & 1L) == 0L;

        // Heavy steel CRT casing
        g.fill(px - 3, py - 3, px + WIN_W + 3, py + WIN_H + 3, 0xFF0A0D0B);
        g.fill(px, py, px + WIN_W, py + WIN_H, COL_BG);
        drawBorder(g, px, py, WIN_W, WIN_H, COL_BORDER);
        drawBorder(g, px + 2, py + 2, WIN_W - 4, WIN_H - 4, COL_BORDER_DIM);

        // Header bar
        g.fill(px + 3, py + 3, px + WIN_W - 3, py + 19, 0xFF0A2813);
        g.drawString(this.font, "СОНАР  ::  ТЕРМИНАЛ DR-1047", px + 10, py + 7, COL_BRIGHT, false);
        String radiusTxt = scan != null ? ("R = " + scan.getScanRadius() + " м") : "ПОИСК СИГНАЛА…";
        g.drawString(this.font, radiusTxt, px + WIN_W - this.font.width(radiusTxt) - 10, py + 7, COL_DIM, false);

        // ── LEFT: Large crisp radar scope (152x152) ──
        int sx = px + 14;
        int sy = py + 28;
        int ss = 152;
        g.fill(sx, sy, sx + ss, sy + ss, COL_SCOPE);
        for (int lineY = sy; lineY < sy + ss; lineY += 3) {
            g.fill(sx, lineY, sx + ss, lineY + 1, 0x1E166630);
        }

        int cx = sx + ss / 2;
        int cy = sy + ss / 2;
        int maxR = ss / 2 - 6;

        // Void Wall danger overlay on -X side
        if (scan != null && scan.isWallInitialized()) {
            double dxWall = scan.getWallX() - scan.getOrigin().getX();
            float normX = (float) (dxWall / Math.max(1, scan.getScanRadius()));
            int wallPx = cx + Math.round(normX * maxR);
            int clamped = Mth.clamp(wallPx, sx, sx + ss - 1);
            if (wallPx >= sx) {
                g.fill(sx, sy, clamped, sy + ss, 0x48AA1144);
                g.fill(clamped, sy, Math.min(sx + ss, clamped + 2), sy + ss, pulseFast ? 0xFFFF2266 : 0xFFAA1144);
            }
        }

        // Crosshairs & 3 range rings
        g.fill(sx + 3, cy, sx + ss - 3, cy + 1, COL_GRID);
        g.fill(cx, sy + 3, cx + 1, sy + ss - 3, COL_GRID);
        drawCircle(g, cx, cy, maxR / 3, COL_GRID);
        drawCircle(g, cx, cy, (maxR * 2) / 3, COL_GRID);
        drawCircle(g, cx, cy, maxR, 0xAA28F06C);

        // Sweep beam
        double sweep = ((now % 3000L) / 3000.0D) * (Math.PI * 2.0D);
        for (int tr = 6; tr >= 0; tr--) {
            double a = sweep - tr * 0.055D;
            int alpha = tr == 0 ? 0xEE : (0x64 - tr * 0x0D);
            int col = (Math.max(8, alpha) << 24) | 0x26FF6E;
            drawLine(g, cx, cy, cx + (int) Math.round(Math.sin(a) * maxR), cy - (int) Math.round(Math.cos(a) * maxR), col);
        }

        // Compass labels
        g.drawString(this.font, "С", cx - 2, sy + 3, COL_DIM, false);
        g.drawString(this.font, "Ю", cx - 2, sy + ss - 10, COL_DIM, false);
        g.drawString(this.font, "З", sx + 3, cy - 4, COL_DIM, false);
        g.drawString(this.font, "В", sx + ss - 9, cy - 4, COL_DIM, false);

        // Plot blips
        if (scan != null) {
            BlockPos origin = scan.getOrigin();
            float rad = Math.max(1.0F, scan.getScanRadius());
            for (BlipContact b : scan.getBlips()) {
                if (b.type() == BlipType.LOOT && showLoot) {
                    int[] p = project(cx, cy, maxR, b.x() - origin.getX(), b.z() - origin.getZ(), rad, false);
                    if (p != null) g.fill(p[0] - 1, p[1] - 1, p[0] + 2, p[1] + 2, COL_BRIGHT);
                } else if (b.type() == BlipType.ORE && showOres) {
                    int[] p = project(cx, cy, maxR, b.x() - origin.getX(), b.z() - origin.getZ(), rad, false);
                    if (p != null) g.fill(p[0], p[1], p[0] + 2, p[1] + 2, COL_ORE);
                } else if (b.type() == BlipType.CLIFF) {
                    int[] p = project(cx, cy, maxR, b.x() - origin.getX(), b.z() - origin.getZ(), rad, true);
                    if (p != null) g.fill(p[0] - 2, p[1] - 2, p[0] + 2, p[1] + 2, pulseFast ? COL_ORANGE : 0xFF994411);
                } else if (b.type() == BlipType.FLARE) {
                    int[] p = project(cx, cy, maxR, b.x() - origin.getX(), b.z() - origin.getZ(), rad, true);
                    if (p != null) {
                        int c = pulseSlow ? COL_GOLD : 0xFFCC8800;
                        g.fill(p[0] - 3, p[1], p[0] + 4, p[1] + 1, c);
                        g.fill(p[0], p[1] - 3, p[0] + 1, p[1] + 4, c);
                    }
                } else if (b.type() == BlipType.HOSTILE && showHostiles) {
                    int[] p = project(cx, cy, maxR, b.x() - origin.getX(), b.z() - origin.getZ(), rad, false);
                    boolean isEcho = b.label().startsWith("ЭХО");
                    int hc = isEcho ? (pulseFast ? 0xFFC866FF : 0xFF662299) : (pulseFast ? COL_DANGER : 0xFFAA1111);
                    if (p != null) g.fill(p[0] - 2, p[1] - 2, p[0] + 2, p[1] + 2, hc);
                }
            }

            DiverContact diver = scan.getDiver();
            if (diver != null) {
                int[] p = project(cx, cy, maxR, diver.x() - origin.getX(), diver.z() - origin.getZ(), rad, true);
                if (p != null) {
                    if (diver.tethered()) {
                        drawLine(g, cx, cy, p[0], p[1], diver.winching() ? 0xDDFFCC33 : 0x994CEEFF);
                    }
                    int dc = diver.winching() && pulseFast ? COL_GOLD : COL_CYAN;
                    g.fill(p[0] - 3, p[1] - 2, p[0] + 4, p[1] + 3, dc);
                    g.fill(p[0] - 2, p[1] - 3, p[0] + 3, p[1] + 4, dc);
                }
            }
        }

        // CRT static interference during ASH_STORM or low Sonar node integrity
        boolean staticOn = ClientTrainState.getAnomalyType() == com.deadreckoning.world.CanyonAnomalyType.ASH_STORM
                || ClientTrainState.getSonarHp() < 45;
        if (staticOn) {
            int dots = ClientTrainState.getSonarHp() <= 0 ? 140 : 65;
            long seed = now / 60L;
            for (int i = 0; i < dots; i++) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                int nx = sx + 2 + (int) (Math.abs(seed >>> 16) % Math.max(1, ss - 4));
                int ny = sy + 2 + (int) (Math.abs(seed >>> 32) % Math.max(1, ss - 4));
                g.fill(nx, ny, nx + 2, ny + 1, 0x5588FFAA);
            }
        }

        // Train marker (+)
        g.fill(cx - 3, cy, cx + 4, cy + 1, 0xFFFFFFFF);
        g.fill(cx, cy - 3, cx + 1, cy + 4, 0xFFFFFFFF);
        drawBorder(g, sx, sy, ss, ss, COL_BORDER_DIM);

        // Compact live subsystem integrity & latched tick bar along very bottom
        String sysLine = "КОТ:" + ClientTrainState.getBoilerHp() + "%  ТОРМ:" + ClientTrainState.getBrakesHp()
                + "%  СОН:" + ClientTrainState.getSonarHp() + "%  ·  КЛЕЩИ:" + ClientTrainState.getLatchedTickCount();
        int sysCol = (ClientTrainState.getBoilerHp() < 35 || ClientTrainState.getBrakesHp() < 35
                || ClientTrainState.getSonarHp() < 35 || ClientTrainState.getLatchedTickCount() > 0)
                ? COL_WARN : COL_DIM;
        g.drawString(this.font, sysLine, px + 14, py + WIN_H - 13, sysCol, false);

        // Filter toggles under scope
        drawFilterBtn(g, find("flt_hostile"), mouseX, mouseY, "Враги", showHostiles, COL_DANGER);
        drawFilterBtn(g, find("flt_loot"), mouseX, mouseY, "Лут", showLoot, COL_BRIGHT);
        drawFilterBtn(g, find("flt_ores"), mouseX, mouseY, "Руда", showOres, COL_ORE);

        // Legend strip under filters
        int ly = py + 214;
        g.fill(sx, ly + 2, sx + 5, ly + 7, COL_CYAN);
        g.drawString(this.font, "Ныр", sx + 8, ly, COL_CYAN, false);
        g.fill(sx + 38, ly + 2, sx + 43, ly + 7, COL_GOLD);
        g.drawString(this.font, "Маяк", sx + 46, ly, COL_GOLD, false);
        g.fill(sx + 84, ly + 2, sx + 89, ly + 7, COL_ORANGE);
        g.drawString(this.font, "Семафор/Обрыв", sx + 92, ly, COL_ORANGE, false);

        // ── RIGHT: Structured Telemetry Readout ──
        int rx = px + 178;
        int ry = py + 28;
        int rw = 204;
        int rh = 148;
        g.fill(rx, ry, rx + rw, ry + rh, 0xCC031208);
        drawBorder(g, rx, ry, rw, rh, COL_BORDER_DIM);

        int ty = ry + 8;
        if (scan == null) {
            g.drawString(this.font, "Нажмите «СКАН» для обновления.", rx + 8, ty, COL_DIM, false);
        } else {
            BlockPos orig = scan.getOrigin();

            // Wall telemetry
            if (!scan.isWallInitialized()) {
                g.drawString(this.font, "СТЕНА: НЕ АКТИВНА", rx + 8, ty, COL_DIM, false);
            } else {
                double wd = orig.getX() - scan.getWallX();
                String eta = SonarScanner.formatEta(wd, scan.getWallSpeed(), scan.isWallActive());
                int wc = wd < 30 ? (pulseFast ? COL_DANGER : COL_WARN) : (wd < 65 ? COL_WARN : COL_BRIGHT);
                String st = scan.isWallActive() ? String.format(Locale.ROOT, "%.1f м/с", scan.getWallSpeed()) : "ЖДЁТ";
                g.drawString(this.font, String.format(Locale.ROOT, "СТЕНА: %.0fм (%s) · %s", wd, eta, st), rx + 8, ty, wc, false);
            }
            ty += 15;

            // Diver telemetry
            DiverContact d = scan.getDiver();
            if (d != null) {
                String dir = SonarScanner.formatBearing(d.x() - orig.getX(), d.z() - orig.getZ());
                String nm = d.name().length() > 11 ? d.name().substring(0, 10) + "." : d.name();
                g.drawString(this.font, String.format(Locale.ROOT, "НЫРЯЛЬЩИК: %s %.0fм %s", nm, d.distance(), dir),
                        rx + 8, ty, COL_CYAN, false);
                ty += 12;
                int ox = Math.round(d.oxygen());
                int oxCol = ox <= 25 ? COL_DANGER : (ox <= 50 ? COL_WARN : COL_CYAN);
                String tTag = d.winching() ? "ЛЕБЁДКА!" : (d.tethered() ? "ТРОС ОК" : "ОТЦЕПЛЕН");
                g.drawString(this.font, "O2 " + ox + "%", rx + 8, ty, oxCol, false);
                int barX = rx + 56;
                int barW = 72;
                g.fill(barX, ty + 2, barX + barW, ty + 7, 0xFF0A242D);
                g.fill(barX, ty + 2, barX + Mth.clamp(Math.round(barW * ox / 100.0F), 0, barW), ty + 7, oxCol);
                g.drawString(this.font, tTag, rx + 134, ty, d.tethered() ? COL_BRIGHT : COL_WARN, false);
                ty += 16;
            } else {
                g.drawString(this.font, "НЫРЯЛЬЩИК: нет сигнала", rx + 8, ty, COL_DIM, false);
                ty += 18;
            }

            // Downed teammate warning
            String downedMate = ClientRoleState.getDownedMateName();
            if (!downedMate.isEmpty()) {
                g.drawString(this.font, "☠ ПОВЕРЖЕН: " + downedMate + " (Реаниматор!)", rx + 8, ty,
                        pulseFast ? COL_DANGER : COL_WARN, false);
                ty += 13;
            }

            g.fill(rx + 6, ty - 2, rx + rw - 6, ty - 1, COL_BORDER_DIM);
            ty += 4;

            // Count contacts
            int nHost = 0, nLoot = 0, nOre = 0, nFlare = 0;
            BlipContact nearHost = null, nearLoot = null, nearFlare = null;
            for (BlipContact b : scan.getBlips()) {
                switch (b.type()) {
                    case HOSTILE -> { nHost++; if (nearHost == null) nearHost = b; }
                    case LOOT -> { nLoot++; if (nearLoot == null) nearLoot = b; }
                    case ORE -> nOre++;
                    case FLARE -> { nFlare++; if (nearFlare == null) nearFlare = b; }
                    case CLIFF -> {}
                }
            }

            if (nearHost != null) {
                int refX = d != null ? d.x() : orig.getX();
                int refZ = d != null ? d.z() : orig.getZ();
                String hd = SonarScanner.formatBearing(nearHost.x() - refX, nearHost.z() - refZ);
                g.drawString(this.font, String.format(Locale.ROOT, "ВРАГИ: %d · ближ. %.0fм %s", nHost, nearHost.distance(), hd),
                        rx + 8, ty, COL_DANGER, false);
            } else {
                g.drawString(this.font, "ВРАГИ: сектор чист", rx + 8, ty, COL_DIM, false);
            }
            ty += 13;

            if (nearFlare != null) {
                String fd = SonarScanner.formatBearing(nearFlare.x() - orig.getX(), nearFlare.z() - orig.getZ());
                g.drawString(this.font, String.format(Locale.ROOT, "МАЯКИ: %d · %.0fм %s", nFlare, nearFlare.distance(), fd),
                        rx + 8, ty, COL_GOLD, false);
            } else {
                g.drawString(this.font, "МАЯКИ: 0 активных", rx + 8, ty, COL_DIM, false);
            }
            ty += 13;

            String lootTxt = "ЛУТ: " + nLoot + " | РУДЫ: " + nOre;
            if (nearLoot != null) {
                String ld = SonarScanner.formatBearing(nearLoot.x() - orig.getX(), nearLoot.z() - orig.getZ());
                lootTxt += " (" + Math.round(nearLoot.distance()) + "м " + ld.split(" ")[0] + ")";
            }
            g.drawString(this.font, lootTxt, rx + 8, ty, nLoot > 0 ? COL_BRIGHT : COL_DIM, false);
            ty += 13;

            // Route / gate ahead
            if (scan.hasCliffHazard()) {
                g.drawString(this.font, "ПУТЬ +X: ⚠ СЕМАФОР через " + scan.getCliffDistanceAhead() + "м",
                        rx + 8, ty, pulseFast ? COL_ORANGE : COL_WARN, false);
            } else {
                g.drawString(this.font, "ПУТЬ +X: свободен", rx + 8, ty, COL_BRIGHT, false);
            }
            ty += 16;

            // Train fuel & speed bar
            int maxF = Math.max(1, scan.getWalkerMaxFuel());
            int curF = scan.getWalkerFuel();
            int fc = curF <= 35 ? COL_DANGER : COL_GOLD;
            g.drawString(this.font, "ТОПЛИВО: " + curF + "/" + maxF + "  ·  +" + scan.getDistanceTraveled() + "м",
                    rx + 8, ty, fc, false);
            ty += 11;
            int fBarW = rw - 16;
            g.fill(rx + 8, ty, rx + 8 + fBarW, ty + 5, 0xFF142214);
            g.fill(rx + 8, ty, rx + 8 + Mth.clamp(Math.round(fBarW * curF / (float) maxF), 0, fBarW), ty + 5, fc);
        }

        // Action buttons
        drawActionBtn(g, find("ping"), mouseX, mouseY, "📡 СКАН", 0xFF0B3418, COL_BORDER);
        drawActionBtn(g, find("winch"), mouseX, mouseY, "⛓ ЛЕБЁДКА", 0xFF0A2A34, COL_CYAN);
        drawActionBtn(g, find("doors"), mouseX, mouseY, ClientTrainState.isDoorsOpen() ? "ШЛЮЗ: ОТКР" : "ШЛЮЗ: ЗАКР",
                0xFF28200D, COL_GOLD);
        drawActionBtn(g, find("horn"), mouseX, mouseY, "📯 ГУДОК", 0xFF2E1E0C, COL_ORANGE);
        drawActionBtn(g, find("close"), mouseX, mouseY, "ВЫХОД", 0xFF20181A, 0xFF88949E);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawFilterBtn(GuiGraphics g, Zone z, int mx, int my, String label, boolean on, int accent) {
        boolean hov = z.hit(mx, my);
        g.fill(z.x, z.y, z.x + z.w, z.y + z.h, on ? (hov ? 0xFF12361C : 0xFF0A2212) : 0xFF101312);
        drawBorder(g, z.x, z.y, z.w, z.h, on ? accent : 0xFF2C3A30);
        g.drawCenteredString(this.font, label, z.x + z.w / 2, z.y + 4, on ? accent : 0xFF5D6B62);
    }

    private void drawActionBtn(GuiGraphics g, Zone z, int mx, int my, String label, int bg, int border) {
        boolean hov = z.hit(mx, my);
        g.fill(z.x, z.y, z.x + z.w, z.y + z.h, hov ? brighten(bg) : bg);
        drawBorder(g, z.x, z.y, z.w, z.h, hov ? 0xFFFFFFFF : border);
        g.drawCenteredString(this.font, label, z.x + z.w / 2, z.y + (z.h - 8) / 2, hov ? 0xFFFFFFFF : border);
    }

    private Zone find(String id) {
        for (Zone z : zones) {
            if (z.id.equals(id)) return z;
        }
        return zones.get(0);
    }

    private static int[] project(int cx, int cy, int maxR, int dx, int dz, float r, boolean clamp) {
        double nx = dx / (double) r;
        double nz = dz / (double) r;
        double len = Math.sqrt(nx * nx + nz * nz);
        if (len > 1.0D) {
            if (!clamp) return null;
            nx /= len;
            nz /= len;
        }
        return new int[]{cx + (int) Math.round(nx * (maxR - 1)), cy + (int) Math.round(nz * (maxR - 1))};
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int r, int col) {
        int x = r, y = 0, err = 1 - r;
        while (x >= y) {
            g.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, col);
            g.fill(cx + y, cy + x, cx + y + 1, cy + x + 1, col);
            g.fill(cx - y, cy + x, cx - y + 1, cy + x + 1, col);
            g.fill(cx - x, cy + y, cx - x + 1, cy + y + 1, col);
            g.fill(cx - x, cy - y, cx - x + 1, cy - y + 1, col);
            g.fill(cx - y, cy - x, cx - y + 1, cy - x + 1, col);
            g.fill(cx + y, cy - x, cx + y + 1, cy - x + 1, col);
            g.fill(cx + x, cy - y, cx + x + 1, cy - y + 1, col);
            y++;
            if (err < 0) err += 2 * y + 1;
            else { x--; err += 2 * (y - x + 1); }
        }
    }

    private static void drawLine(GuiGraphics g, int x0, int y0, int x1, int y1, int col) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx - dy, x = x0, y = y0;
        while (true) {
            g.fill(x, y, x + 1, y + 1, col);
            if (x == x1 && y == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x += sx; }
            if (e2 < dx) { err += dx; y += sy; }
        }
    }

    private static int brighten(int argb) {
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 26);
        int g = Math.min(255, ((argb >>> 8) & 0xFF) + 26);
        int b = Math.min(255, (argb & 0xFF) + 26);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Zone(String id, int x, int y, int w, int h, Runnable action) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }
}
