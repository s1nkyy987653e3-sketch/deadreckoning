package com.deadreckoning.client;

import com.deadreckoning.lobby.LobbyPanelBlock;
import com.deadreckoning.lobby.LobbyPanelBlockEntity;
import com.deadreckoning.lobby.LobbyPanelType;
import com.deadreckoning.role.PlayerRole;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Renders the dramatic glowing dark-deepslate 3D monument plaques inside the Start Lobby
 * directly recreating Photo #3: massive pulsing red START display, highlighted WALL SPEED
 * buttons, green/red SETTINGS tiles, Dispatcher & Diver role badges, and RULES / INFO boards.
 */
public class LobbyPanelRenderer implements BlockEntityRenderer<LobbyPanelBlockEntity> {
    private final Font font;

    public LobbyPanelRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(LobbyPanelBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        LobbyPanelType type = be.getPanelType();
        Direction facing = be.getBlockState().getValue(LobbyPanelBlock.FACING);

        // For the 3-block-wide START button, only render the wide spanning sign from the center (z==0)
        // so all 3 blocks form one giant seamless glowing START button hitbox!
        if (type == LobbyPanelType.START && be.getBlockPos().getZ() != 0) {
            return;
        }

        long now = System.currentTimeMillis();
        float pulse = 0.85F + 0.15F * (float) Math.sin(now * 0.005D);

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        float fz = 0.515F;

        switch (type) {
            case START -> {
                // Monumental glowing crimson START board spanning 3 blocks wide × 1.45 tall (Photo #3!)
                int redGlow = packRgb(Math.round(215 * pulse), Math.round(32 * pulse), Math.round(28 * pulse));
                Render3DUtil.drawBox(pose, vc, -1.52F, -0.18F, 0.44F, 1.52F, 1.24F, 0.53F, 0xFF282022, packedLight);
                Render3DUtil.drawQuadZ(pose, vc, -1.42F, -0.08F, 1.42F, 1.14F, 0.536F, 0xFF1A0708, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawBorderZ(pose, vc, -1.44F, -0.10F, 1.44F, 1.16F, 0.540F, 0.06F, redGlow, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawText3D(pose, buffers, font, "START", 0.0F, 0.86F, 0.548F,
                        0.082F, packRgb(255, Math.round(68 * pulse), Math.round(52 * pulse)), true, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawText3D(pose, buffers, font, "[ ПКМ — НАЧАТЬ ЭКСПЕДИЦИЮ ]", 0.0F, 0.14F, 0.548F,
                        0.012F, 0xFFFFB4A2, true, Render3DUtil.FULL_BRIGHT);
            }
            case BANNER_SPEED -> {
                drawWideBanner(pose, buffers, vc, "WALL SPEED", 0xFFD9C7B0, fz);
            }
            case BANNER_SETTINGS -> {
                drawWideBanner(pose, buffers, vc, "SETTINGS", 0xFFD9C7B0, fz);
            }
            case SPEED_SLOW -> drawSpeedButton(pose, buffers, vc, "SLOW", "0.35 м/с", 0, fz);
            case SPEED_NORMAL -> drawSpeedButton(pose, buffers, vc, "NORMAL", "0.65 м/с", 1, fz);
            case SPEED_FAST -> drawSpeedButton(pose, buffers, vc, "FAST", "1.10 м/с", 2, fz);
            case SPEED_INSANE -> drawSpeedButton(pose, buffers, vc, "INSANE", "1.75 м/с", 3, fz);
            case OPEN_MENU -> {
                Render3DUtil.drawQuadZ(pose, vc, -0.44F, 0.08F, 0.44F, 0.92F, fz, 0xFF0A1D12, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawBorderZ(pose, vc, -0.44F, 0.08F, 0.44F, 0.92F, fz + 0.004F, 0.04F, 0xFF34E86E, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawText3D(pose, buffers, font, "MENU", 0.0F, 0.66F, fz + 0.010F, 0.022F, 0xFF55FF88, true, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawText3D(pose, buffers, font, "[K / ПКМ]", 0.0F, 0.34F, fz + 0.010F, 0.012F, 0xFFA8FFBE, true, Render3DUtil.FULL_BRIGHT);
            }
            case TOGGLE_PVP -> drawToggleTile(pose, buffers, vc, "PVP",
                    ClientLobbyState.isPvpEnabled() ? "ON" : "OFF", ClientLobbyState.isPvpEnabled(), fz);
            case TOGGLE_SWITCHES -> drawToggleTile(pose, buffers, vc, "SWITCHES",
                    ClientLobbyState.isSwitchesEnabled() ? "ON" : "OFF", ClientLobbyState.isSwitchesEnabled(), fz);
            case TOGGLE_TRAPS -> drawToggleTile(pose, buffers, vc, "TRAPS",
                    ClientLobbyState.isTrapsEnabled() ? "ON" : "OFF", ClientLobbyState.isTrapsEnabled(), fz);
            case CYCLE_FUEL -> {
                Render3DUtil.drawQuadZ(pose, vc, -0.46F, 0.06F, 0.46F, 0.94F, fz, 0xFF141310, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawBorderZ(pose, vc, -0.46F, 0.06F, 0.46F, 0.94F, fz + 0.004F, 0.03F, 0xFFCC9922, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawText3D(pose, buffers, font, "FUEL", 0.0F, 0.72F, fz + 0.010F, 0.017F, 0xFFD9C7B0, true, Render3DUtil.FULL_BRIGHT);
                Render3DUtil.drawText3D(pose, buffers, font, String.valueOf(ClientLobbyState.getStartFuel()),
                        0.0F, 0.40F, fz + 0.010F, 0.026F, 0xFFFFD84C, true, Render3DUtil.FULL_BRIGHT);
            }
            case ROLE_DISPATCHER -> {
                drawRolePlaque(pose, buffers, vc, "ДИСПЕТЧЕР", "Кабина поезда + CRT",
                        ClientLobbyState.getPlayersForRole(PlayerRole.DISPATCHER), 0xFF2EFF70, 0xFF082212, fz);
            }
            case ROLE_DIVER -> {
                drawRolePlaque(pose, buffers, vc, "НЫРЯЛЬЩИК", "Вылазки + трос + O2",
                        ClientLobbyState.getPlayersForRole(PlayerRole.DIVER), 0xFF42DCFF, 0xFF071E26, fz);
            }
            case RULES -> {
                drawInfoBoard(pose, buffers, vc, "RULES", new String[]{
                        "- Выберите роли (ПКМ)",
                        "- Диспетчер ведёт поезд",
                        "- Ныряльщик ищет топливо",
                        "- Держитесь за трос (60м)",
                        "- Бегите на ВОСТОК (+X)"
                }, fz);
            }
            case INFO -> {
                drawInfoBoard(pose, buffers, vc, "INFO", new String[]{
                        "Поезд: DR-1047",
                        "Стена спит до старта",
                        "движения локомотива!",
                        "Рычаги: колёсико / ПКМ",
                        "Меню: клавиша [K]"
                }, fz);
            }
        }

        pose.popPose();
    }

    private void drawWideBanner(PoseStack pose, MultiBufferSource buffers, VertexConsumer vc, String title, int fg, float fz) {
        Render3DUtil.drawQuadZ(pose, vc, -1.35F, 0.16F, 1.35F, 0.80F, fz, 0xFF141112, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc, -1.35F, 0.16F, 1.35F, 0.80F, fz + 0.004F, 0.035F, 0xFF6B5A50, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, title, 0.0F, 0.60F, fz + 0.010F, 0.030F, fg, true, Render3DUtil.FULL_BRIGHT);
    }

    private void drawSpeedButton(PoseStack pose, MultiBufferSource buffers, VertexConsumer vc,
                                 String label, String sub, int presetIndex, float fz) {
        boolean active = ClientLobbyState.getWallSpeedPreset() == presetIndex;
        int bg = active ? 0xFF3E0B09 : 0xFF16161A;
        int border = active ? 0xFFFF3A22 : 0xFF464652;
        int core = active ? 0xFFFF9838 : 0xFF4B4B55;

        // Recessed heavy glowing button tile (all quads first, then text)
        Render3DUtil.drawQuadZ(pose, vc, -0.44F, 0.06F, 0.44F, 0.84F, fz, bg, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc, -0.44F, 0.06F, 0.44F, 0.84F, fz + 0.005F, active ? 0.065F : 0.04F, border, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawQuadZ(pose, vc, -0.18F, 0.30F, 0.18F, 0.64F, fz + 0.008F, core, Render3DUtil.FULL_BRIGHT);
        if (active) {
            Render3DUtil.drawQuadZ(pose, vc, -0.10F, 0.38F, 0.10F, 0.56F, fz + 0.011F, 0xFFFFEA99, Render3DUtil.FULL_BRIGHT);
        }

        Render3DUtil.drawText3D(pose, buffers, font, label, 0.0F, 1.04F, fz + 0.008F,
                0.0155F, active ? 0xFFFF6644 : 0xFFB8B0A6, true, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, sub, 0.0F, 0.22F, fz + 0.010F,
                0.0105F, active ? 0xFFFFD8AA : 0xFF8B8B96, true, Render3DUtil.FULL_BRIGHT);
    }

    private void drawToggleTile(PoseStack pose, MultiBufferSource buffers, VertexConsumer vc,
                                String title, String value, boolean on, float fz) {
        Render3DUtil.drawQuadZ(pose, vc, -0.46F, 0.06F, 0.46F, 0.94F, fz, 0xFF111316, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc, -0.46F, 0.06F, 0.46F, 0.94F, fz + 0.004F, 0.03F,
                on ? 0xFF2ED962 : 0xFF553333, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, title, 0.0F, 0.72F, fz + 0.010F, 0.0135F, 0xFFD9C7B0, true, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, value, 0.0F, 0.40F, fz + 0.010F, 0.025F,
                on ? 0xFF4CFF7E : 0xFFFF5555, true, Render3DUtil.FULL_BRIGHT);
    }

    private void drawRolePlaque(PoseStack pose, MultiBufferSource buffers, VertexConsumer vc,
                                String title, String desc, String occupant, int accent, int bg, float fz) {
        // Sleek dark steel frame flush against the 3-block deepslate pilaster (zero floating stub cube!)
        Render3DUtil.drawBox(pose, vc, -1.10F, -0.28F, 0.48F, 1.10F, 1.28F, fz + 0.002F, 0xFF1A1E24, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawQuadZ(pose, vc, -1.04F, -0.22F, 1.04F, 1.22F, fz + 0.004F, bg, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc, -1.04F, -0.22F, 1.04F, 1.22F, fz + 0.007F, 0.045F, accent, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, title, 0.0F, 1.02F, fz + 0.013F, 0.024F, accent, true, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, desc, 0.0F, 0.68F, fz + 0.013F, 0.013F, 0xFFD0D8DE, true, Render3DUtil.FULL_BRIGHT);
        String who = occupant.length() > 18 ? occupant.substring(0, 17) + "." : occupant;
        Render3DUtil.drawText3D(pose, buffers, font, "▸ " + who, 0.0F, 0.34F, fz + 0.013F, 0.016F, 0xFFFFFFFF, true, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "[ПКМ — ВЫБРАТЬ]", 0.0F, 0.04F, fz + 0.013F, 0.0115F, 0xFFFFDD88, true, Render3DUtil.FULL_BRIGHT);
    }

    private void drawInfoBoard(PoseStack pose, MultiBufferSource buffers, VertexConsumer vc,
                               String heading, String[] lines, float fz) {
        Render3DUtil.drawQuadZ(pose, vc, -1.25F, -1.10F, 1.25F, 1.35F, fz, 0xFF120C0E, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc, -1.25F, -1.10F, 1.25F, 1.35F, fz + 0.004F, 0.045F, 0xFF882222, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, heading, 0.0F, 1.12F, fz + 0.010F, 0.040F, 0xFFFF4D44, true, Render3DUtil.FULL_BRIGHT);
        for (int i = 0; i < lines.length; i++) {
            float ly = 0.56F - i * 0.30F;
            Render3DUtil.drawText3D(pose, buffers, font, lines[i], -1.08F, ly, fz + 0.010F, 0.0165F, 0xFFE2D8D2, false, Render3DUtil.FULL_BRIGHT);
        }
    }

    private static int packRgb(int r, int g, int b) {
        return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }
}
