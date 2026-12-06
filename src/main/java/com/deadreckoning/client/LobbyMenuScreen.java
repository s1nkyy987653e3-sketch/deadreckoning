package com.deadreckoning.client;

import com.deadreckoning.network.LobbyActionPacket;
import com.deadreckoning.network.LobbyActionPacket.Action;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.role.PlayerRole;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Full atmospheric dark-deepslate Survival Lobby & Settings GUI.
 * Opens via keybind [K], right-clicking the Lobby Tablet item, or clicking the wall MENU panel.
 * Allows selecting roles, tweaking all match settings, and starting the expedition with ZERO commands!
 */
public class LobbyMenuScreen extends Screen {
    private static final String[] SPEED_NAMES = {"SLOW", "NORMAL", "FAST", "INSANE"};
    private static final String[] SPEED_SUBS = {"0.35 м/с", "0.65 м/с", "1.10 м/с", "1.75 м/с"};

    private final List<ClickableZone> zones = new ArrayList<>();
    private int panelX;
    private int panelY;
    private final int panelW = 376;
    private final int panelH = 262;

    public LobbyMenuScreen() {
        super(Component.literal("Dead Reckoning — Лобби"));
    }

    @Override
    protected void init() {
        super.init();
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        rebuildZones();
    }

    private void rebuildZones() {
        zones.clear();

        // Big crimson START button (top center)
        zones.add(new ClickableZone("start", panelX + 84, panelY + 28, 200, 28, () -> {
            send(Action.START_GAME, 0);
            this.onClose();
        }));

        // 4 WALL SPEED buttons
        int spW = 80;
        int spGap = 8;
        int spStart = panelX + (panelW - (spW * 4 + spGap * 3)) / 2;
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            zones.add(new ClickableZone("speed_" + i, spStart + i * (spW + spGap), panelY + 72, spW, 28,
                    () -> send(Action.SET_WALL_SPEED, idx)));
        }

        // 5 SETTINGS toggle tiles
        int stW = 64;
        int stGap = 6;
        int stStart = panelX + (panelW - (stW * 5 + stGap * 4)) / 2;
        zones.add(new ClickableZone("pvp", stStart, panelY + 118, stW, 28, () -> send(Action.TOGGLE_PVP, 0)));
        zones.add(new ClickableZone("switches", stStart + (stW + stGap), panelY + 118, stW, 28, () -> send(Action.TOGGLE_SWITCHES, 0)));
        zones.add(new ClickableZone("traps", stStart + (stW + stGap) * 2, panelY + 118, stW, 28, () -> send(Action.TOGGLE_TRAPS, 0)));
        zones.add(new ClickableZone("rain", stStart + (stW + stGap) * 3, panelY + 118, stW, 28, () -> send(Action.TOGGLE_RAIN, 0)));
        zones.add(new ClickableZone("fuel", stStart + (stW + stGap) * 4, panelY + 118, stW, 28, () -> send(Action.CYCLE_FUEL, 0)));

        // Role selection buttons
        zones.add(new ClickableZone("role_disp", panelX + 14, panelY + 164, 140, 26, () -> send(Action.PICK_DISPATCHER, 0)));
        zones.add(new ClickableZone("role_diver", panelX + 162, panelY + 164, 140, 26, () -> send(Action.PICK_DIVER, 0)));
        zones.add(new ClickableZone("role_clear", panelX + 310, panelY + 164, 52, 26, () -> send(Action.CLEAR_ROLE, 0)));

