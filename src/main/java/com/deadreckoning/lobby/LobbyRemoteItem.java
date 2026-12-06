package com.deadreckoning.lobby;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Handheld Lobby Console Tablet allowing any player in Survival to open the full
 * dark-industrial Lobby Settings, Role Selection & Start Menu without typing commands.
 */
public class LobbyRemoteItem extends Item {
    public LobbyRemoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPacketHandlers::openLobbyMenu);
        } else if (player instanceof ServerPlayer sp) {
            LobbyManager.syncLobbyToPlayer(sp.server, sp);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        com.deadreckoning.item.DescribedItem.appendStandard(tooltip, "СВЯЗЬ", ChatFormatting.GREEN,
                "Полевой пульт управления рейсом и выбора ролей экипажа.",
                "ПКМ или клавиша [K] — открыть бортовое меню");
    }
}
