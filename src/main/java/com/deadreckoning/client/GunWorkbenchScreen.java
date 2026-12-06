package com.deadreckoning.client;

import com.deadreckoning.gun.FirearmItem;
import com.deadreckoning.gun.GunAttachment;
import com.deadreckoning.gun.GunType;
import com.deadreckoning.network.GunWorkbenchActionPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Sleek industrial 3-tab Gunsmithing Workbench GUI («ОРУЖЕЙНЫЙ ВЕРСТАК»):
 * <ul>
 *   <li>Tab 0 — <b>ОРУЖИЕ</b>: craft all 5 firearms</li>
 *   <li>Tab 1 — <b>ПАТРОНЫ</b>: craft 9мм, 12к картечь, 7.62мм, плазмоячейки</li>
 *   <li>Tab 2 — <b>ОБВЕСЫ</b>: craft 5 attachments AND install/remove them onto your held gun!</li>
 * </ul>
 */
public class GunWorkbenchScreen extends Screen {
    private static final int PANEL_W = 408;
    private static final int PANEL_H = 260;

    private int activeTab = 0;

    public GunWorkbenchScreen() {
        super(Component.literal("Оружейный верстак"));
    }

    @Override
    protected void init() {
        clearWidgets();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // 3 Tab buttons
        String[] tabNames = {"ОРУЖИЕ (5)", "ПАТРОНЫ (4)", "ОБВЕСЫ / ТЮНИНГ (5)"};
        int tabX = left + 12;
        int[] tabW = {112, 112, 152};
        for (int t = 0; t < 3; t++) {
            final int tabIdx = t;
            String label = (activeTab == t ? "▶ " : "") + tabNames[t];
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                this.activeTab = tabIdx;
                this.init();
            }).bounds(tabX, top + 30, tabW[t], 18).build());
            tabX += tabW[t] + 4;
        }

        // Dynamic action buttons per tab
        if (activeTab == 0) {
            GunType[] guns = GunType.values();
            for (int i = 0; i < guns.length; i++) {
                final int idx = i;
                int rowY = top + 58 + i * 33;
                addRenderableWidget(Button.builder(Component.literal("СОБРАТЬ"), b ->
                        ModNetwork.sendToServer(new GunWorkbenchActionPacket(GunWorkbenchActionPacket.Action.CRAFT_GUN, idx))
                ).bounds(left + PANEL_W - 86, rowY + 4, 74, 20).build());
            }
        } else if (activeTab == 1) {
            GunWorkbenchActionPacket.AmmoRecipe[] recipes = GunWorkbenchActionPacket.getAmmoRecipes();
            for (int i = 0; i < recipes.length; i++) {
                final int idx = i;
                int rowY = top + 62 + i * 39;
                addRenderableWidget(Button.builder(Component.literal("СКРАФТИТЬ"), b ->
                        ModNetwork.sendToServer(new GunWorkbenchActionPacket(GunWorkbenchActionPacket.Action.CRAFT_AMMO, idx))
                ).bounds(left + PANEL_W - 94, rowY + 6, 82, 22).build());
            }
        } else {
            GunAttachment[] atts = GunAttachment.values();
            for (int i = 0; i < atts.length; i++) {
                final int idx = i;
                int rowY = top + 82 + i * 29;
                addRenderableWidget(Button.builder(Component.literal("КРАФТ"), b ->
                        ModNetwork.sendToServer(new GunWorkbenchActionPacket(GunWorkbenchActionPacket.Action.CRAFT_ATTACHMENT, idx))
                ).bounds(left + PANEL_W - 144, rowY + 3, 56, 19).build());
                addRenderableWidget(Button.builder(Component.literal("СТАВ./СНЯТЬ"), b ->
                        ModNetwork.sendToServer(new GunWorkbenchActionPacket(GunWorkbenchActionPacket.Action.TOGGLE_ATTACHMENT, idx))
                ).bounds(left + PANEL_W - 84, rowY + 3, 72, 19).build());
            }
        }

        addRenderableWidget(Button.builder(Component.literal("ЗАКРЫТЬ"), b -> onClose())
                .bounds(left + PANEL_W - 86, top + PANEL_H - 25, 74, 18).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        renderBackground(gg);
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Industrial dark-steel chassis
        gg.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF212161B);
        gg.fill(left, top, left + PANEL_W, top + 24, 0xFF1F2730);
        gg.fill(left, top + 24, left + PANEL_W, top + 26, 0xFFFFAA33);
        gg.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF475464);

        gg.drawString(this.font, "⚒ ОРУЖЕЙНЫЙ ВЕРСТАК  DR-1047", left + 12, top + 8, 0xFFFFCC55, true);

        Player p = this.minecraft != null ? this.minecraft.player : null;
        int scrap = p != null ? GunWorkbenchActionPacket.countItem(p, ModItems.ABYSS_SCRAP.get()) : 0;
        int alloy = p != null ? GunWorkbenchActionPacket.countItem(p, ModItems.ABYSS_ALLOY.get()) : 0;
        int core = p != null ? GunWorkbenchActionPacket.countItem(p, ModItems.ABYSS_CORE.get()) : 0;
        int coal = p != null ? GunWorkbenchActionPacket.countItem(p, ModItems.COAL_BRIQUETTE.get()) : 0;

        String resLine = "Лом: " + scrap + "  |  Сплав: " + alloy + "  |  Ядра: " + core + "  |  Брикеты: " + coal;
        gg.drawString(this.font, resLine, left + PANEL_W - font.width(resLine) - 10, top + 8, 0xFFD0DCE8, false);

        if (activeTab == 0) {
            renderGunsTab(gg, left, top, scrap, alloy, core);
        } else if (activeTab == 1) {
            renderAmmoTab(gg, left, top, scrap, coal, core);
        } else {
            renderAttachmentsTab(gg, left, top, p, scrap, alloy, core);
        }

        // Bottom hint
        gg.drawString(this.font, "ПКМ — выстрел · [R] — перезарядка · Shift — точность · Все роли могут крафтить",
                left + 12, top + PANEL_H - 19, 0xFF8393A5, false);

        super.render(gg, mouseX, mouseY, partialTick);
    }

    private void renderGunsTab(GuiGraphics gg, int left, int top, int scrap, int alloy, int core) {
        GunType[] guns = GunType.values();
        for (int i = 0; i < guns.length; i++) {
            GunType g = guns[i];
            int y = top + 58 + i * 33;
            boolean ok = scrap >= g.getScrapCost() && alloy >= g.getAlloyCost() && core >= g.getCoreCost();
            gg.fill(left + 12, y, left + PANEL_W - 12, y + 29, 0xFF1A2028);
            gg.renderOutline(left + 12, y, PANEL_W - 24, 29, ok ? 0xFF3F6A4A : 0xFF333B46);
            gg.renderItem(new ItemStack(g.getGunItem()), left + 17, y + 6);

            gg.drawString(this.font, g.getTitleRu(), left + 40, y + 4, 0xFFF2F6FA, true);
            String dmg = g.getPellets() > 1
                    ? String.format(Locale.ROOT, "%.1f×%d", g.getDamagePerPellet(), g.getPellets())
                    : String.format(Locale.ROOT, "%.1f", g.getDamagePerPellet());
            gg.drawString(this.font, "Урон " + dmg + " · Маг. " + g.getMagSize() + " (" + g.getAmmoLabelRu() + ")",
                    left + 40, y + 16, 0xFF99AAB8, false);

            String cost = formatCost(g.getScrapCost(), "лом", g.getAlloyCost(), "спл", g.getCoreCost(), "яд");
            gg.drawString(this.font, cost, left + PANEL_W - 92 - font.width(cost), y + 10,
                    ok ? 0xFF66EE99 : 0xFFFF6E6E, false);
        }
    }

    private void renderAmmoTab(GuiGraphics gg, int left, int top, int scrap, int coal, int core) {
        GunWorkbenchActionPacket.AmmoRecipe[] recipes = GunWorkbenchActionPacket.getAmmoRecipes();
        for (int i = 0; i < recipes.length; i++) {
            GunWorkbenchActionPacket.AmmoRecipe r = recipes[i];
            int y = top + 62 + i * 39;
            boolean ok = scrap >= r.scrapCost && coal >= r.briquetteCost && core >= r.coreCost;
            gg.fill(left + 12, y, left + PANEL_W - 12, y + 34, 0xFF1A2028);
            gg.renderOutline(left + 12, y, PANEL_W - 24, 34, ok ? 0xFF6E6230 : 0xFF333B46);
            gg.renderItem(new ItemStack(r.resultItem), left + 18, y + 9);

            gg.drawString(this.font, r.titleRu, left + 42, y + 6, 0xFFFFDD66, true);
            gg.drawString(this.font, r.subtitleRu, left + 42, y + 19, 0xFF99AAB8, false);

            String cost = formatCost(r.scrapCost, "лом", r.briquetteCost, "брик", r.coreCost, "яд");
            gg.drawString(this.font, cost, left + PANEL_W - 102 - font.width(cost), y + 12,
                    ok ? 0xFF66EE99 : 0xFFFF6E6E, false);
        }
    }

    private void renderAttachmentsTab(GuiGraphics gg, int left, int top, Player p, int scrap, int alloy, int core) {
        ItemStack held = p != null ? p.getMainHandItem() : ItemStack.EMPTY;
        boolean hasGun = held.getItem() instanceof FirearmItem;

        // Held weapon banner
        gg.fill(left + 12, top + 53, left + PANEL_W - 12, top + 77, hasGun ? 0xFF152925 : 0xFF28191B);
        gg.renderOutline(left + 12, top + 53, PANEL_W - 24, 24, hasGun ? 0xFF44CC99 : 0xFF884444);
        if (hasGun) {
            FirearmItem f = (FirearmItem) held.getItem();
            gg.renderItem(held, left + 16, top + 57);
            String stats = String.format(Locale.ROOT, "В руке: %s  |  Урон %.1f%s  Маг %d  Разбр %.1f°",
                    f.getGunType().getTitleRu(),
                    f.getEffectiveDamage(held),
                    f.getGunType().getPellets() > 1 ? "×" + f.getGunType().getPellets() : "",
                    f.getEffectiveMagSize(held),
                    f.getEffectiveSpread(held));
            gg.drawString(this.font, stats, left + 38, top + 61, 0xFF9BFFDD, false);
        } else {
            gg.drawString(this.font, "⚠ Возьмите огнестрельное оружие в главную руку, чтобы ставить/снимать обвесы!",
                    left + 20, top + 61, 0xFFFFAAAA, false);
        }

        GunAttachment[] atts = GunAttachment.values();
        for (int i = 0; i < atts.length; i++) {
            GunAttachment a = atts[i];
            int y = top + 82 + i * 29;
            boolean installed = hasGun && FirearmItem.hasAttachment(held, a);
            int owned = p != null ? GunWorkbenchActionPacket.countItem(p, a.getItem()) : 0;
            gg.fill(left + 12, y, left + PANEL_W - 12, y + 25, installed ? 0xFF172C22 : 0xFF1A2028);
            gg.renderOutline(left + 12, y, PANEL_W - 24, 25, installed ? a.getRgb() : 0xFF333B46);
            gg.renderItem(new ItemStack(a.getItem()), left + 16, y + 4);

            String tag = installed ? " [УСТ.]" : (owned > 0 ? " (×" + owned + ")" : "");
            gg.drawString(this.font, a.getTitleRu() + tag, left + 37, y + 3, installed ? 0xFF66FFAA : 0xFFE8EFF6, true);
            String cost = formatCost(a.getScrapCost(), "лом", a.getAlloyCost(), "спл", a.getCoreCost(), "яд");
            gg.drawString(this.font, a.getEffectRu() + "  ·  " + cost, left + 37, y + 14, 0xFF9AA8B8, false);
        }
    }

    private static String formatCost(int c1, String l1, int c2, String l2, int c3, String l3) {
        StringBuilder sb = new StringBuilder();
        if (c1 > 0) sb.append(c1).append(" ").append(l1);
        if (c2 > 0) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(c2).append(" ").append(l2);
        }
        if (c3 > 0) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(c3).append(" ").append(l3);
        }
        return sb.toString();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
