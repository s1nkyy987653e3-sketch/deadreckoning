package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.world.PendingExpeditionConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Hooks Forge client screen events cleanly (zero Mixins!) to provide:
 * <ol>
 *   <li>Custom atmospheric {@link DeadReckoningTitleScreen} replacing vanilla {@link TitleScreen}.</li>
 *   <li>Custom animated {@link ExpeditionLoadingScreen} replacing vanilla dirt loading screens.</li>
 *   <li>Automatic LAN publishing when the player picks «КООПЕРАТИВ (LAN)» on the setup screen.</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MenuOverrideClientHandler {
    private static boolean wasLoading = false;

    private MenuOverrideClientHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen next = event.getScreen();
        if (next instanceof TitleScreen) {
            event.setNewScreen(new DeadReckoningTitleScreen());
            wasLoading = false;
            return;
        }
        if (next != null && ExpeditionLoadingScreen.isLoadingScreen(next)) {
            if (!wasLoading) {
                ExpeditionLoadingScreen.resetTimer();
                wasLoading = true;
            }
        } else {
            wasLoading = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        Screen s = event.getScreen();
        if (ExpeditionLoadingScreen.isLoadingScreen(s)) {
            event.setCanceled(true);
            ExpeditionLoadingScreen.renderCustomLoading(event.getGuiGraphics(), s, s.width, s.height);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.hasSingleplayerServer()) {
            IntegratedServer srv = mc.getSingleplayerServer();
            if (srv != null && !srv.isPublished() && PendingExpeditionConfig.consumePendingOpenLan()) {
                int port = HttpUtil.getAvailablePort();
                boolean ok = srv.publishServer(GameType.SURVIVAL, false, port);
                if (ok) {
                    mc.player.sendSystemMessage(Component.literal(
                            "◈ [КООПЕРАТИВ] Локальная сеть открыта · порт: " + port + " (друзья могут подключаться!)"
                    ).withStyle(ChatFormatting.AQUA));
                }
            }
        }
    }
}
