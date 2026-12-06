package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.network.CabControlPacket;
import com.deadreckoning.network.CabControlPacket.ControlTarget;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * Direct first-person 3D crosshair interaction for the Dispatcher locomotive cab:
 * <ul>
 *   <li>Aim at the left half of {@code cab_controls} → <b>THROTTLE lever</b> (Scroll / RMB forward, Scroll down / LMB back)</li>
 *   <li>Aim at the right half of {@code cab_controls} → <b>BRAKE lever</b> (Scroll / RMB apply, Scroll down / LMB release)</li>
 *   <li>Aim at the lower half of {@code cab_crt_panel} → <b>8 individual backlit toggle switches</b> (4×2 grid!)</li>
 *   <li>Aim at the upper half of {@code cab_crt_panel} → <b>Green CRT Monitor</b> (RMB triggers sonar scan report)</li>
 * </ul>
 * Prevents accidental hotbar scrolling or block breaking while operating levers with Mouse Wheel / LMB!
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CabControlClientHandler {
    private static final String[] THROTTLE_TAGS = {"REV", "N", "FWD 1", "FWD 2", "FWD 3", "FWD 4"};
    private static final String[] BRAKE_TAGS = {"0%", "25%", "50%", "75%", "ЭКСТР."};

    public static final ControlTarget[] SWITCH_GRID = {
            ControlTarget.SW_HEADLIGHTS, ControlTarget.SW_CAB_LIGHT, ControlTarget.SW_WIPER, ControlTarget.SW_HORN,
            ControlTarget.SW_SAND, ControlTarget.SW_DOORS, ControlTarget.SW_WINCH, ControlTarget.SW_RADAR
    };

    public static final String[] SWITCH_LABELS = {
            "ФАРЫ", "СВЕТ", "ДВОРН", "ГУДОК",
            "ПЕСОК", "ДВЕРИ", "ЛЕБЁД", "СОНАР"
    };

    @Nullable
    private static HoveredControl currentHover = null;

    private CabControlClientHandler() {
    }

    @Nullable
    public static HoveredControl getHoveredControl() {
        return currentHover;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            currentHover = null;
            return;
        }

        // Open Lobby Settings GUI on keybind [K]
        if (mc.screen == null && ClientModEvents.KEY_LOBBY_MENU != null) {
            while (ClientModEvents.KEY_LOBBY_MENU.consumeClick()) {
                ClientPacketHandlers.openLobbyMenu();
            }
        }

        if (mc.screen != null) {
            currentHover = null;
            return;
        }
        currentHover = computeHover(mc);
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) {
            return;
        }
        HoveredControl hover = computeHover(mc);
        if (hover == null) {
            return;
        }
        double scroll = event.getScrollDelta();
        if (Math.abs(scroll) < 0.01D) {
            return;
        }
        int dir = scroll > 0.0D ? 1 : -1;
        if (hover.target() == ControlTarget.THROTTLE || hover.target() == ControlTarget.BRAKE) {
            ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), dir));
            event.setCanceled(true);
        } else if (hover.target() != ControlTarget.CRT_SCREEN) {
            // Allow flicking switches cleanly with scroll wheel too
            ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), 0));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) {
            return;
        }
        // Sneak + LMB still lets creative builders break cab blocks intentionally
        if (mc.player.isShiftKeyDown() && mc.player.isCreative() && event.isAttack()) {
            return;
        }
        HoveredControl hover = computeHover(mc);
        if (hover == null) {
            return;
        }
        if (event.isUseItem()) {
            int delta = (hover.target() == ControlTarget.THROTTLE || hover.target() == ControlTarget.BRAKE) ? 1 : 0;
            ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), delta));
            event.setSwingHand(true);
            event.setCanceled(true);
        } else if (event.isAttack()) {
            if (hover.target() == ControlTarget.THROTTLE || hover.target() == ControlTarget.BRAKE) {
                ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), -1));
                event.setSwingHand(true);
                event.setCanceled(true);
            } else if (!mc.player.isCreative()) {
                // Protect survival player from accidentally mining their CRT/switch panel
                ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), 0));
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }
    }

    @Nullable
    private static HoveredControl computeHover(Minecraft mc) {
        HitResult hr = mc.hitResult;
        if (!(hr instanceof BlockHitResult bhr) || hr.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = bhr.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        Vec3 hit = bhr.getLocation();

        if (state.is(ModBlocks.CAB_CONTROLS.get())) {
            Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
            double lx = toLocalRight(hit, pos, facing); // -0.5 (viewer left) .. +0.5 (viewer right)
            if (lx < 0.0D) {
                int idx = Mth.clamp(ClientTrainState.getThrottle() + 1, 0, THROTTLE_TAGS.length - 1);
                return new HoveredControl(pos, ControlTarget.THROTTLE,
                        "ТЯГА (THROTTLE): " + THROTTLE_TAGS[idx],
                        "Колёсико ↑↓  |  ПКМ +  |  ЛКМ −");
            } else {
                int idx = Mth.clamp(ClientTrainState.getBrake(), 0, BRAKE_TAGS.length - 1);
                return new HoveredControl(pos, ControlTarget.BRAKE,
                        "ТОРМОЗ (BRAKE): " + BRAKE_TAGS[idx],
                        "Колёсико ↑↓  |  ПКМ +  |  ЛКМ −");
            }
        }

        if (state.is(ModBlocks.CAB_CRT_PANEL.get())) {
            Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
            double lx = toLocalRight(hit, pos, facing); // -0.5 .. +0.5
            double ly = hit.y - pos.getY();             // 0.0 .. 1.0
            if (ly >= 0.72D) {
                return new HoveredControl(pos, ControlTarget.CRT_SCREEN,
                        "CRT ТЕРМИНАЛ / СОНАР",
                        "ПКМ — сканировать и вывести отчёт");
            }
            // Lower 4x2 switchboard grid
            int col = Mth.clamp((int) Math.floor(((lx + 0.44D) / 0.88D) * 4.0D), 0, 3);
            int row = ly >= 0.36D ? 0 : 1;
            int idx = row * 4 + col;
            ControlTarget target = SWITCH_GRID[idx];
            String status = switchStatusText(target);
            return new HoveredControl(pos, target,
                    "ТУМБЛЕР [" + SWITCH_LABELS[idx] + "]: " + status,
                    "ПКМ / Колёсико — переключить");
        }

        return null;
    }

    /**
     * Converts world hit position into local viewer-right coordinate {@code [-0.5, +0.5]}
     * matching {@link Render3DUtil#orientToFacing}.
     */
    private static double toLocalRight(Vec3 hit, BlockPos pos, Direction facing) {
        double rx = hit.x - (pos.getX() + 0.5D);
        double rz = hit.z - (pos.getZ() + 0.5D);
        return switch (facing) {
            case WEST -> rz;   // Viewer looks East (+X): South (+Z) is RIGHT
            case EAST -> -rz;  // Viewer looks West (-X): North (-Z) is RIGHT
            case SOUTH -> rx;  // Viewer looks North (-Z): East (+X) is RIGHT
            case NORTH -> -rx; // Viewer looks South (+Z): West (-X) is RIGHT
            default -> rz;
        };
    }

    private static String switchStatusText(ControlTarget t) {
        return switch (t) {
            case SW_HEADLIGHTS -> ClientTrainState.isHeadlightsOn() ? "ВКЛ" : "ВЫКЛ";
            case SW_CAB_LIGHT -> ClientTrainState.isCabLightOn() ? "ВКЛ" : "ВЫКЛ";
            case SW_WIPER -> ClientTrainState.isWiperOn() ? "ВКЛ" : "ВЫКЛ";
            case SW_HORN -> ClientTrainState.isHornActive() ? "ЗВУЧИТ!" : "НАЖАТЬ";
            case SW_SAND -> ClientTrainState.isSanderActive() ? "АКТИВЕН" : "ГОТОВ";
            case SW_DOORS -> ClientTrainState.isDoorsOpen() ? "ОТКРЫТЫ" : "ЗАКРЫТЫ";
            case SW_WINCH -> "ВЫТЯНУТЬ";
            case SW_RADAR -> ClientRoleState.isSonarHudEnabled() ? "HUD ВКЛ" : "HUD ВЫКЛ";
            default -> "";
        };
    }

    public record HoveredControl(BlockPos pos, ControlTarget target, String title, String hint) {
    }
}
