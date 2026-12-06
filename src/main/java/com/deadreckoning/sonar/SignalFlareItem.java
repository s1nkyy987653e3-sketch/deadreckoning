package com.deadreckoning.sonar;

import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class SignalFlareItem extends Item {
    public SignalFlareItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        PlayerRole role = PlayerRoleCapability.getRole(serverPlayer);
        if (role == PlayerRole.DISPATCHER && !serverPlayer.isCreative()) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Радиомаяк] Этот прибор предназначен для вылазок Ныряльщика."
            ).withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }

        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = serverLevel.getBlockState(clickedPos);
        String label = resolveBeaconLabel(clickedState);

        SignalFlareSavedData flareData = SignalFlareSavedData.get(serverLevel);
        flareData.addOrRefreshFlare(clickedPos, label, serverPlayer.getScoreboardName(), serverLevel.getGameTime());

        ItemStack stack = context.getItemInHand();
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        serverPlayer.getCooldowns().addCooldown(this, 10);

        // Acoustic + visual confirmation right at the beacon
        serverLevel.playSound(null, clickedPos, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.8F);
        serverLevel.playSound(null, clickedPos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
        serverLevel.sendParticles(
                ParticleTypes.END_ROD,
                clickedPos.getX() + 0.5D,
                clickedPos.getY() + 1.1D,
                clickedPos.getZ() + 0.5D,
                18,
                0.25D,
                1.5D,
                0.25D,
                0.04D
        );

        serverPlayer.sendSystemMessage(Component.literal(
                "[Радиомаяк] Метка «" + label + "» установлена ("
                        + clickedPos.getX() + ", " + clickedPos.getY() + ", " + clickedPos.getZ()
                        + "). Сигнал активен 5 мин."
        ).withStyle(ChatFormatting.GOLD));

        // Alert every Dispatcher in the same dimension with a radio beep and bearing
        for (ServerPlayer viewer : serverLevel.players()) {
            if (PlayerRoleCapability.getRole(viewer) != PlayerRole.DISPATCHER) {
                continue;
            }
            BlockPos origin = SonarScanner.resolveOrigin(serverLevel, viewer);
            int dx = clickedPos.getX() - origin.getX();
            int dz = clickedPos.getZ() - origin.getZ();
            int dist = Math.round((float) Math.sqrt(origin.distSqr(clickedPos)));
            String bearing = SonarScanner.formatBearing(dx, dz);

            viewer.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.85F);
            viewer.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.6F);
            viewer.sendSystemMessage(Component.literal(
                    "◉ [FLARE] Новый радиомаяк «" + label + "» от " + serverPlayer.getScoreboardName()
                            + " — " + dist + "м (" + bearing + ") ["
                            + clickedPos.getX() + ", " + clickedPos.getY() + ", " + clickedPos.getZ() + "]"
            ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

            // Immediately push a refreshed sonar frame to the Dispatcher
            SonarScanner.sendScanToDispatcher(serverLevel, viewer, false);
        }

        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltipComponents,
            TooltipFlag isAdvanced
    ) {
        com.deadreckoning.item.DescribedItem.appendStandard(tooltipComponents, "РАЗВЕДКА", ChatFormatting.RED,
                "Радиомаяк, который подсвечивается на сонаре Диспетчера и издаёт сигнал.",
                "ПКМ по блоку или контейнеру — закрепить метку");
    }

    private static String resolveBeaconLabel(BlockState state) {
        if (state.getBlock() instanceof com.deadreckoning.train.SupplyLockerBlock) {
            return "Шкаф снабжения";
        }
        if (state.getBlock() instanceof com.deadreckoning.train.CargoCrateBlock) {
            return "Контейнер";
        }
        if (state.is(Tags.Blocks.CHESTS)) {
            return "Ящик";
        }
        if (state.is(Tags.Blocks.BARRELS)) {
            return "Контейнер";
        }
        if (state.getBlock() instanceof ShulkerBoxBlock) {
            return "Кейс";
        }
        if (state.is(Tags.Blocks.ORES)) {
            return "Руда";
        }
        String rawName = state.getBlock().getName().getString();
        if (rawName.length() > 24) {
            return rawName.substring(0, 24);
        }
        return rawName.isEmpty() ? "Метка" : rawName;
    }
}
