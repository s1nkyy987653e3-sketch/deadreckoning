package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.client.entity.BroodMatriarchModel;
import com.deadreckoning.client.entity.BroodMatriarchRenderer;
import com.deadreckoning.client.entity.CinderStalkerModel;
import com.deadreckoning.client.entity.CinderStalkerRenderer;
import com.deadreckoning.client.entity.CryoShadeModel;
import com.deadreckoning.client.entity.CryoShadeRenderer;
import com.deadreckoning.client.entity.RailTickModel;
import com.deadreckoning.client.entity.RailTickRenderer;
import com.deadreckoning.client.entity.RailWraithModel;
import com.deadreckoning.client.entity.RailWraithRenderer;
import com.deadreckoning.client.entity.SlagBoltRenderer;
import com.deadreckoning.client.entity.SlagBruteModel;
import com.deadreckoning.client.entity.SlagBruteRenderer;
import com.deadreckoning.registry.ModBlockEntities;
import com.deadreckoning.registry.ModEntities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    public static KeyMapping KEY_LOBBY_MENU;

    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sonar_console_hud", SonarHudOverlay.OVERLAY);
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CinderStalkerModel.LAYER_LOCATION, CinderStalkerModel::createBodyLayer);
        event.registerLayerDefinition(RailWraithModel.LAYER_LOCATION, RailWraithModel::createBodyLayer);
        event.registerLayerDefinition(RailTickModel.LAYER_LOCATION, RailTickModel::createBodyLayer);
        event.registerLayerDefinition(SlagBruteModel.LAYER_LOCATION, SlagBruteModel::createBodyLayer);
        event.registerLayerDefinition(CryoShadeModel.LAYER_LOCATION, CryoShadeModel::createBodyLayer);
        event.registerLayerDefinition(BroodMatriarchModel.LAYER_LOCATION, BroodMatriarchModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.TRAIN_CONTRAPTION.get(), TrainContraptionRenderer::new);
        event.registerEntityRenderer(ModEntities.CINDER_STALKER.get(), CinderStalkerRenderer::new);
        event.registerEntityRenderer(ModEntities.RAIL_WRAITH.get(), RailWraithRenderer::new);
        event.registerEntityRenderer(ModEntities.RAIL_TICK.get(), RailTickRenderer::new);
        event.registerEntityRenderer(ModEntities.SLAG_BOLT.get(), SlagBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.BULLET.get(), com.deadreckoning.client.entity.BulletRenderer::new);
        event.registerEntityRenderer(ModEntities.SLAG_BRUTE.get(), SlagBruteRenderer::new);
        event.registerEntityRenderer(ModEntities.CRYO_SHADE.get(), CryoShadeRenderer::new);
        event.registerEntityRenderer(ModEntities.BROOD_MATRIARCH.get(), BroodMatriarchRenderer::new);

        event.registerBlockEntityRenderer(ModBlockEntities.CAB_CONTROLS.get(), CabControlsRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CAB_GAUGES.get(), CabGaugesRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CAB_CRT_PANEL.get(), CabCrtRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CAB_SWITCH_PANEL.get(), CabSwitchPanelRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CAB_LINE_MAP.get(), CabLineMapRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LOBBY_PANEL.get(), LobbyPanelRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CASSETTE_DECK.get(), CassetteDeckRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.REPAIR_NODE.get(), RepairNodeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.UPGRADE_STATION.get(), UpgradeStationRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.GUN_WORKBENCH.get(), GunWorkbenchRenderer::new);
    }

    public static KeyMapping KEY_RELOAD_GUN;

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        KEY_LOBBY_MENU = new KeyMapping(
                "key.deadreckoning.lobby_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "key.categories.deadreckoning"
        );
        event.register(KEY_LOBBY_MENU);

        KEY_RELOAD_GUN = new KeyMapping(
                "key.deadreckoning.reload_gun",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "key.categories.deadreckoning"
        );
        event.register(KEY_RELOAD_GUN);
    }

    @Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ClientForgeEvents {
        private ClientForgeEvents() {
        }

        @SubscribeEvent
        public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientRoleState.reset();
            ClientSonarState.reset();
            ClientLobbyState.reset();
            ClientTrainState.reset();
            SmoothTrainClientHandler.stopAll();
        }
    }
}
