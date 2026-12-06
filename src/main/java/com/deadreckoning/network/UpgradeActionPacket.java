package com.deadreckoning.network;

import com.deadreckoning.registry.ModItems;
import com.deadreckoning.train.TrainPhysicsManager;
import com.deadreckoning.train.TrainUpgradeType;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet purchasing the next level of a persistent train upgrade using Abyss Scrap & Abyss Cores.
 */
public class UpgradeActionPacket {
    private final int upgradeIndex;

    public UpgradeActionPacket(int upgradeIndex) {
        this.upgradeIndex = upgradeIndex;
    }

    public static void encode(UpgradeActionPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.upgradeIndex);
    }

    public static UpgradeActionPacket decode(FriendlyByteBuf buf) {
        return new UpgradeActionPacket(buf.readUnsignedByte());
    }

    public static void handle(UpgradeActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            ServerLevel level = player.serverLevel();
            GameStateSavedData state = GameStateSavedData.get(level);
            TrainUpgradeType type = TrainUpgradeType.byIndex(msg.upgradeIndex);

            int cur = state.getUpgradeLevel(type);
            if (cur >= TrainUpgradeType.MAX_LEVEL) {
                player.displayClientMessage(Component.literal("Уже максимальный уровень!").withStyle(ChatFormatting.YELLOW), true);
                return;
            }
            int next = cur + 1;
            int needScrap = type.getScrapCost(next);
            int needCore = type.getCoreCost(next);

            if (!player.getAbilities().instabuild) {
                int haveScrap = countItem(player, ModItems.ABYSS_SCRAP.get());
                int haveCore = countItem(player, ModItems.ABYSS_CORE.get());
                if (haveScrap < needScrap || haveCore < needCore) {
                    player.displayClientMessage(Component.literal(
                            "Не хватает ресурсов: нужно " + needScrap + " Лома" + (needCore > 0 ? " и " + needCore + " Ядер" : "")
                    ).withStyle(ChatFormatting.RED), true);
                    player.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.5F, 0.7F);
                    return;
                }
                consumeItem(player, ModItems.ABYSS_SCRAP.get(), needScrap);
                consumeItem(player, ModItems.ABYSS_CORE.get(), needCore);
            }

            state.setUpgradeLevel(type, next);
            if (type == TrainUpgradeType.BOILER) {
                int newMax = switch (next) {
                    case 1 -> 620;
                    case 2 -> 760;
                    case 3 -> 920;
                    default -> GameStateSavedData.DEFAULT_MAX_FUEL;
                };
                state.setWalkerMaxFuel(newMax);
                state.addFuel(60); // Bonus top-up on boiler upgrade!
            }

            level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.25F);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.55F, 1.45F);
            Component note = Component.literal("⬆ Установлено: " + type.getTitleRu() + " [Ур. " + next + "]")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            for (ServerPlayer sp : level.players()) {
                sp.displayClientMessage(note, true);
            }
            TrainPhysicsManager.syncTrainStateToAll(level, state);
        });
        ctx.setPacketHandled(true);
    }

    private static int countItem(ServerPlayer p, Item item) {
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st.is(item)) total += st.getCount();
        }
        return total;
    }

    private static void consumeItem(ServerPlayer p, Item item, int amount) {
        int rem = amount;
        for (int i = 0; i < p.getInventory().getContainerSize() && rem > 0; i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st.is(item)) {
                int take = Math.min(rem, st.getCount());
                st.shrink(take);
                rem -= take;
            }
        }
    }
}
