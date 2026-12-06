package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Shared sub-voxel 3D geometry & crisp posed-text helper for our custom BlockEntityRenderers
 * (Dispatcher Cab levers, analog dials, green CRT terminal, vertical line map, lobby plaques).
 */
public final class Render3DUtil {
    public static final ResourceLocation WHITE_TEX = DeadReckoningMod.id("textures/misc/white.png");
    public static final ResourceLocation GAUGE_SPEED = DeadReckoningMod.id("textures/misc/gauge_speed.png");
    public static final ResourceLocation GAUGE_TRACTION = DeadReckoningMod.id("textures/misc/gauge_traction.png");
    public static final ResourceLocation GAUGE_BRAKE = DeadReckoningMod.id("textures/misc/gauge_brake.png");
    public static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;

    private Render3DUtil() {
    }

    /**
     * Translates to block bottom-center (0.5, 0, 0.5) and rotates around Y so that:
     * <ul>
     *   <li>{@code +Z} points out of the block's {@code facing} face (TOWARD the viewer)</li>
     *   <li>{@code +X} points to the viewer's RIGHT</li>
     *   <li>{@code +Y} points UP</li>
     * </ul>
     */
    public static void orientToFacing(PoseStack pose, Direction facing) {
        pose.translate(0.5F, 0.0F, 0.5F);
        float deg = switch (facing) {
            case SOUTH -> 0.0F;
            case EAST -> 90.0F;
            case NORTH -> 180.0F;
            case WEST -> -90.0F;
            default -> -90.0F;
        };
        pose.mulPose(Axis.YP.rotationDegrees(deg));
    }

    public static VertexConsumer solidWhite(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
    }

    public static VertexConsumer translucentWhite(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
    }

    public static VertexConsumer textured(MultiBufferSource buffers, ResourceLocation tex) {
        return buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
    }

    /**
     * Draws an axis-aligned 3D box with subtle directional face shading for rich industrial depth.
     */
    public static void drawBox(PoseStack pose, VertexConsumer vc,
                               float x0, float y0, float z0,
                               float x1, float y1, float z1,
                               int argb, int light) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();

        // Top (+Y) slightly brighter
        int tr = shade(r, 1.12F), tg = shade(g, 1.12F), tb = shade(b, 1.12F);
        quad(vc, m, n, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, tr, tg, tb, a, light, 0, 1, 0);

        // Bottom (-Y) darker
        int br = shade(r, 0.58F), bg = shade(g, 0.58F), bb = shade(b, 0.58F);
        quad(vc, m, n, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, br, bg, bb, a, light, 0, -1, 0);

        // Front (+Z) full tone
        quad(vc, m, n, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, r, g, b, a, light, 0, 0, 1);

        // Back (-Z) darker
        int kr = shade(r, 0.72F), kg = shade(g, 0.72F), kb = shade(b, 0.72F);
        quad(vc, m, n, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, kr, kg, kb, a, light, 0, 0, -1);

        // Left (-X) medium shade
        int sr = shade(r, 0.84F), sg = shade(g, 0.84F), sb = shade(b, 0.84F);
        quad(vc, m, n, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, sr, sg, sb, a, light, -1, 0, 0);

        // Right (+X) medium shade
        quad(vc, m, n, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, sr, sg, sb, a, light, 1, 0, 0);
    }

    /**
     * Draws a flat colored quad facing +Z on plane {@code z}.
     */
    public static void drawQuadZ(PoseStack pose, VertexConsumer vc,
                                 float x0, float y0, float x1, float y1, float z,
                                 int argb, int light) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        quad(vc, m, n, x0, y1, z, x0, y0, z, x1, y0, z, x1, y1, z, r, g, b, a, light, 0, 0, 1);
    }

    /**
     * Draws an upright non-mirrored textured quad facing +Z on plane {@code z}.
     */
    public static void drawTexQuadZ(PoseStack pose, VertexConsumer vc,
                                    float x0, float y0, float x1, float y1, float z,
                                    int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        vc.vertex(m, x0, y1, z).color(255, 255, 255, 255).uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
        vc.vertex(m, x0, y0, z).color(255, 255, 255, 255).uv(0.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
        vc.vertex(m, x1, y0, z).color(255, 255, 255, 255).uv(1.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
        vc.vertex(m, x1, y1, z).color(255, 255, 255, 255).uv(1.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
    }

    /**
     * Draws a crisp border frame facing +Z on plane {@code z}.
     */
    public static void drawBorderZ(PoseStack pose, VertexConsumer vc,
                                   float x0, float y0, float x1, float y1, float z, float t,
                                   int argb, int light) {
        drawQuadZ(pose, vc, x0, y1 - t, x1, y1, z, argb, light);
        drawQuadZ(pose, vc, x0, y0, x1, y0 + t, z, argb, light);
        drawQuadZ(pose, vc, x0, y0, x0 + t, y1, z, argb, light);
        drawQuadZ(pose, vc, x1 - t, y0, x1, y1, z, argb, light);
    }

    /**
     * Draws a rotated analog gauge needle centered at (cx, cy, z).
     * {@code angleDeg}: 0° = straight UP (+Y), clockwise increases positive!
     */
    public static void drawNeedle(PoseStack pose, VertexConsumer vc,
                                  float cx, float cy, float z,
                                  float length, float halfWidth, float angleDeg,
                                  int color, int light) {
        pose.pushPose();
        pose.translate(cx, cy, z);
        pose.mulPose(Axis.ZP.rotationDegrees(-angleDeg));
        drawQuadZ(pose, vc, -halfWidth, -length * 0.18F, halfWidth, length, 0.0F, color, light);
        // Center metallic cap pin
        drawQuadZ(pose, vc, -halfWidth * 2.1F, -halfWidth * 2.1F, halfWidth * 2.1F, halfWidth * 2.1F, 0.002F, 0xFFD8D0C8, light);
        pose.popPose();
    }

    /**
     * Renders razor-sharp upright posed text facing +Z.
     */
    public static void drawText3D(PoseStack pose, MultiBufferSource buffers, Font font,
                                  String text, float x, float y, float z,
                                  float scale, int rgbColor, boolean centered, int light) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, -scale, scale);
        float drawX = centered ? (-font.width(text) * 0.5F) : 0.0F;
        font.drawInBatch(
                text,
                drawX,
                0.0F,
                rgbColor,
                false,
                pose.last().pose(),
                buffers,
                Font.DisplayMode.NORMAL,
                0,
                light
        );
        pose.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             int r, int g, int b, int a, int light,
                             float nx, float ny, float nz) {
        vc.vertex(m, x0, y0, z0).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    private static int shade(int channel, float factor) {
        int v = Math.round(channel * factor);
        return Math.max(0, Math.min(255, v));
    }
}
