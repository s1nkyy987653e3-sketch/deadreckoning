package com.deadreckoning.client;

import com.deadreckoning.network.LobbyActionPacket;
import com.deadreckoning.network.LobbyActionPacket.Action;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.world.GameStateSavedData;
import com.deadreckoning.world.PendingExpeditionConfig;
import com.deadreckoning.world.StarterKitPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Overhauled v2.5 sleek 2-tab Lobby Control Menu ([K] / Lobby Tablet):
 * <ul>
 *   <li><b>Tab 0 — ОСНОВНЫЕ:</b> Launch/Restart, Return to Lobby, Role Picker, Crew Roster,
 *       5 Wall Speed Presets, Infinite vs Finite Map Mode (<b>ПКМ +500 м / ЛКМ −500 м</b>, 1000..10000 м).</li>
 *   <li><b>Tab 1 — НАСТРОЙКИ И НАБОРЫ:</b> Start Fuel (±50), Mob Strength (50%..160%),
 *       Loot Mult (0.75×..2.5×), Anomalies, PvP, Semaphores, Traps, Rain, Dungeons, Dispatcher Radiation,
 *       and separate <b>Starter Kit Preset selectors</b> for Dispatcher & Diver!</li>
 * </ul>
 */
public class LobbyMenuScreen extends Screen {
    private static final int PANEL_W = 430;
    private static final int PANEL_H = 276;

    private record Zone(int x, int y, int w, int h, Runnable leftClick, Runnable rightClick) {}

    private final List<Zone> zones = new ArrayList<>();
    private int activeTab = 0;

    public LobbyMenuScreen() {
        super(Component.literal("Лобби экспедиции DR-1047"));
    }

    @Override
    protected void init() {
        ModNetwork.sendToServer(new LobbyActionPacket(Action.REQUEST_SYNC, 0));
    }

