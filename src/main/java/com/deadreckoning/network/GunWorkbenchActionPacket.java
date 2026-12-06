package com.deadreckoning.network;

import com.deadreckoning.gun.FirearmItem;
import com.deadreckoning.gun.GunAttachment;
import com.deadreckoning.gun.GunType;
import com.deadreckoning.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet handling all Gun Workbench actions:
 * craft firearm, craft ammo packs, craft attachments, and install/detach attachments on held gun!
 */
public class GunWorkbenchActionPacket {
    public enum Action {
        CRAFT_GUN,
        CRAFT_AMMO,
        CRAFT_ATTACHMENT,
        TOGGLE_ATTACHMENT
    }

    public static final class AmmoRecipe {
        public final String titleRu;
        public final String subtitleRu;
        public final Item resultItem;
        public final int yieldCount;
        public final int scrapCost;
        public final int briquetteCost;
        public final int coreCost;

        public AmmoRecipe(String titleRu, String subtitleRu, Item resultItem, int yieldCount,
                          int scrapCost, int briquetteCost, int coreCost) {
            this.titleRu = titleRu;
            this.subtitleRu = subtitleRu;
            this.resultItem = resultItem;
            this.yieldCount = yieldCount;
            this.scrapCost = scrapCost;
            this.briquetteCost = briquetteCost;
            this.coreCost = coreCost;
        }
    }

    public static AmmoRecipe[] getAmmoRecipes() {
        return new AmmoRecipe[]{
                new AmmoRecipe("Патроны 9мм (×18)", "Для револьвера и ПП", ModItems.PISTOL_AMMO.get(), 18, 2, 1, 0),
                new AmmoRecipe("Картечь 12к (×12)", "Для дробовика «Виадук-12»", ModItems.SHOTGUN_SHELL.get(), 12, 2, 2, 0),
                new AmmoRecipe("Патроны 7.62мм (×16)", "Для винтовки «АК-1047»", ModItems.RIFLE_AMMO.get(), 16, 3, 2, 0),
                new AmmoRecipe("Плазмоячейки (×10)", "Для карабина «Разлом»", ModItems.PLASMA_CELL.get(), 10, 2, 1, 1)
        };
    }

    private final Action action;
    private final int index;

    public GunWorkbenchActionPacket(Action action, int index) {
        this.action = action;
        this.index = index;
    }

    public static void encode(GunWorkbenchActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeVarInt(msg.index);
    }

    public static GunWorkbenchActionPacket decode(FriendlyByteBuf buf) {
        return new GunWorkbenchActionPacket(buf.readEnum(Action.class), buf.readVarInt());
    }

