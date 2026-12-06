package com.deadreckoning.client;

import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.train.CassetteDeckBlock;
import com.deadreckoning.train.CassetteDeckBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * 3D animated retro-industrial Cassette Deck renderer!
 * <ul>
 *   <li>Hinged smoked-glass front tray door swings open smoothly on insert/eject.</li>
 *   <li>3D lore cassette (with unique color stripe for tapes #01..#04) visibly slides down into the slot.</li>
 *   <li>Dual toothed magnetic tape reels continuously rotate when playing, with live amber VU meter bars!</li>
 *   <li>Exposes static {@link #renderModel} so the deck keeps animating smoothly even while the train glides!</li>
 * </ul>
 */
public class CassetteDeckRenderer implements BlockEntityRenderer<CassetteDeckBlockEntity> {
    private final Font font;

    public CassetteDeckRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CassetteDeckBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(CassetteDeckBlock.FACING);
        renderModel(facing, font, pose, buffers, packedLight);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight) {
        ClientTrainState.stepAnimation();

        int loaded = ClientTrainState.getLoadedCassetteId();
        boolean playing = ClientTrainState.isCassettePlaying() && loaded > 0;
        boolean ejecting = ClientTrainState.isAnimEjecting();
        float animSec = ClientTrainState.getCassetteAnimElapsedSec();
        int tapeId = loaded > 0 ? loaded : (ejecting && animSec < 1.05F ? ClientTrainState.getAnimCassetteId() : 0);

        // Compute hinged tray door angle (0° closed, 42° open forward) & cassette slide progress (0=out, 1=seated)
        float doorAngle = 0.0F;
        float slideIn = loaded > 0 ? 1.0F : 0.0F;
        if (!ejecting && loaded > 0 && animSec < 1.15F) {
            if (animSec < 0.25F) {
                doorAngle = easeOut(animSec / 0.25F) * 44.0F;
                slideIn = 0.0F;
            } else if (animSec < 0.82F) {
                doorAngle = 44.0F;
                slideIn = easeInOut((animSec - 0.25F) / 0.57F);
            } else {
                doorAngle = (1.0F - easeInOut((animSec - 0.82F) / 0.33F)) * 44.0F;
                slideIn = 1.0F;
            }
        } else if (ejecting && animSec < 1.05F) {
            if (animSec < 0.22F) {
                doorAngle = easeOut(animSec / 0.22F) * 44.0F;
                slideIn = 1.0F;
            } else if (animSec < 0.72F) {
                doorAngle = 44.0F;
                slideIn = 1.0F - easeInOut((animSec - 0.22F) / 0.50F);
            } else {
                doorAngle = (1.0F - easeInOut((animSec - 0.72F) / 0.33F)) * 44.0F;
                slideIn = 0.0F;
                tapeId = 0;
            }
        }

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // Rubber isolator feet
        Render3DUtil.drawBox(pose, vc, -0.42F, 0.00F, -0.36F, -0.30F, 0.04F, -0.24F, 0xFF0E1014, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.30F, 0.00F, -0.36F, 0.42F, 0.04F, -0.24F, 0xFF0E1014, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.42F, 0.00F, 0.24F, -0.30F, 0.04F, 0.36F, 0xFF0E1014, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.30F, 0.00F, 0.24F, 0.42F, 0.04F, 0.36F, 0xFF0E1014, packedLight);

        // Main heavy riveted steel desk pedestal + retro deck housing
        Render3DUtil.drawBox(pose, vc, -0.46F, 0.04F, -0.38F, 0.46F, 0.28F, 0.36F, 0xFF1A1E24, packedLight);
        // Upper brushed-steel magnetic deck body
        Render3DUtil.drawBox(pose, vc, -0.44F, 0.28F, -0.34F, 0.44F, 0.68F, 0.32F, 0xFF252A32, packedLight);
        // Dark walnut / brass side trim plates
        Render3DUtil.drawBox(pose, vc, -0.465F, 0.27F, -0.35F, -0.435F, 0.69F, 0.33F, 0xFF4A2E1A, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.435F, 0.27F, -0.35F, 0.465F, 0.69F, 0.33F, 0xFF4A2E1A, packedLight);
        // Top acoustic vent slots & carry handle bar
        for (int i = 0; i < 6; i++) {
            float vx = -0.34F + i * 0.12F;
            Render3DUtil.drawBox(pose, vc, vx, 0.68F, -0.24F, vx + 0.08F, 0.695F, -0.04F, 0xFF101317, packedLight);
        }
        Render3DUtil.drawBox(pose, vc, -0.34F, 0.68F, 0.14F, -0.30F, 0.74F, 0.18F, 0xFF7B838E, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.30F, 0.68F, 0.14F, 0.34F, 0.74F, 0.18F, 0xFF7B838E, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.34F, 0.73F, 0.14F, 0.34F, 0.76F, 0.18F, 0xFF5A616A, packedLight);

        // ── Recessed dark metallic tape bay on left half of faceplate ──
        Render3DUtil.drawQuadZ(pose, vc, -0.38F, 0.34F, 0.08F, 0.62F, 0.322F, 0xFF0B0E12, packedLight);
        Render3DUtil.drawBorderZ(pose, vc, -0.39F, 0.33F, 0.09F, 0.63F, 0.324F, 0.012F, 0xFF505762, packedLight);

        // Two steel drive spindle pins inside empty bay
        Render3DUtil.drawBox(pose, vc, -0.275F, 0.455F, 0.31F, -0.235F, 0.495F, 0.336F, 0xFFB0B8C2, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.065F, 0.455F, 0.31F, -0.025F, 0.495F, 0.336F, 0xFFB0B8C2, packedLight);
        // Subtle warm interior bay backlight when playing
        if (playing) {
            Render3DUtil.drawQuadZ(pose, vc, -0.36F, 0.36F, 0.06F, 0.60F, 0.323F, 0xFF281A0A, Render3DUtil.FULL_BRIGHT);
        }

        // ── Hinged tray door + animated 3D sliding cassette shell! ──
        pose.pushPose();
        pose.translate(-0.15F, 0.34F, 0.33F);
        pose.mulPose(Axis.XP.rotationDegrees(doorAngle)); // swings forward (+Z) around bottom hinge!

        // 3D Lore Cassette (slides down into tray pocket!)
        if (tapeId > 0) {
            LoreCassetteItem.CassetteMeta meta = LoreCassetteItem.getMeta(tapeId);
            int stripe = 0xFF000000 | meta.stripeColor();
            float slideY = Mth.lerp(slideIn, 0.34F, 0.015F);
            pose.pushPose();
            pose.translate(0.0F, slideY, -0.005F);
            // Outer charcoal polycarbonate cassette shell (thick 3D box!)
            Render3DUtil.drawBox(pose, vc, -0.205F, 0.01F, -0.018F, 0.205F, 0.245F, 0.018F, 0xFF1D2026, packedLight);
            // Cream/ivory printed paper label upper band
            Render3DUtil.drawQuadZ(pose, vc, -0.185F, 0.145F, 0.185F, 0.228F, 0.020F, 0xFFE6DEC8,
                    playing ? Render3DUtil.FULL_BRIGHT : packedLight);
            // Vibrant tape-specific identity color stripe!
            Render3DUtil.drawQuadZ(pose, vc, -0.185F, 0.120F, 0.185F, 0.147F, 0.021F, stripe, Render3DUtil.FULL_BRIGHT);
            // Tiny dark bottom magnetic read head trapezoidal notch
            Render3DUtil.drawBox(pose, vc, -0.115F, 0.005F, -0.022F, 0.115F, 0.052F, 0.022F, 0xFF121418, packedLight);
            // Clear center window cutout
            Render3DUtil.drawQuadZ(pose, vc, -0.145F, 0.070F, 0.145F, 0.116F, 0.020F, 0xFF090B0E, packedLight);

            // Compute spool radii (left depletes, right fills during playback!)
            float progress = playing
                    ? Mth.clamp(ClientTrainState.getCassettePlayTick() / (float) Math.max(1, meta.durationTicks()), 0.0F, 1.0F)
                    : 0.15F;
            float leftTapeR = Mth.lerp(progress, 0.056F, 0.032F);
            float rightTapeR = Mth.lerp(progress, 0.032F, 0.056F);
            float spin = ClientTrainState.getReelAngleDeg();

            // Magnetic dark brown tape coils behind the reels
            drawReel(pose, vc, -0.095F, 0.115F, 0.0215F, leftTapeR, 0.0F, 0xFF2D1E16, false, packedLight);
            drawReel(pose, vc, 0.095F, 0.115F, 0.0215F, rightTapeR, 0.0F, 0xFF2D1E16, false, packedLight);

            // Animated spinning white toothed hubs!
            int hubLight = playing ? Render3DUtil.FULL_BRIGHT : packedLight;
            drawReel(pose, vc, -0.095F, 0.115F, 0.0235F, 0.028F, spin, 0xFFEAEAEA, true, hubLight);
            drawReel(pose, vc, 0.095F, 0.115F, 0.0235F, 0.028F, spin * 1.18F, 0xFFEAEAEA, true, hubLight);

            // Tiny tape index text printed on cassette label
            Render3DUtil.drawText3D(pose, buffers, font, "DR-0" + tapeId, 0.0F, 0.214F, 0.023F,
                    0.0050F, 0xFF14181E, true, hubLight);
            pose.popPose();
        }

        // Outer metallic door bezel frame (open window in center so spinning reels stay clearly visible!)
        VertexConsumer vw = Render3DUtil.solidWhite(buffers);
        Render3DUtil.drawBox(pose, vw, -0.23F, 0.00F, 0.020F, 0.23F, 0.035F, 0.042F, 0xFF39404A, packedLight);
        Render3DUtil.drawBox(pose, vw, -0.23F, 0.245F, 0.020F, 0.23F, 0.280F, 0.042F, 0xFF39404A, packedLight);
        Render3DUtil.drawBox(pose, vw, -0.23F, 0.035F, 0.020F, -0.195F, 0.245F, 0.042F, 0xFF39404A, packedLight);
        Render3DUtil.drawBox(pose, vw, 0.195F, 0.035F, 0.020F, 0.23F, 0.245F, 0.042F, 0xFF39404A, packedLight);
        // Subtle smoked translucent glass glaze
        VertexConsumer vt = Render3DUtil.translucentWhite(buffers);
        Render3DUtil.drawQuadZ(pose, vt, -0.195F, 0.035F, 0.195F, 0.245F, 0.034F, 0x30A0C0CC, packedLight);
        pose.popPose();

        // ── Right half of faceplate: Dancing Amber VU Meter + Speaker Grille + PLAY/EJECT LEDs ──
        VertexConsumer v2 = Render3DUtil.solidWhite(buffers);
        // Glowing analog/LED VU meter panel
        Render3DUtil.drawBox(pose, v2, 0.13F, 0.49F, 0.315F, 0.40F, 0.62F, 0.335F, 0xFF101318, packedLight);
        Render3DUtil.drawQuadZ(pose, v2, 0.145F, 0.505F, 0.385F, 0.605F, 0.338F,
                playing ? 0xFF2B1C08 : 0xFF0A0D10, playing ? Render3DUtil.FULL_BRIGHT : packedLight);
        long now = System.currentTimeMillis();
        for (int bar = 0; bar < 7; bar++) {
            float bx0 = 0.158F + bar * 0.031F;
            float wave = playing
                    ? 0.25F + 0.72F * Math.abs(Mth.sin(now * 0.011F + bar * 1.17F) * Mth.cos(now * 0.007F - bar * 0.63F))
                    : 0.06F;
            int col = bar >= 5 ? 0xFFFF382A : (bar >= 3 ? 0xFFFFB22E : 0xFF4CFF76);
            if (!playing) col = 0xFF1E2822;
            Render3DUtil.drawQuadZ(pose, v2, bx0, 0.515F, bx0 + 0.022F, 0.515F + wave * 0.075F, 0.341F,
                    col, playing ? Render3DUtil.FULL_BRIGHT : packedLight);
        }

        // Ribbed metal speaker grille below VU meter
        Render3DUtil.drawQuadZ(pose, v2, 0.13F, 0.34F, 0.40F, 0.46F, 0.324F, 0xFF12151A, packedLight);
        for (int r = 0; r < 5; r++) {
            float ry = 0.352F + r * 0.022F;
            Render3DUtil.drawQuadZ(pose, v2, 0.145F, ry, 0.385F, ry + 0.008F, 0.327F, 0xFF3A404B, packedLight);
        }

        // Lower mechanical piano keys (PLAY / STOP / EJECT) + status LED
        boolean blink = ((now / 420L) & 1L) == 0L;
        int ledCol = playing ? (blink ? 0xFF3DFF6A : 0xFF1FA645) : (loaded > 0 ? 0xFFFFB028 : 0xFF552222);
        Render3DUtil.drawQuadZ(pose, v2, -0.40F, 0.17F, -0.35F, 0.22F, 0.365F, ledCol, Render3DUtil.FULL_BRIGHT);
        for (int k = 0; k < 4; k++) {
            float kx = -0.30F + k * 0.145F;
            boolean pressed = (k == 0 && playing) || (k == 3 && ejecting && animSec < 0.6F);
            float kz = pressed ? 0.385F : 0.415F;
            int kCol = k == 3 ? 0xFFA4332C : 0xFF69717C;
            Render3DUtil.drawBox(pose, v2, kx, 0.13F, 0.35F, kx + 0.12F, 0.22F, kz, kCol, packedLight);
        }

        String tag = playing ? ("PLAY #0" + loaded) : (loaded > 0 ? ("TAPE #0" + loaded) : "NO TAPE");
        Render3DUtil.drawText3D(pose, buffers, font, tag, 0.265F, 0.662F, 0.327F, 0.0040F,
                playing ? 0xFF5AFF88 : 0xFFD2A858, true, Render3DUtil.FULL_BRIGHT);

        pose.popPose();
    }

    private static void drawReel(PoseStack pose, VertexConsumer vc, float cx, float cy, float z,
                                 float radius, float angleDeg, int color, boolean teeth, int light) {
        pose.pushPose();
        pose.translate(cx, cy, z);
        pose.mulPose(Axis.ZP.rotationDegrees(-angleDeg));
        // Octagonal-like 2 crossed rotated squares give a crisp round silhouette at close range
        Render3DUtil.drawQuadZ(pose, vc, -radius, -radius, radius, radius, 0.0F, color, light);
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        Render3DUtil.drawQuadZ(pose, vc, -radius, -radius, radius, radius, 0.0005F, color, light);
        if (teeth) {
            // 3 dark spokes so rotation is IMMEDIATELY obvious to the human eye!
            float s = radius * 0.78F;
            float w = radius * 0.24F;
            for (int i = 0; i < 3; i++) {
                pose.pushPose();
                pose.mulPose(Axis.ZP.rotationDegrees(i * 120.0F));
                Render3DUtil.drawQuadZ(pose, vc, -w, 0.0F, w, s, 0.0012F, 0xFF14171D, light);
                pose.popPose();
            }
            float c = radius * 0.28F;
            Render3DUtil.drawQuadZ(pose, vc, -c, -c, c, c, 0.0016F, 0xFF282D36, light);
        }
        pose.popPose();
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    private static float easeInOut(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