    private void send(Action action, int value) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15F));
        ModNetwork.sendToServer(new LobbyActionPacket(action, value));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        zones.clear();
        renderBackground(g);

        int lx = (this.width - PANEL_W) / 2;
        int ty = (this.height - PANEL_H) / 2;

        // Industrial chassis
        g.fill(lx, ty, lx + PANEL_W, ty + PANEL_H, 0xF210141A);
        g.fill(lx, ty, lx + PANEL_W, ty + 24, 0xFF1A222C);
        g.fill(lx, ty + 24, lx + PANEL_W, ty + 26, 0xFFFFAA33);
        g.renderOutline(lx, ty, PANEL_W, PANEL_H, 0xFF425062);

        String title = ClientLobbyState.isVictoryReached()
                ? "★ ПОБЕДА! ЭВАКУАЦИЯ ЗАВЕРШЕНА — DR-1047"
                : (ClientLobbyState.isGameStarted() ? "🚂 РЕЙС АКТИВЕН  //  ПУЛЬТ ЛОББИ DR-1047" : "🚂 ДЕПО  //  ПУЛЬТ ЛОББИ DR-1047");
        g.drawString(this.font, title, lx + 12, ty + 8,
                ClientLobbyState.isVictoryReached() ? 0xFF66FFAA : 0xFFFFCC55, true);

        // Close button
        drawBtn(g, mx, my, lx + PANEL_W - 26, ty + 4, 20, 16, "✕", 0xFF2C1B1E, 0xFFAA4444, 0xFFFFBBBB,
                this::onClose, this::onClose);

        // Top Tabs
        drawBtn(g, mx, my, lx + 12, ty + 31, 198, 19,
                (activeTab == 0 ? "▶ " : "") + "1. ОСНОВНЫЕ И КАРТА",
                activeTab == 0 ? 0xFF282012 : 0xFF171D26,
                activeTab == 0 ? 0xFFFFAA33 : 0xFF3A4656,
                activeTab == 0 ? 0xFFFFDD88 : 0xFFB0BECB,
                () -> activeTab = 0, () -> activeTab = 0);
        drawBtn(g, mx, my, lx + 216, ty + 31, 202, 19,
                (activeTab == 1 ? "▶ " : "") + "2. БАЛАНС И СТАРТОВЫЕ НАБОРЫ",
                activeTab == 1 ? 0xFF142724 : 0xFF171D26,
                activeTab == 1 ? 0xFF4CEEFF : 0xFF3A4656,
                activeTab == 1 ? 0xFFA6F7FF : 0xFFB0BECB,
                () -> activeTab = 1, () -> activeTab = 1);

        if (activeTab == 0) {
            renderMainTab(g, mx, my, lx, ty);
        } else {
            renderBalanceTab(g, mx, my, lx, ty);
        }

        // Bottom Launch / Return bar
        int by = ty + PANEL_H - 30;
        String startText = ClientLobbyState.isGameStarted() ? "↻ НОВЫЙ РЕЙС (СБРОС КАРТЫ)" : "▶ ЗАПУСТИТЬ ЭКСПЕДИЦИЮ";
        drawBtn(g, mx, my, lx + 12, by, 218, 22, startText,
                0xFF1B331E, 0xFF55E088, 0xFFBBFFCC,
                () -> { send(Action.START_GAME, 0); onClose(); },
                () -> { send(Action.START_GAME, 0); onClose(); });
        drawBtn(g, mx, my, lx + 236, by, 120, 22, "◂ ВЕРНУТЬ В ЛОББИ",
                0xFF2A2116, 0xFFFFAA33, 0xFFFFDF99,
                () -> { send(Action.RETURN_TO_LOBBY, 0); onClose(); },
                () -> { send(Action.RETURN_TO_LOBBY, 0); onClose(); });
        drawBtn(g, mx, my, lx + 362, by, 56, 22, "ЗАКР.",
                0xFF1C222B, 0xFF4A586A, 0xFFD0DCE8,
                this::onClose, this::onClose);

        super.render(g, mx, my, partialTick);
    }

    private void renderMainTab(GuiGraphics g, int mx, int my, int lx, int ty) {
        int y = ty + 58;

        // 1. MAP LENGTH / MODE (Infinite vs Finite 1000..10000m, RMB +500 / LMB -500!)
        g.drawString(this.font, "РЕЖИМ КАРТЫ И ФИНИШ  (по кнопке длины: ПКМ +500м | ЛКМ −500м)", lx + 12, y, 0xFF9FB0C4, false);
        y += 11;
        boolean inf = ClientLobbyState.isInfiniteMode();
        drawBtn(g, mx, my, lx + 12, y, 166, 22,
                inf ? "● РЕЖИМ: БЕСКОНЕЧНЫЙ" : "● РЕЖИМ: ДО ФИНИША",
                inf ? 0xFF162434 : 0xFF2B2212,
                inf ? 0xFF46D4FF : 0xFFFFAA33,
                inf ? 0xFF9CEEFF : 0xFFFFE088,
                () -> send(Action.TOGGLE_INFINITE_MAP, 0),
                () -> send(Action.TOGGLE_INFINITE_MAP, 0));

        String distLabel = inf
                ? "ФИНИШ: " + ClientLobbyState.getTargetDistanceMeters() + " м (выкл)"
                : "★ ФИНИШ: " + ClientLobbyState.getTargetDistanceMeters() + " м  [ЛКМ − | ПКМ +]";
        drawBtn(g, mx, my, lx + 184, y, 234, 22, distLabel,
                inf ? 0xFF171C23 : 0xFF281F10,
                inf ? 0xFF3E4A59 : 0xFFFFCC44,
                inf ? 0xFF8D9BAE : 0xFFFFEE99,
                () -> send(Action.STEP_TARGET_DISTANCE, -1), // ЛКМ -500м
                () -> send(Action.STEP_TARGET_DISTANCE, 1)); // ПКМ +500м

        y += 30;
        // 2. WALL SPEED (5 smooth presets!)
        g.drawString(this.font, "СКОРОСТЬ СТЕНЫ ПУСТОТЫ (внутри данжей стена стоит на паузе 0%!)", lx + 12, y, 0xFF9FB0C4, false);
        y += 11;
        int curSpd = ClientLobbyState.getWallSpeedPreset();
        int sw = 78;
        for (int i = 0; i < GameStateSavedData.WALL_SPEED_PRESETS.length; i++) {
            final int idx = i;
            boolean sel = (i == curSpd);
            String txt = String.format(Locale.ROOT, "%s %.2f", GameStateSavedData.WALL_SPEED_LABELS[i], GameStateSavedData.WALL_SPEED_PRESETS[i]);
            drawBtn(g, mx, my, lx + 12 + i * (sw + 4), y, sw, 21, txt,
                    sel ? 0xFF36191B : 0xFF171D26,
                    sel ? 0xFFFF5544 : 0xFF3A4656,
                    sel ? 0xFFFFBBBB : 0xFFB8C4D0,
                    () -> send(Action.SET_WALL_SPEED, idx),
                    () -> send(Action.SET_WALL_SPEED, idx));
        }

        y += 30;
        // 3. ROLE PICKER + CREW ROSTER
        g.drawString(this.font, "ВЫБОР РОЛИ (все роли теперь могут крафтить и пользоваться верстаками!)", lx + 12, y, 0xFF9FB0C4, false);
        y += 11;
        String myName = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getScoreboardName() : "";
        PlayerRole myRole = ClientLobbyState.getRoleOf(myName);

        drawBtn(g, mx, my, lx + 12, y, 148, 22,
                (myRole == PlayerRole.DISPATCHER ? "● " : "") + "ДИСПЕТЧЕР (Кабина)",
                myRole == PlayerRole.DISPATCHER ? 0xFF143020 : 0xFF171D26,
                myRole == PlayerRole.DISPATCHER ? 0xFF55E088 : 0xFF3A4656,
                0xFFAAFFCC,
                () -> send(Action.PICK_DISPATCHER, 0), () -> send(Action.PICK_DISPATCHER, 0));
        drawBtn(g, mx, my, lx + 166, y, 148, 22,
                (myRole == PlayerRole.DIVER ? "● " : "") + "НЫРЯЛЬЩИК (Вылазки)",
                myRole == PlayerRole.DIVER ? 0xFF122836 : 0xFF171D26,
                myRole == PlayerRole.DIVER ? 0xFF46D4FF : 0xFF3A4656,
                0xFFA6F3FF,
                () -> send(Action.PICK_DIVER, 0), () -> send(Action.PICK_DIVER, 0));
        drawBtn(g, mx, my, lx + 320, y, 98, 22, "СБРОС РОЛИ",
                0xFF1E222A, 0xFF4B5564, 0xFFC0CAD5,
                () -> send(Action.CLEAR_ROLE, 0), () -> send(Action.CLEAR_ROLE, 0));

        y += 28;
        // Player Roster Box
        g.fill(lx + 12, y, lx + PANEL_W - 12, ty + PANEL_H - 36, 0xFF141A22);
        g.renderOutline(lx + 12, y, PANEL_W - 24, (ty + PANEL_H - 36) - y, 0xFF2F3B4A);
        g.drawString(this.font, "ЭКИПАЖ НА СЕРВЕРЕ:", lx + 20, y + 5, 0xFF8CA0B5, false);

        List<SyncLobbyStatePacket.PlayerEntry> list = ClientLobbyState.getPlayers();
        int ry = y + 17;
        for (int i = 0; i < Math.min(4, list.size()); i++) {
            SyncLobbyStatePacket.PlayerEntry e = list.get(i);
            String rLabel = switch (e.role()) {
                case DISPATCHER -> "ДИСПЕТЧЕР";
                case DIVER -> "НЫРЯЛЬЩИК";
                default -> "не выбрана (авто)";
            };
            int rCol = switch (e.role()) {
                case DISPATCHER -> 0xFF55E088;
                case DIVER -> 0xFF46D4FF;
                default -> 0xFF8C9AA8;
            };
            g.drawString(this.font, "• " + e.name(), lx + 22, ry, 0xFFE6EDF5, false);
            g.drawString(this.font, rLabel, lx + 220, ry, rCol, true);
            ry += 12;
        }
    }

    private void renderBalanceTab(GuiGraphics g, int mx, int my, int lx, int ty) {
        int y = ty + 56;
        int colW = 199;
        int rx = lx + 12 + colW + 8;

        g.drawString(this.font, "ГИБКИЕ НАСТРОЙКИ БАЛАНСА  (ПКМ + | ЛКМ −)", lx + 12, y, 0xFF9FB0C4, false);
        y += 11;

        drawRow(g, mx, my, lx + 12, y, colW, 19, "Стартовое топливо", ClientLobbyState.getStartFuel() + " / 500", 0xFFFFCC44,
                () -> send(Action.STEP_FUEL, -1), () -> send(Action.STEP_FUEL, 1));
        drawRow(g, mx, my, rx, y, colW, 19, "Сила мобов", GameStateSavedData.MOB_STAT_LABELS[ClientLobbyState.getMobStatPreset()], 0xFFFF7766,
                () -> send(Action.STEP_MOB_STAT, -1), () -> send(Action.STEP_MOB_STAT, 1));
        y += 22;

        drawRow(g, mx, my, lx + 12, y, colW, 19, "Множитель лута", GameStateSavedData.LOOT_MULT_LABELS[ClientLobbyState.getLootMultPreset()], 0xFF55E088,
                () -> send(Action.STEP_LOOT_MULT, -1), () -> send(Action.STEP_LOOT_MULT, 1));
        String anomLabel = PendingExpeditionConfig.AnomalyPreset.byIndex(ClientLobbyState.getAnomalyPreset()).getLabelRu();
        drawRow(g, mx, my, rx, y, colW, 19, "Аномалии каньона", anomLabel, 0xFF46D4FF,
                () -> send(Action.CYCLE_ANOMALY, -1), () -> send(Action.CYCLE_ANOMALY, 1));
        y += 22;

        drawRow(g, mx, my, lx + 12, y, colW, 19, "Подземные данжи", ClientLobbyState.isDungeonsEnabled() ? "ВКЛ" : "ВЫКЛ",
                ClientLobbyState.isDungeonsEnabled() ? 0xFFD06BFF : 0xFF7B8998,
                () -> send(Action.TOGGLE_DUNGEONS, 0), () -> send(Action.TOGGLE_DUNGEONS, 0));
        drawRow(g, mx, my, rx, y, colW, 19, "Радиация Диспетчера", ClientLobbyState.isRadiationEnabled() ? "ВКЛ" : "ВЫКЛ",
                ClientLobbyState.isRadiationEnabled() ? 0xFFFFCC44 : 0xFF55E088,
                () -> send(Action.TOGGLE_RADIATION, 0), () -> send(Action.TOGGLE_RADIATION, 0));
        y += 22;

        drawRow(g, mx, my, lx + 12, y, colW, 19, "Семафоры / ворота", ClientLobbyState.isSwitchesEnabled() ? "ВКЛ" : "ВЫКЛ",
                ClientLobbyState.isSwitchesEnabled() ? 0xFF55E088 : 0xFF7B8998,
                () -> send(Action.TOGGLE_SWITCHES, 0), () -> send(Action.TOGGLE_SWITCHES, 0));
        drawRow(g, mx, my, rx, y, colW, 19, "Ловушки / спавнеры", ClientLobbyState.isTrapsEnabled() ? "ВКЛ" : "ВЫКЛ",
                ClientLobbyState.isTrapsEnabled() ? 0xFFFF8844 : 0xFF7B8998,
                () -> send(Action.TOGGLE_TRAPS, 0), () -> send(Action.TOGGLE_TRAPS, 0));
        y += 22;

        drawRow(g, mx, my, lx + 12, y, colW, 19, "Атмосферный дождь", ClientLobbyState.isRainEnabled() ? "ВКЛ" : "ВЫКЛ",
                ClientLobbyState.isRainEnabled() ? 0xFF46D4FF : 0xFF7B8998,
                () -> send(Action.TOGGLE_RAIN, 0), () -> send(Action.TOGGLE_RAIN, 0));
        drawRow(g, mx, my, rx, y, colW, 19, "PVP между своими", ClientLobbyState.isPvpEnabled() ? "ВКЛ" : "ВЫКЛ",
                ClientLobbyState.isPvpEnabled() ? 0xFFFF5544 : 0xFF7B8998,
                () -> send(Action.TOGGLE_PVP, 0), () -> send(Action.TOGGLE_PVP, 0));

        y += 25;
        // STARTER KITS PER ROLE
        g.drawString(this.font, "СТАРТОВЫЕ НАБОРЫ РЕСУРСОВ И ОРУЖИЯ  (ЛКМ / ПКМ — сменить)", lx + 12, y, 0xFFFFCC55, false);
        y += 11;

        StarterKitPreset dk = ClientLobbyState.getDispatcherKit();
        drawKitCard(g, mx, my, lx + 12, y, PANEL_W - 24, 24, "ДИСПЕТЧЕР:", dk,
                () -> send(Action.STEP_DISPATCHER_KIT, -1), () -> send(Action.STEP_DISPATCHER_KIT, 1));
        y += 27;

        StarterKitPreset vk = ClientLobbyState.getDiverKit();
        drawKitCard(g, mx, my, lx + 12, y, PANEL_W - 24, 24, "НЫРЯЛЬЩИК:", vk,
                () -> send(Action.STEP_DIVER_KIT, -1), () -> send(Action.STEP_DIVER_KIT, 1));
    }

    private void drawKitCard(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                             String rolePrefix, StarterKitPreset kit, Runnable left, Runnable right) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF202A36 : 0xFF161C24);
        g.renderOutline(x, y, w, h, hov ? kit.getAccentColor() : 0xFF3A4656);
        g.fill(x + 1, y + 1, x + 4, y + h - 1, kit.getAccentColor());
        g.drawString(this.font, rolePrefix + " ", x + 10, y + 3, 0xFFB0BECB, false);
        g.drawString(this.font, kit.getTitleRu(), x + 82, y + 3, kit.getAccentColor(), true);
        g.drawString(this.font, kit.getSummaryRu(), x + 10, y + 13, 0xFF8FA0B2, false);
        String hint = "◀ ЛКМ / ПКМ ▶";
        g.drawString(this.font, hint, x + w - font.width(hint) - 8, y + 3, 0xFF6B7B8C, false);
        zones.add(new Zone(x, y, w, h, left, right));
    }

    private void drawRow(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                         String label, String val, int valCol, Runnable left, Runnable right) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF202936 : 0xFF161C24);
        g.renderOutline(x, y, w, h, hov ? 0xFF62768D : 0xFF333F4F);
        g.drawString(this.font, label, x + 7, y + 6, 0xFFC8D4E0, false);
        g.drawString(this.font, val, x + w - font.width(val) - 7, y + 6, valCol, true);
        zones.add(new Zone(x, y, w, h, left, right));
    }

    private void drawBtn(GuiGraphics g, int mx, int my, int x, int y, int w, int h,
                         String label, int bg, int border, int textCol, Runnable left, Runnable right) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, hov ? bg + 0x00121212 : bg);
        g.renderOutline(x, y, w, h, hov ? textCol : border);
        g.drawCenteredString(this.font, label, x + w / 2, y + (h - 8) / 2, hov ? 0xFFFFFFFF : textCol);
        zones.add(new Zone(x, y, w, h, left, right));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 || button == 1) {
            for (Zone z : zones) {
                if (mouseX >= z.x && mouseX <= z.x + z.w && mouseY >= z.y && mouseY <= z.y + z.h) {
                    if (button == 1) z.rightClick.run();
                    else z.leftClick.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