    public static void handle(GunWorkbenchActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp == null) return;
            switch (msg.action) {
                case CRAFT_GUN -> handleCraftGun(sp, GunType.byIndex(msg.index));
                case CRAFT_AMMO -> handleCraftAmmo(sp, msg.index);
                case CRAFT_ATTACHMENT -> handleCraftAttachment(sp, GunAttachment.byIndex(msg.index));
                case TOGGLE_ATTACHMENT -> handleToggleAttachment(sp, GunAttachment.byIndex(msg.index));
            }
            sp.containerMenu.broadcastChanges();
        });
        ctx.setPacketHandled(true);
    }

    private static void handleCraftGun(ServerPlayer sp, GunType gun) {
        if (!hasAndConsume(sp,
                ModItems.ABYSS_SCRAP.get(), gun.getScrapCost(),
                ModItems.ABYSS_ALLOY.get(), gun.getAlloyCost(),
                ModItems.ABYSS_CORE.get(), gun.getCoreCost())) {
            fail(sp, "Недостаточно ресурсов для сборки " + gun.getTitleRu());
            return;
        }
        ItemStack built = new ItemStack(gun.getGunItem(), 1);
        giveOrDrop(sp, built);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.70F, 1.25F);
        sp.displayClientMessage(Component.literal("✔ Собрано: " + gun.getTitleRu() + " (магазин заряжен!)")
                .withStyle(ChatFormatting.GREEN), true);
    }

    private static void handleCraftAmmo(ServerPlayer sp, int idx) {
        AmmoRecipe[] recipes = getAmmoRecipes();
        AmmoRecipe r = recipes[Math.floorMod(idx, recipes.length)];
        if (!hasAndConsume(sp,
                ModItems.ABYSS_SCRAP.get(), r.scrapCost,
                ModItems.COAL_BRIQUETTE.get(), r.briquetteCost,
                ModItems.ABYSS_CORE.get(), r.coreCost)) {
            fail(sp, "Недостаточно ресурсов для " + r.titleRu);
            return;
        }
        giveOrDrop(sp, new ItemStack(r.resultItem, r.yieldCount));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.65F, 1.35F);
        sp.displayClientMessage(Component.literal("✔ Скрафчено: " + r.titleRu)
                .withStyle(ChatFormatting.YELLOW), true);
    }

    private static void handleCraftAttachment(ServerPlayer sp, GunAttachment att) {
        if (!hasAndConsume(sp,
                ModItems.ABYSS_SCRAP.get(), att.getScrapCost(),
                ModItems.ABYSS_ALLOY.get(), att.getAlloyCost(),
                ModItems.ABYSS_CORE.get(), att.getCoreCost())) {
            fail(sp, "Недостаточно ресурсов для " + att.getTitleRu());
            return;
        }
        giveOrDrop(sp, new ItemStack(att.getItem(), 1));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.70F, 1.55F);
        sp.displayClientMessage(Component.literal("✔ Собран обвес: " + att.getTitleRu())
                .withStyle(att.getChatColor()), true);
    }

    private static void handleToggleAttachment(ServerPlayer sp, GunAttachment att) {
        ItemStack held = sp.getMainHandItem();
        if (!(held.getItem() instanceof FirearmItem firearm)) {
            fail(sp, "Возьмите огнестрельное оружие в главную руку!");
            return;
        }
        if (FirearmItem.hasAttachment(held, att)) {
            FirearmItem.setAttachment(held, att, false);
            // Clamp magazine if removing extended mag
            int max = firearm.getEffectiveMagSize(held);
            if (firearm.getLoadedAmmo(held) > max) {
                firearm.setLoadedAmmo(held, max);
            }
            giveOrDrop(sp, new ItemStack(att.getItem(), 1));
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.7F, 1.4F);
            sp.displayClientMessage(Component.literal("◀ Снят обвес: " + att.getTitleRu()).withStyle(ChatFormatting.GRAY), true);
        } else {
            if (!sp.isCreative() && countItem(sp, att.getItem()) < 1) {
                fail(sp, "У вас нет обвеса «" + att.getTitleRu() + "» — скрафтите его ниже!");
                return;
            }
            if (!sp.isCreative()) consumeItem(sp, att.getItem(), 1);
            FirearmItem.setAttachment(held, att, true);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.75F, 1.7F);
            sp.displayClientMessage(Component.literal("✔ Установлен обвес: " + att.getTitleRu() + " (" + att.getEffectRu() + ")")
                    .withStyle(att.getChatColor()), true);
        }
    }

    public static int countItem(net.minecraft.world.entity.player.Player player, Item item) {
        int c = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) c += s.getCount();
        }
        return c;
    }

    private static void consumeItem(ServerPlayer sp, Item item, int amount) {
        int left = amount;
        for (int i = 0; i < sp.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = sp.getInventory().getItem(i);
            if (s.is(item)) {
                int take = Math.min(s.getCount(), left);
                s.shrink(take);
                left -= take;
            }
        }
    }

    private static boolean hasAndConsume(ServerPlayer sp, Item i1, int c1, Item i2, int c2, Item i3, int c3) {
        if (sp.isCreative()) return true;
        if (c1 > 0 && countItem(sp, i1) < c1) return false;
        if (c2 > 0 && countItem(sp, i2) < c2) return false;
        if (c3 > 0 && countItem(sp, i3) < c3) return false;
        if (c1 > 0) consumeItem(sp, i1, c1);
        if (c2 > 0) consumeItem(sp, i2, c2);
        if (c3 > 0) consumeItem(sp, i3, c3);
        return true;
    }

    private static void giveOrDrop(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }

    private static void fail(ServerPlayer sp, String msg) {
        sp.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 0.9F);
        sp.displayClientMessage(Component.literal("✖ " + msg).withStyle(ChatFormatting.RED), true);
    }
}