        // Bottom utility buttons (cleanly below status caption — zero overlap!)
        zones.add(new ClickableZone("return_lobby", panelX + 14, panelY + 232, 134, 20, () -> {
            send(Action.RETURN_TO_LOBBY, 0);
            this.onClose();
        }));
        zones.add(new ClickableZone("briefing", panelX + 154, panelY + 232, 108, 20, () -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new IntroCutsceneScreen());
            }
        }));
        zones.add(new ClickableZone("close", panelX + panelW - 108, panelY + 232, 94, 20, this::onClose));
    }

    private void send(Action action, int value) {
        ModNetwork.sendToServer(new LobbyActionPacket(action, value));
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.55F, 1.05F);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (ClickableZone z : zones) {
                if (z.contains(mouseX, mouseY)) {
                    z.onClick().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);

        long now = System.currentTimeMillis();
        float pulse = 0.84F + 0.16F * (float) Math.sin(now * 0.005D);

        // Dark deepslate cathedral frame (Photo #3 aesthetic!)
        g.fill(panelX - 3, panelY - 3, panelX + panelW + 3, panelY + panelH + 3, 0xFF0A080A);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF0151216);
        drawBorder(g, panelX, panelY, panelW, panelH, 0xFF5A2224);
        drawBorder(g, panelX + 2, panelY + 2, panelW - 4, panelH - 4, 0xFF282228);

        // Subtle vertical scanlines / brickwork accents
        for (int sy = panelY + 4; sy < panelY + panelH - 4; sy += 16) {
            g.fill(panelX + 4, sy, panelX + panelW - 4, sy + 1, 0x16FFFFFF);
        }

        // Header title
        g.drawCenteredString(this.font, "DEAD RECKONING  ::  ABYSSAL RAIL", panelX + panelW / 2, panelY + 10, 0xFFE6D5C8);

        // ── START Button ──
        ClickableZone startZ = find("start");
        boolean startHov = startZ.contains(mouseX, mouseY);
        int startBorder = packRgb(Math.round((startHov ? 255 : 220) * pulse), startHov ? 78 : 42, 34);
        int startBg = startHov ? 0xFF4D100E : 0xFF2B0A0A;
        g.fill(startZ.x, startZ.y, startZ.x + startZ.w, startZ.y + startZ.h, startBg);
        drawBorder(g, startZ.x, startZ.y, startZ.w, startZ.h, startBorder);
        String startLabel = ClientLobbyState.isGameStarted() ? "▶ ПЕРЕЗАПУСТИТЬ ПОЕЗД" : "▶ START  —  НАЧАТЬ ЭКСПЕДИЦИЮ";
        g.drawCenteredString(this.font, startLabel, startZ.x + startZ.w / 2, startZ.y + 10,
                startHov ? 0xFFFFE4CC : 0xFFFF5E4D);

        // ── WALL SPEED section ──
        g.drawCenteredString(this.font, "WALL SPEED  (СКОРОСТЬ СТЕНЫ ПУСТОТЫ)", panelX + panelW / 2, panelY + 61, 0xFFD9C7B0);
        for (int i = 0; i < 4; i++) {
            ClickableZone z = find("speed_" + i);
            boolean active = ClientLobbyState.getWallSpeedPreset() == i;
            boolean hov = z.contains(mouseX, mouseY);
            int bg = active ? 0xFF48100C : (hov ? 0xFF262228 : 0xFF1A191F);
            int br = active ? 0xFFFF462A : (hov ? 0xFF887066 : 0xFF3E3B46);
            g.fill(z.x, z.y, z.x + z.w, z.y + z.h, bg);
            drawBorder(g, z.x, z.y, z.w, z.h, br);
            g.drawCenteredString(this.font, SPEED_NAMES[i], z.x + z.w / 2, z.y + 5,
                    active ? 0xFFFFB866 : 0xFFD0C8C0);
            g.drawCenteredString(this.font, SPEED_SUBS[i], z.x + z.w / 2, z.y + 16,
                    active ? 0xFFFFE0B0 : 0xFF888590);
        }

        // ── SETTINGS section ──
        g.drawCenteredString(this.font, "SETTINGS  (НАСТРОЙКИ МАТЧА)", panelX + panelW / 2, panelY + 107, 0xFFD9C7B0);
        drawToggle(g, find("pvp"), mouseX, mouseY, "PVP", ClientLobbyState.isPvpEnabled());
        drawToggle(g, find("switches"), mouseX, mouseY, "SWITCHES", ClientLobbyState.isSwitchesEnabled());
        drawToggle(g, find("traps"), mouseX, mouseY, "TRAPS", ClientLobbyState.isTrapsEnabled());
        drawToggle(g, find("rain"), mouseX, mouseY, "ДОЖДЬ", ClientLobbyState.isRainEnabled());

        ClickableZone fuelZ = find("fuel");
        boolean fuelHov = fuelZ.contains(mouseX, mouseY);
        g.fill(fuelZ.x, fuelZ.y, fuelZ.x + fuelZ.w, fuelZ.y + fuelZ.h, fuelHov ? 0xFF2E2614 : 0xFF1E1A12);
        drawBorder(g, fuelZ.x, fuelZ.y, fuelZ.w, fuelZ.h, 0xFFD4A028);
        g.drawCenteredString(this.font, "ТОПЛИВО", fuelZ.x + fuelZ.w / 2, fuelZ.y + 5, 0xFFD9C7B0);
        g.drawCenteredString(this.font, String.valueOf(ClientLobbyState.getStartFuel()),
                fuelZ.x + fuelZ.w / 2, fuelZ.y + 16, 0xFFFFD84C);

        // ── ROLES section ──
        g.drawCenteredString(this.font, "ВЫБОР РОЛИ", panelX + panelW / 2, panelY + 153, 0xFFD9C7B0);

        drawRoleBtn(g, find("role_disp"), mouseX, mouseY, "ДИСПЕТЧЕР", "Кабина + сонар + рычаги", 0xFF33FF77, 0xFF0A2414);
        drawRoleBtn(g, find("role_diver"), mouseX, mouseY, "НЫРЯЛЬЩИК", "Вылазки + трос + лут", 0xFF42DCFF, 0xFF08202A);

        ClickableZone clrZ = find("role_clear");
        boolean clrHov = clrZ.contains(mouseX, mouseY);
        g.fill(clrZ.x, clrZ.y, clrZ.x + clrZ.w, clrZ.y + clrZ.h, clrHov ? 0xFF32282B : 0xFF1F1C20);
        drawBorder(g, clrZ.x, clrZ.y, clrZ.w, clrZ.h, clrHov ? 0xFFAA8888 : 0xFF48444C);
        g.drawCenteredString(this.font, "СБРОС", clrZ.x + clrZ.w / 2, clrZ.y + 9, 0xFFCCCCCC);

        // Compact live roster bar
        g.fill(panelX + 14, panelY + 194, panelX + panelW - 14, panelY + 212, 0xFF0E0D11);
        drawBorder(g, panelX + 14, panelY + 194, panelW - 28, 18, 0xFF322E38);
        String roster = buildRosterLine();
        g.drawString(this.font, roster, panelX + 20, panelY + 199, 0xFFD6DCE2, false);

        // Status caption on its own dedicated row above buttons (no overlapping text!)
        g.drawCenteredString(this.font, "Стена Пустоты ждёт первого хода поезда", panelX + panelW / 2, panelY + 218, 0xFF9E948E);

        // ── Bottom utility buttons ──
        ClickableZone retZ = find("return_lobby");
        boolean retHov = retZ.contains(mouseX, mouseY);
        g.fill(retZ.x, retZ.y, retZ.x + retZ.w, retZ.y + retZ.h, retHov ? 0xFF362228 : 0xFF20181C);
        drawBorder(g, retZ.x, retZ.y, retZ.w, retZ.h, retHov ? 0xFFCC5555 : 0xFF55383E);
        g.drawCenteredString(this.font, "↩ Всех в лобби", retZ.x + retZ.w / 2, retZ.y + 6, 0xFFE8C8C8);

        ClickableZone brZ = find("briefing");
        boolean brHov = brZ.contains(mouseX, mouseY);
        g.fill(brZ.x, brZ.y, brZ.x + brZ.w, brZ.y + brZ.h, brHov ? 0xFF1A3A28 : 0xFF10241A);
        drawBorder(g, brZ.x, brZ.y, brZ.w, brZ.h, brHov ? 0xFF55FF99 : 0xFF2B6B44);
        g.drawCenteredString(this.font, "▶ Брифинг", brZ.x + brZ.w / 2, brZ.y + 6, 0xFF9EFFC8);

        ClickableZone closeZ = find("close");
        boolean closeHov = closeZ.contains(mouseX, mouseY);
        g.fill(closeZ.x, closeZ.y, closeZ.x + closeZ.w, closeZ.y + closeZ.h, closeHov ? 0xFF2A2E35 : 0xFF1A1D22);
        drawBorder(g, closeZ.x, closeZ.y, closeZ.w, closeZ.h, closeHov ? 0xFFAAAAAA : 0xFF484E58);
        g.drawCenteredString(this.font, "Закрыть [ESC]", closeZ.x + closeZ.w / 2, closeZ.y + 6, 0xFFD8DEE6);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawToggle(GuiGraphics g, ClickableZone z, int mx, int my, String title, boolean on) {
        boolean hov = z.contains(mx, my);
        int bg = on ? (hov ? 0xFF13361F : 0xFF0C2415) : (hov ? 0xFF2F1A1C : 0xFF1C1416);
        int br = on ? 0xFF34E86E : 0xFF6B363A;
        g.fill(z.x, z.y, z.x + z.w, z.y + z.h, bg);
        drawBorder(g, z.x, z.y, z.w, z.h, br);
        g.drawCenteredString(this.font, title, z.x + z.w / 2, z.y + 5, 0xFFD9C7B0);
        g.drawCenteredString(this.font, on ? "ON" : "OFF", z.x + z.w / 2, z.y + 16, on ? 0xFF55FF88 : 0xFFFF6666);
    }

    private void drawRoleBtn(GuiGraphics g, ClickableZone z, int mx, int my,
                             String title, String sub, int accent, int baseBg) {
        boolean hov = z.contains(mx, my);
        g.fill(z.x, z.y, z.x + z.w, z.y + z.h, hov ? brighten(baseBg) : baseBg);
        drawBorder(g, z.x, z.y, z.w, z.h, hov ? 0xFFFFFFFF : accent);
        g.drawCenteredString(this.font, title, z.x + z.w / 2, z.y + 4, accent);
        g.drawCenteredString(this.font, sub, z.x + z.w / 2, z.y + 15, 0xFFD0D8DE);
    }

    private String buildRosterLine() {
        List<SyncLobbyStatePacket.PlayerEntry> list = ClientLobbyState.getPlayers();
        if (list.isEmpty()) {
            return "Игроки: синхронизация...";
        }
        StringBuilder sb = new StringBuilder("Игроки: ");
        for (int i = 0; i < list.size(); i++) {
            SyncLobbyStatePacket.PlayerEntry e = list.get(i);
            if (i > 0) sb.append("  |  ");
            String tag = switch (e.selectedRole()) {
                case DISPATCHER -> "[ДИСП]";
                case DIVER -> "[НЫРЯЛ]";
                case NONE -> "[АВТО]";
            };
            sb.append(e.name()).append(" ").append(tag);
        }
        String out = sb.toString();
        return out.length() > 54 ? out.substring(0, 53) + "…" : out;
    }

    private ClickableZone find(String id) {
        for (ClickableZone z : zones) {
            if (z.id.equals(id)) return z;
        }
        return zones.get(0);
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private static int packRgb(int r, int g, int b) {
        return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static int brighten(int argb) {
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 22);
        int g = Math.min(255, ((argb >>> 8) & 0xFF) + 22);
        int b = Math.min(255, (argb & 0xFF) + 22);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record ClickableZone(String id, int x, int y, int w, int h, Runnable onClick) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }
}
