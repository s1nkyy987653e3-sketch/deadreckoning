package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.network.CabControlPacket;
import com.deadreckoning.network.CabControlPacket.ControlTarget;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.TrainInteractPacket;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.train.BlackBoxBlock;
import com.deadreckoning.train.RepairNodeBlock;
import com.deadreckoning.train.RepairNodeType;
import com.deadreckoning.train.TrainBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Direct first-person 3D crosshair interaction for DR-1047 BOTH when parked (real blocks)
 * AND while smoothly gliding ({@link com.deadreckoning.train.TrainContraptionEntity} local-space raycast!).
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
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            currentHover = null;
            return;
        }
        if (mc.screen == null && ClientModEvents.KEY_LOBBY_MENU != null) {
            while (ClientModEvents.KEY_LOBBY_MENU.consumeClick()) {
                ClientPacketHandlers.openLobbyMenu();
            }
        }
        if (mc.screen == null && ClientModEvents.KEY_RELOAD_GUN != null) {
            while (ClientModEvents.KEY_RELOAD_GUN.consumeClick()) {
                ModNetwork.sendToServer(new com.deadreckoning.network.GunReloadPacket());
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
        if (mc.screen != null || mc.player == null) return;
        HoveredControl hover = computeHover(mc);
        if (hover == null || hover.target() == null) return;
        double scroll = event.getScrollDelta();
        if (Math.abs(scroll) < 0.01D) return;

        int dir = scroll > 0.0D ? 1 : -1;
        if (hover.target() == ControlTarget.THROTTLE || hover.target() == ControlTarget.BRAKE) {
            ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), dir));
            event.setCanceled(true);
        } else if (hover.target() != ControlTarget.CRT_SCREEN) {
            ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), 0));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;
        if (mc.player.isShiftKeyDown() && mc.player.isCreative() && event.isAttack()) return;

        HoveredControl hover = computeHover(mc);
        if (hover == null) return;

        // Virtual non-cab contraption device interaction (while gliding!)
        if (hover.virtualTarget() != null) {
            if (event.isUseItem()) {
                ModNetwork.sendToServer(new TrainInteractPacket(hover.virtualTarget(), event.getHand() != null ? event.getHand() : InteractionHand.MAIN_HAND));
                event.setSwingHand(true);
                event.setCanceled(true);
            }
            return;
        }

        // Info-only hover tooltip on real parked blocks (let vanilla Block#use handle click!)
        if (hover.target() == null) return;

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
                ModNetwork.sendToServer(new CabControlPacket(hover.pos(), hover.target(), 0));
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }
    }

    @Nullable
    private static HoveredControl computeHover(Minecraft mc) {
        if (ClientTrainState.isTrainAssembled()) {
            HoveredControl virtual = raycastAssembledTrain(mc);
            if (virtual != null) return virtual;
        }

        HitResult hr = mc.hitResult;
        if (!(hr instanceof BlockHitResult bhr) || hr.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = bhr.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        // VS2 returns shipyard BlockPos alongside world-space hit.location — convert back to ship space!
        Vec3 hit = com.deadreckoning.compat.ValkyrienCompat.toShipHitPos(mc.level, pos, bhr.getLocation());

        if (state.is(ModBlocks.CAB_CONTROLS.get())) {
            Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
            double lx = toLocalRight(hit, pos, facing);
            return buildControlsHover(pos, lx);
        }
        if (state.is(ModBlocks.CAB_CRT_PANEL.get())) {
            return new HoveredControl(pos, ControlTarget.CRT_SCREEN, null,
                    "ТЕРМИНАЛ СОНАРА", "ПКМ — открыть экран сонара");
        }
        if (state.is(ModBlocks.CAB_SWITCH_PANEL.get())) {
            Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
            double lx = toLocalRight(hit, pos, facing);
            double ly = hit.y - pos.getY();
            return buildSwitchPanelHover(pos, lx, ly);
        }
        if (state.is(ModBlocks.CASSETTE_DECK.get())) {
            return buildCassetteHover(pos, null);
        }
        if (state.is(ModBlocks.REPAIR_NODE.get())) {
            return buildRepairHover(pos, state.getValue(RepairNodeBlock.NODE_TYPE), null);
        }
        if (state.is(ModBlocks.UPGRADE_STATION.get())) {
            return new HoveredControl(pos, null, null, "СТАНЦИЯ АПГРЕЙДА DR-1047", "ПКМ — открыть улучшения");
        }
        if (state.is(ModBlocks.GUN_WORKBENCH.get())) {
            return new HoveredControl(pos, null, null, "ОРУЖЕЙНЫЙ ВЕРСТАК", "ПКМ — крафт оружия, патронов и обвесов");
        }
        if (state.is(ModBlocks.BLACK_BOX.get())) {
            boolean opened = state.getValue(BlackBoxBlock.OPENED);
            return new HoveredControl(pos, null, null,
                    opened ? "ЧЁРНЫЙ ЯЩИК (ВСКРЫТ)" : "ЧЁРНЫЙ ЯЩИК #0" + state.getValue(BlackBoxBlock.CASSETTE),
                    opened ? "Пусто" : "ПКМ — извлечь кассету и лом");
        }
        return null;
    }

    /**
     * Exact local-space raycast against interactive consoles aboard the gliding {@link com.deadreckoning.train.TrainContraptionEntity}.
     */
    @Nullable
    private static HoveredControl raycastAssembledTrain(Minecraft mc) {
        if (mc.player == null) return null;
        Vec3 eye = mc.player.getEyePosition(1.0F);
        Vec3 look = mc.player.getViewVector(1.0F);
        double reach = 4.6D;
        double tx = ClientTrainState.getRenderTrainX();
        double ty = ClientTrainState.getTrainY();
        double tz = ClientTrainState.getTrainZ();

        // Transform world ray into train-local coordinates!
        Vec3 start = new Vec3(eye.x - tx, eye.y - ty, eye.z - tz);
        Vec3 end = start.add(look.scale(reach));

        record HitCandidate(double distSq, Vec3 hitLocal, String id) {}
        HitCandidate best = null;

        // Interactive train-local boxes
        Object[][] boxes = {
                {"CONTROLS", new AABB(5.0, 1.0, 0.0, 6.0, 2.0, 1.0)},
                {"CRT",      new AABB(5.0, 1.0, 1.0, 6.0, 2.55, 2.0)},
                {"SWITCHES", new AABB(4.03, 1.0, 1.35, 4.97, 1.94, 2.0)},
                {"SEAT",     new AABB(4.1, 1.0, 0.1, 4.9, 1.9, 0.9)},
                {"SONAR",    new AABB(2.0, 1.0, 1.0, 3.0, 2.0, 2.0)},
                {"FIREBOX",  new AABB(2.0, 1.0, -1.0, 3.0, 2.0, 0.0)},
                {"CASSETTE", new AABB(3.05, 1.0, 1.05, 3.95, 1.78, 1.95)},
                {"R_BOILER", new AABB(3.05, 1.05, -0.95, 3.95, 1.95, -0.05)},
                {"R_SONAR",  new AABB(2.05, 2.05, 1.05, 2.95, 2.95, 1.95)},
                {"R_BRAKES", new AABB(-5.95, 1.05, 1.05, -5.05, 1.95, 1.95)},
                {"UPGRADE",  new AABB(-7.0, 1.0, -1.0, -6.0, 2.05, 0.0)},
                {"GUNBENCH", new AABB(-8.0, 1.0, -1.0, -7.0, 2.05, 0.0)},
                {"TETHER",   new AABB(-6.0, 1.0, -1.0, -5.0, 2.0, 0.0)},
                {"STORAGE",  new AABB(-4.0, 1.0, 1.0, -1.0, 2.0, 2.0)},
                {"WORK",     new AABB(-4.0, 1.0, -1.0, -1.0, 2.0, 0.0)},
                {"BOARD_L1", new AABB(-5.2, -1.0, -3.2, -3.8, 1.2, -2.0)},
                {"BOARD_R1", new AABB(-5.2, -1.0,  3.0, -3.8, 1.2,  4.2)},
                {"BOARD_L2", new AABB(-13.2, -1.0, -3.2, -11.8, 1.2, -2.0)},
                {"BOARD_R2", new AABB(-13.2, -1.0,  3.0, -11.8, 1.2,  4.2)},
                {"BOARD_BK", new AABB(-16.2, -1.0, -0.2, -14.8, 1.2,  1.2)}
        };

        for (Object[] row : boxes) {
            String id = (String) row[0];
            if (id.equals("SEAT") && mc.player.isPassenger()) continue;
            AABB box = (AABB) row[1];
            Optional<Vec3> clip = box.clip(start, end);
            if (clip.isPresent()) {
                double dSq = clip.get().distanceToSqr(start);
                if (best == null || dSq < best.distSq()) {
                    best = new HitCandidate(dSq, clip.get(), id);
                }
            }
        }
        if (best == null) return null;

        BlockPos origin = new BlockPos(ClientTrainState.getTrainX(), ClientTrainState.getTrainY(), ClientTrainState.getTrainZ());
        Vec3 h = best.hitLocal();

        return switch (best.id()) {
            case "CONTROLS" -> buildControlsHover(origin.offset(TrainBuilder.OFFSET_CONTROLS), h.z - 0.5D);
            case "CRT" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_CRT), ControlTarget.CRT_SCREEN, null,
                    "ТЕРМИНАЛ СОНАРА", "ПКМ — открыть экран сонара");
            case "SWITCHES" -> buildSwitchPanelHover(origin.offset(TrainBuilder.OFFSET_SWITCH_PANEL), 4.5D - h.x, h.y - 1.0D);
            case "SEAT" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_SEAT), null,
                    TrainInteractPacket.Target.SEAT, "КРЕСЛО МАШИНИСТА", "ПКМ — сесть за пульт");
            case "SONAR" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_SONAR), null,
                    TrainInteractPacket.Target.SONAR, "КОНСОЛЬ СОНАРА", "ПКМ — открыть экран сонара");
            case "FIREBOX" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_FIREBOX), null,
                    TrainInteractPacket.Target.FIREBOX,
                    "ТОПКА (" + ClientTrainState.getFuel() + "/" + ClientTrainState.getMaxFuel() + ")",
                    "ПКМ брикетом / ячейкой (Shift — всё)");
            case "CASSETTE" -> buildCassetteHover(origin.offset(TrainBuilder.OFFSET_CASSETTE_DECK),
                    TrainInteractPacket.Target.CASSETTE_DECK);
            case "R_BOILER" -> buildRepairHover(origin.offset(TrainBuilder.OFFSET_REPAIR_BOILER),
                    RepairNodeType.BOILER, TrainInteractPacket.Target.REPAIR_BOILER);
            case "R_BRAKES" -> buildRepairHover(origin.offset(TrainBuilder.OFFSET_REPAIR_BRAKES),
                    RepairNodeType.BRAKES, TrainInteractPacket.Target.REPAIR_BRAKES);
            case "R_SONAR" -> buildRepairHover(origin.offset(TrainBuilder.OFFSET_REPAIR_SONAR),
                    RepairNodeType.SONAR, TrainInteractPacket.Target.REPAIR_SONAR);
            case "UPGRADE" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_UPGRADE_STATION), null,
                    TrainInteractPacket.Target.UPGRADE_STATION, "СТАНЦИЯ АПГРЕЙДА DR-1047", "ПКМ — открыть улучшения");
            case "GUNBENCH" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_GUN_WORKBENCH), null,
                    TrainInteractPacket.Target.GUN_WORKBENCH, "ОРУЖЕЙНЫЙ ВЕРСТАК", "ПКМ — оружие, патроны и обвесы");
            case "TETHER" -> new HoveredControl(origin.offset(TrainBuilder.OFFSET_TETHER), null,
                    TrainInteractPacket.Target.TETHER, "ЯКОРЬ-ЛЕБЁДКА", "ПКМ — трос / подмотка");
            case "STORAGE", "WORK" -> new HoveredControl(origin, null,
                    TrainInteractPacket.Target.STORAGE_HINT, "ШКАФЫ / МАСТЕРСКАЯ", "Остановите поезд для доступа");
            case "BOARD_L1", "BOARD_R1", "BOARD_L2", "BOARD_R2", "BOARD_BK" -> new HoveredControl(origin, null,
                    TrainInteractPacket.Target.BOARD, "БОРТОВАЯ ЛЕСТНИЦА", "ПКМ — подняться на поезд");
            default -> null;
        };
    }

    private static HoveredControl buildControlsHover(BlockPos pos, double lx) {
        if (lx < 0.0D) {
            int idx = Mth.clamp(ClientTrainState.getThrottle() + 1, 0, THROTTLE_TAGS.length - 1);
            return new HoveredControl(pos, ControlTarget.THROTTLE, null,
                    "ТЯГА (THROTTLE): " + THROTTLE_TAGS[idx],
                    "Колёсико ↑↓  |  ПКМ +  |  ЛКМ −");
        } else {
            int idx = Mth.clamp(ClientTrainState.getBrake(), 0, BRAKE_TAGS.length - 1);
            return new HoveredControl(pos, ControlTarget.BRAKE, null,
                    "ТОРМОЗ (BRAKE): " + BRAKE_TAGS[idx],
                    "Колёсико ↑↓  |  ПКМ +  |  ЛКМ −");
        }
    }

    private static HoveredControl buildSwitchPanelHover(BlockPos pos, double lx, double ly) {
        // Ergonomic side switchboard faceplate sits at y = 0.36..0.95 (2 rows x 4 cols)
        int col = Mth.clamp((int) Math.floor(((lx + 0.43D) / 0.86D) * 4.0D), 0, 3);
        int row = ly >= 0.64D ? 0 : 1;
        int idx = row * 4 + col;
        ControlTarget target = SWITCH_GRID[idx];
        return new HoveredControl(pos, target, null,
                "ТУМБЛЕР [" + SWITCH_LABELS[idx] + "]: " + switchStatusText(target),
                "ПКМ / Колёсико — переключить");
    }

    private static HoveredControl buildCassetteHover(BlockPos pos, @Nullable TrainInteractPacket.Target vt) {
        int loaded = ClientTrainState.getLoadedCassetteId();
        boolean playing = ClientTrainState.isCassettePlaying();
        if (loaded > 0) {
            return new HoveredControl(pos, null, vt,
                    "КАССЕТНИК [" + (playing ? "▶ ИГРАЕТ" : "⏹ ПАУЗА") + " #0" + loaded + "]",
                    "ПКМ — извлечь  |  Shift+ПКМ — повтор/стоп");
        }
        return new HoveredControl(pos, null, vt,
                "КАССЕТНЫЙ МАГНИТОФОН", "ПКМ аудиокассетой — вставить");
    }

    private static HoveredControl buildRepairHover(BlockPos pos, RepairNodeType type, @Nullable TrainInteractPacket.Target vt) {
        int hp = ClientTrainState.getSystemHp(type);
        return new HoveredControl(pos, null, vt,
                "УЗЕЛ [" + type.getLabelRu() + "]: " + hp + "%",
                hp < 100 ? "ПКМ Ломом (+50%) или Тесаком (+18%)" : "Система исправна");
    }

    private static double toLocalRight(Vec3 hit, BlockPos pos, Direction facing) {
        double rx = hit.x - (pos.getX() + 0.5D);
        double rz = hit.z - (pos.getZ() + 0.5D);
        return switch (facing) {
            case WEST -> rz;
            case EAST -> -rz;
            case SOUTH -> rx;
            case NORTH -> -rx;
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
            case SW_RADAR -> "ОТКРЫТЬ";
            default -> "";
        };
    }

    public record HoveredControl(
            BlockPos pos,
            @Nullable ControlTarget target,
            @Nullable TrainInteractPacket.Target virtualTarget,
            String title,
            String hint
    ) {
    }
}
