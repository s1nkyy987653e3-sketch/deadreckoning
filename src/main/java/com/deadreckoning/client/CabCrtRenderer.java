package com.deadreckoning.client;

import com.deadreckoning.network.CabControlPacket.ControlTarget;
import com.deadreckoning.network.SyncSonarDataPacket;
import com.deadreckoning.network.SyncSonarDataPacket.BlipContact;
import com.deadreckoning.network.SyncSonarDataPacket.DiverContact;
import com.deadreckoning.train.CabCrtPanelBlock;
import com.deadreckoning.train.CabCrtPanelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Renders the iconic right-side angled Green Phosphor CRT Dispatch & Live Sonar Monitor
 * paired with the lower 4×2 glowing backlit Toggle Switchboard (Photo #1 right side!).
 */
public class CabCrtRenderer implements BlockEntityRenderer<CabCrtPanelBlockEntity> {
    private final Font font;

    public CabCrtRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CabCrtPanelBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(CabCrtPanelBlock.FACING);
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        boolean isHoveredBlock = hover != null && hover.pos().equals(be.getBlockPos());
        renderModel(facing, font, pose, buffers, packedLight, isHoveredBlock);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight, boolean isHoveredBlock) {
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        if (hover == null) {
            isHoveredBlock = false;
        }

        long now = System.currentTimeMillis();
        boolean blink = ((now / 320L) & 1L) == 0L;

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        // Angle the whole right console inward toward the centered driver seat!
        pose.mulPose(Axis.YP.rotationDegrees(-18.0F));

        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // ── Lower Industrial Relay & Ventilation Pedestal (8 switches moved to right-wall CAB_SWITCH_PANEL!) ──
        Render3DUtil.drawBox(pose, vc, -0.46F, 0.00F, -0.42F, 0.46F, 0.70F, 0.28F, 0xFF1D2127, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.42F, 0.08F, 0.27F, 0.42F, 0.64F, 0.30F, 0xFF14181E, packedLight);
        for (int s = 0; s < 5; s++) {
            float vy = 0.14F + s * 0.08F;
            Render3DUtil.drawQuadZ(pose, vc, -0.36F, vy, 0.36F, vy + 0.032F, 0.303F, 0xFF0A0D11, packedLight);
        }
        // Subtle green power status bar + crimson trim plate pointing driver to right side panel
        Render3DUtil.drawQuadZ(pose, vc, -0.36F, 0.56F, -0.10F, 0.60F, 0.304F, 0xFF28CC5B, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "ТУМБЛЕРЫ СПРАВА ▶", 0.14F, 0.595F, 0.306F,
                0.0034F, 0xFFFFCA66, true, Render3DUtil.FULL_BRIGHT);

        // ── Upper Glowing Green CRT Dispatch & Sonar Terminal (y = 0.72 .. 1.56) ──
        VertexConsumer vc2 = Render3DUtil.solidWhite(buffers);
        pose.pushPose();
        pose.translate(0.0F, 1.12F, 0.02F);
        pose.mulPose(Axis.XP.rotationDegrees(-10.0F));

        boolean crtHovered = isHoveredBlock && hover.target() == ControlTarget.CRT_SCREEN;
        // Heavy retro CRT casing
        Render3DUtil.drawBox(pose, vc2, -0.50F, -0.38F, -0.34F, 0.50F, 0.40F, 0.16F,
                crtHovered ? 0xFF2B4A34 : 0xFF1D2226, packedLight);
        // CRT front bezel recess
        Render3DUtil.drawBorderZ(pose, vc2, -0.47F, -0.35F, 0.47F, 0.37F, 0.163F, 0.028F,
                crtHovered ? 0xFF4CFF7E : 0xFF101518, crtHovered ? Render3DUtil.FULL_BRIGHT : packedLight);
        // Deep phosphor-green glass backdrop
        Render3DUtil.drawQuadZ(pose, vc2, -0.445F, -0.325F, 0.445F, 0.345F, 0.166F, 0xFF041A0B, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc2, -0.432F, -0.312F, 0.432F, 0.332F, 0.168F, 0.008F, 0xFF1A8C3C, Render3DUtil.FULL_BRIGHT);

        // Subtle phosphor scanlines
        for (float sy = -0.30F; sy <= 0.32F; sy += 0.032F) {
            Render3DUtil.drawQuadZ(pose, vc2, -0.43F, sy, 0.43F, sy + 0.008F, 0.169F, 0xFF072611, Render3DUtil.FULL_BRIGHT);
        }

        // Left half of CRT: Photo #1 dispatch telemetry text lines!
        float tx = -0.405F;
        float sc = 0.0046F;
        int dimG = 0xFF2BC95E;
        int brG = 0xFF66FF99;
        Render3DUtil.drawText3D(pose, buffers, font, "REGION   ABYSSAL RAIL", tx, 0.295F, 0.173F, sc, dimG, false, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "TRAIN ID DR-1047", tx, 0.242F, 0.173F, sc, brG, false, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "NEXT     " + truncate(ClientTrainState.getNextStationName(), 11),
                tx, 0.189F, 0.173F, sc, brG, false, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font,
                String.format(Locale.ROOT, "DIST     %dm (+%dm)", ClientTrainState.getNextStationDist(), ClientTrainState.getDistanceTraveled()),
                tx, 0.136F, 0.173F, sc, dimG, false, Render3DUtil.FULL_BRIGHT);

        int fuel = ClientTrainState.getFuel();
        int maxF = ClientTrainState.getMaxFuel();
        Render3DUtil.drawText3D(pose, buffers, font,
                String.format(Locale.ROOT, "FUEL     %d / %d", fuel, maxF),
                tx, 0.083F, 0.173F, sc, fuel <= 45 ? 0xFFFF6644 : brG, false, Render3DUtil.FULL_BRIGHT);

        String wallStr;
        int wallCol;
        if (ClientTrainState.isWallActive()) {
            wallStr = String.format(Locale.ROOT, "WALL     %.0fm (%.1fm/s)",
                    ClientTrainState.getWallDistance(), ClientTrainState.getWallSpeedBps());
            wallCol = ClientTrainState.getWallDistance() < 45.0F ? (blink ? 0xFFFF3344 : 0xFFFFCC33) : 0xFFFF77AA;
        } else if (ClientTrainState.isWallArmed()) {
            wallStr = "WALL     ARMED (WAIT)";
            wallCol = 0xFFFFD84C;
        } else {
            wallStr = "WALL     STANDBY";
            wallCol = dimG;
        }
        Render3DUtil.drawText3D(pose, buffers, font, wallStr, tx, 0.030F, 0.173F, sc, wallCol, false, Render3DUtil.FULL_BRIGHT);

        // ── Right mini live Sonar Radar embedded right inside the 3D CRT! ──
        VertexConsumer rv = Render3DUtil.solidWhite(buffers);
        float rx = 0.255F;
        float ry = 0.145F;
        float rHalf = 0.145F;
        Render3DUtil.drawQuadZ(pose, rv, rx - rHalf, ry - rHalf, rx + rHalf, ry + rHalf, 0.170F, 0xFF021006, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, rv, rx - rHalf, ry - rHalf, rx + rHalf, ry + rHalf, 0.171F, 0.007F, 0xFF28CC5B, Render3DUtil.FULL_BRIGHT);
        // Crosshairs
        Render3DUtil.drawQuadZ(pose, rv, rx - rHalf, ry - 0.002F, rx + rHalf, ry + 0.002F, 0.1715F, 0xFF0F5725, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawQuadZ(pose, rv, rx - 0.002F, ry - rHalf, rx + 0.002F, ry + rHalf, 0.1715F, 0xFF0F5725, Render3DUtil.FULL_BRIGHT);

        // Rotating sweep needle inside mini 3D radar
        float sweepDeg = ((now % 2800L) / 2800.0F) * 360.0F;
        Render3DUtil.drawNeedle(pose, rv, rx, ry, 0.173F, rHalf * 0.92F, 0.004F, sweepDeg, 0xFF33FF70, Render3DUtil.FULL_BRIGHT);

        // Live blips from SyncSonarDataPacket!
        SyncSonarDataPacket scan = ClientSonarState.getLatestScan();
        if (scan != null) {
            BlockPos origin = scan.getOrigin();
            float rad = Math.max(1.0F, scan.getScanRadius());
            for (BlipContact b : scan.getBlips()) {
                float nx = Mth.clamp((b.x() - origin.getX()) / rad, -0.92F, 0.92F);
                float nz = Mth.clamp((b.z() - origin.getZ()) / rad, -0.92F, 0.92F);
                int bCol = switch (b.type()) {
                    case HOSTILE -> 0xFFFF3333;
                    case FLARE -> 0xFFFFD84C;
                    case LOOT -> 0xFF55FF88;
                    case ORE -> 0xFFA6FF66;
                    case CLIFF -> 0xFFFF8822;
                };
                float px = rx + nx * (rHalf - 0.015F);
                float py = ry - nz * (rHalf - 0.015F);
                Render3DUtil.drawQuadZ(pose, rv, px - 0.009F, py - 0.009F, px + 0.009F, py + 0.009F, 0.174F, bCol, Render3DUtil.FULL_BRIGHT);
            }
            DiverContact div = scan.getDiver();
            if (div != null) {
                float nx = Mth.clamp((div.x() - origin.getX()) / rad, -0.90F, 0.90F);
                float nz = Mth.clamp((div.z() - origin.getZ()) / rad, -0.90F, 0.90F);
                float px = rx + nx * (rHalf - 0.015F);
                float py = ry - nz * (rHalf - 0.015F);
                Render3DUtil.drawQuadZ(pose, rv, px - 0.014F, py - 0.014F, px + 0.014F, py + 0.014F, 0.175F, 0xFF4CEEFF, Render3DUtil.FULL_BRIGHT);
            }
        }
        // Center train marker
        Render3DUtil.drawQuadZ(pose, rv, rx - 0.009F, ry - 0.009F, rx + 0.009F, ry + 0.009F, 0.176F, 0xFFFFFFFF, Render3DUtil.FULL_BRIGHT);

        // Iconic glowing green digital clock banner [HH:MM 06.12.2026] matching Photo #1!
        Render3DUtil.drawQuadZ(pose, rv, -0.415F, -0.205F, 0.415F, -0.045F, 0.170F, 0xFF072D14, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, rv, -0.415F, -0.205F, 0.415F, -0.045F, 0.171F, 0.006F, 0xFF33FF70, Render3DUtil.FULL_BRIGHT);
        long totalMin = ((now / 1000L) / 60L) % 1440L;
        long sec = (now / 1000L) % 60L;
        String clockText = String.format(Locale.ROOT, "[%02d:%02d:%02d  06.12.2026]",
                (3 + (totalMin / 60L)) % 24L, (32 + totalMin) % 60L, sec);
        Render3DUtil.drawText3D(pose, buffers, font, clockText, 0.0F, -0.088F, 0.174F,
                0.0076F, 0xFF5EFF8E, true, Render3DUtil.FULL_BRIGHT);

        // Bottom CRT status line
        String statusMsg;
        int statusCol;
        if (ClientTrainState.getGateBlockedDist() > 0 && ClientTrainState.getGateBlockedDist() <= 60) {
            statusMsg = "STOP: GATE CLOSED (" + ClientTrainState.getGateBlockedDist() + "m)!";
            statusCol = blink ? 0xFFFF4444 : 0xFFFFCC33;
        } else if (ClientTrainState.isWallActive() && ClientTrainState.getWallDistance() < 40.0F) {
            statusMsg = "ALERT: VOID WALL CLOSING!";
            statusCol = blink ? 0xFFFF3344 : 0xFFFFAA33;
        } else if (ClientTrainState.isWallArmed()) {
            statusMsg = "PUSH THROTTLE TO DEPART";
            statusCol = 0xFFFFE066;
        } else {
            statusMsg = "ALL SYSTEMS NOMINAL";
            statusCol = 0xFF4CFF7E;
        }
        Render3DUtil.drawText3D(pose, buffers, font, statusMsg, 0.0F, -0.238F, 0.174F,
                0.0052F, statusCol, true, Render3DUtil.FULL_BRIGHT);

        pose.popPose(); // end CRT
        pose.popPose(); // end facing orient
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }
}
