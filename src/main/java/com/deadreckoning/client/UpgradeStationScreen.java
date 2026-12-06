package com.deadreckoning.client;

import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.UpgradeActionPacket;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.train.TrainUpgradeType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive amber-steel Workshop GUI for installing persistent upgrades on train DR-1047.
 */
public class UpgradeStationScreen extends Screen {
    private static final int WIN_W = 368;
    private static final int WIN_H = 248;

    private int px;
    private int py;
    private final List<BtnZone> buttons = new ArrayList<>();

    public UpgradeStationScreen() {
        super(Component.literal("Станция апгрейда DR-1047"));
    }

    @Override
    protected void init() {
        super.init();
        px = (this.width - WIN_W) / 2;
        py = (this.height - WIN_H) / 2;
        buttons.clear();

        for (int i = 0; i < 5; i++) {
            int ry = py + 32 + i * 38;
            final int idx = i;
            buttons.add(new BtnZone(idx, px + WIN_W - 86, ry + 7, 74, 22, () -> {
                ModNetwork.sendToServer(new UpgradeActionPacket(idx));
                if (this.minecraft != null && this.minecraft.player != null) {
                    this.minecraft.player.playSound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.5F, 1.2F);
                }
            }));
        }
        buttons.add(new BtnZone(-1, px + WIN_W - 92, py + WIN_H - 22, 80, 16, this::onClose));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (BtnZone b : buttons) {
                if (b.hit(mx, my)) {
                    b.onClick().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        this.renderBackground(g);

        int haveScrap = countPlayerItem(ModItems.ABYSS_SCRAP.get());
        int haveCore = countPlayerItem(ModItems.ABYSS_CORE.get());
        boolean creative = this.minecraft != null && this.minecraft.player != null && this.minecraft.player.isCreative();

        // Outer beveled industrial frame
        g.fill(px - 3, py - 3, px + WIN_W + 3, py + WIN_H + 3, 0xFF0A0B0E);
        g.fill(px, py, px + WIN_W, py + WIN_H, 0xF212100B);
        drawBorder(g, px, py, WIN_W, WIN_H, 0xFFE5A436);
        drawBorder(g, px + 2, py + 2, WIN_W - 4, WIN_H - 4, 0xFF5A4016);

        // Header bar + live player Scrap & Core stock
        g.fill(px + 3, py + 3, px + WIN_W - 3, py + 25, 0xFF261C0B);
        g.drawString(this.font, "АПГРЕЙД СОСТАВА  ::  DR-1047", px + 10, py + 10, 0xFFFFD26A, false);

        ItemStack scrapStack = new ItemStack(ModItems.ABYSS_SCRAP.get());
        ItemStack coreStack = new ItemStack(ModItems.ABYSS_CORE.get());
        g.renderItem(scrapStack, px + WIN_W - 122, py + 6);
        g.drawString(this.font, String.valueOf(haveScrap), px + WIN_W - 103, py + 10, 0xFFD8E6F0, false);
        g.renderItem(coreStack, px + WIN_W - 64, py + 6);
        g.drawString(this.font, String.valueOf(haveCore), px + WIN_W - 45, py + 10, 0xFFE099FF, false);

        // 5 upgrade rows
        TrainUpgradeType[] types = TrainUpgradeType.values();
        for (int i = 0; i < types.length; i++) {
            TrainUpgradeType t = types[i];
            int lvl = ClientTrainState.getUpgradeLevel(t);
            boolean maxed = lvl >= TrainUpgradeType.MAX_LEVEL;
            int ry = py + 32 + i * 38;
            int rw = WIN_W - 16;

            g.fill(px + 8, ry, px + 8 + rw, ry + 34, maxed ? 0xCC1E1A0C : 0xCC171410);
            drawBorder(g, px + 8, ry, rw, 34, maxed ? 0xFFE8B844 : 0xFF473A22);

            // Title & description
            g.drawString(this.font, t.getTitleRu(), px + 15, ry + 5, maxed ? 0xFFFFDC78 : 0xFFF4E8D4, false);
            g.drawString(this.font, t.getDescRu(), px + 15, ry + 16, 0xFF9E9484, false);

            // 3 level pips + current tier tag
            for (int pip = 0; pip < 3; pip++) {
                int bx = px + 15 + pip * 16;
                int col = pip < lvl ? 0xFFFFB830 : 0xFF2B2418;
                g.fill(bx, ry + 27, bx + 13, ry + 31, col);
            }
            String tierTxt = t.getTierLabel(lvl) + (maxed ? "" : "  →  " + t.getTierLabel(lvl + 1));
            g.drawString(this.font, tierTxt, px + 68, ry + 25, maxed ? 0xFF70FF9C : 0xFFE6C87A, false);

            // Action button & cost
            BtnZone btn = buttons.get(i);
            boolean hov = btn.hit(mx, my);
            if (maxed) {
                g.fill(btn.x, btn.y, btn.x + btn.w, btn.y + btn.h, 0xFF2B220B);
                drawBorder(g, btn.x, btn.y, btn.w, btn.h, 0xFFE5B43C);
                g.drawCenteredString(this.font, "МАКС.", btn.x + btn.w / 2, btn.y + 7, 0xFFFFDC66);
            } else {
                int needS = t.getScrapCost(lvl + 1);
                int needC = t.getCoreCost(lvl + 1);
                boolean canAfford = creative || (haveScrap >= needS && haveCore >= needC);

                // Compact cost tags right beside the button
                int costX = btn.x - 74;
                g.drawString(this.font, needS + " Лом", costX, ry + 8,
                        haveScrap >= needS || creative ? 0xFFC0F8D0 : 0xFFFF6666, false);
                if (needC > 0) {
                    g.drawString(this.font, needC + " Ядр", costX, ry + 19,
                            haveCore >= needC || creative ? 0xFFE0B0FF : 0xFFFF6666, false);
                }

                int bg = canAfford ? (hov ? 0xFF1A522C : 0xFF10381D) : 0xFF221A18;
                int br = canAfford ? (hov ? 0xFF70FF9E : 0xFF34CC64) : 0xFF5A3B36;
                g.fill(btn.x, btn.y, btn.x + btn.w, btn.y + btn.h, bg);
                drawBorder(g, btn.x, btn.y, btn.w, btn.h, br);
                g.drawCenteredString(this.font, "УЛУЧШИТЬ", btn.x + btn.w / 2, btn.y + 7,
                        canAfford ? 0xFFD8FFE4 : 0xFF887670);
            }
        }

        // Bottom info + Close button
        g.drawString(this.font, "Улучшения действуют на весь состав и весь экипаж", px + 10, py + WIN_H - 18, 0xFF8E8270, false);
        BtnZone close = buttons.get(buttons.size() - 1);
        boolean chov = close.hit(mx, my);
        g.fill(close.x, close.y, close.x + close.w, close.y + close.h, chov ? 0xFF3A2E1B : 0xFF221B11);
        drawBorder(g, close.x, close.y, close.w, close.h, chov ? 0xFFFFD066 : 0xFF6B5329);
        g.drawCenteredString(this.font, "Закрыть [ESC]", close.x + close.w / 2, close.y + 4, 0xFFE6DEC8);

        super.render(g, mx, my, partialTick);
    }

    private int countPlayerItem(Item item) {
        if (this.minecraft == null || this.minecraft.player == null) return 0;
        int sum = 0;
        var inv = this.minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(item)) sum += st.getCount();
        }
        return sum;
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record BtnZone(int id, int x, int y, int w, int h, Runnable onClick) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }
}
