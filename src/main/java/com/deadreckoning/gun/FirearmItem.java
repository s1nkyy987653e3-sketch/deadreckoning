package com.deadreckoning.gun;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Interactive 3D modular firearm with magazine NBT, auto-reload & [R] manual reload,
 * 5 swappable attachments (installed at the Gun Workbench), recoil feedback, muzzle sparks,
 * and glowing {@link BulletEntity} tracer rounds!
 */
public class FirearmItem extends Item {
    private static final String TAG_AMMO = "LoadedAmmo";
    private static final String TAG_INIT = "GunInit";

    private final GunType gunType;

    public FirearmItem(GunType gunType, Properties properties) {
        super(properties.stacksTo(1));
        this.gunType = gunType;
    }

    public GunType getGunType() {
        return gunType;
    }

    // ── Attachment & Stat Helpers ──────────────────────────────────────────────
    public static boolean hasAttachment(ItemStack stack, GunAttachment att) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(att.getNbtKey());
    }

    public static void setAttachment(ItemStack stack, GunAttachment att, boolean installed) {
        stack.getOrCreateTag().putBoolean(att.getNbtKey(), installed);
    }

    public static int countAttachments(ItemStack stack) {
        int c = 0;
        for (GunAttachment a : GunAttachment.values()) {
            if (hasAttachment(stack, a)) c++;
        }
        return c;
    }

    public int getEffectiveMagSize(ItemStack stack) {
        int base = gunType.getMagSize();
        return hasAttachment(stack, GunAttachment.EXT_MAG) ? Math.max(base + 1, Math.round(base * 1.35F)) : base;
    }

    public float getEffectiveDamage(ItemStack stack) {
        float base = gunType.getDamagePerPellet();
        if (hasAttachment(stack, GunAttachment.HEAVY_BARREL)) base *= 1.18F;
        if (hasAttachment(stack, GunAttachment.INCENDIARY_MOD)) {
            base += (gunType.getPellets() > 1 ? 0.35F : 1.5F);
        }
        return base;
    }

    public int getEffectiveCooldown(ItemStack stack) {
        int base = gunType.getCooldownTicks();
        return hasAttachment(stack, GunAttachment.COMPENSATOR) ? Math.max(2, Math.round(base * 0.80F)) : base;
    }

    public float getEffectiveSpread(ItemStack stack) {
        float base = gunType.getSpreadDeg();
        if (hasAttachment(stack, GunAttachment.HOLO_SIGHT)) base *= 0.65F;
        return base;
    }

    public float getEffectiveSpeed(ItemStack stack) {
        float base = gunType.getBulletSpeed();
        return hasAttachment(stack, GunAttachment.HEAVY_BARREL) ? base * 1.14F : base;
    }

    public float getEffectiveRecoil(ItemStack stack) {
        float base = gunType.getRecoilDeg();
        return hasAttachment(stack, GunAttachment.COMPENSATOR) ? base * 0.72F : base;
    }

    public int getLoadedAmmo(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.getBoolean(TAG_INIT)) {
            // Freshly crafted or looted gun comes pre-loaded!
            return getEffectiveMagSize(stack);
        }
        return Math.max(0, Math.min(tag.getInt(TAG_AMMO), getEffectiveMagSize(stack)));
    }

    public void setLoadedAmmo(ItemStack stack, int count) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putBoolean(TAG_INIT, true);
        tag.putInt(TAG_AMMO, Math.max(0, Math.min(count, getEffectiveMagSize(stack))));
    }

    public static int countReserveAmmo(Player player, Item ammoItem) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammoItem)) total += s.getCount();
        }
        return total;
    }

    private static int consumeReserveAmmo(Player player, Item ammoItem, int needed) {
        if (player.isCreative()) return needed;
        int taken = 0;
        for (int i = 0; i < player.getInventory().getContainerSize() && taken < needed; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammoItem)) {
                int take = Math.min(s.getCount(), needed - taken);
                s.shrink(take);
                taken += take;
            }
        }
        return taken;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }

        int loaded = getLoadedAmmo(stack);
        if (loaded <= 0) {
            if (player instanceof ServerPlayer sp) {
                tryReload(sp, stack);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level.isClientSide) {
            // Crisp tactile upward recoil kick on the client camera!
            float kick = getEffectiveRecoil(stack);
            player.setXRot(Math.max(-90.0F, player.getXRot() - kick));
            player.setYRot(player.getYRot() + (level.random.nextFloat() - 0.5F) * kick * 0.55F);
            return InteractionResultHolder.pass(stack);
        }

        ServerLevel sl = (ServerLevel) level;
        ServerPlayer sp = (ServerPlayer) player;

        // Consume 1 round
        if (!sp.isCreative()) {
            setLoadedAmmo(stack, loaded - 1);
        }

        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle();
        float dmg = getEffectiveDamage(stack);
        float speed = getEffectiveSpeed(stack);
        float spread = getEffectiveSpread(stack);
        if (sp.isShiftKeyDown()) spread *= 0.65F; // Crouch steadies aim!
        boolean incendiary = hasAttachment(stack, GunAttachment.INCENDIARY_MOD) || gunType.isPlasma();

        for (int p = 0; p < gunType.getPellets(); p++) {
            BulletEntity bullet = new BulletEntity(sl, sp, dmg, gunType.getTracerRgb(), incendiary, gunType.isPlasma());
            Vec3 spawnPos = eye.add(look.scale(0.55D));
            bullet.setPos(spawnPos.x, spawnPos.y - 0.05D, spawnPos.z);
            bullet.shootFromRotation(sp, sp.getXRot(), sp.getYRot(), 0.0F, speed, spread);
            sl.addFreshEntity(bullet);
        }

        // Muzzle flash particles
        Vec3 muzzle = eye.add(look.scale(0.95D));
        sl.sendParticles(gunType.isPlasma() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME,
                muzzle.x, muzzle.y - 0.08D, muzzle.z, gunType.getPellets() > 1 ? 6 : 3, 0.06, 0.06, 0.06, 0.03);
        sl.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y - 0.06D, muzzle.z, 2, 0.05, 0.05, 0.05, 0.02);

        // Distinct weapon SFX
        if (gunType.isPlasma()) {
            sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.55F, 1.95F);
            sl.playSound(null, sp.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.65F, 1.65F);
        } else if (gunType == GunType.TRENCH_SHOTGUN) {
            sl.playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.45F, 1.35F);
            sl.playSound(null, sp.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 0.90F, 0.72F);
        } else {
            sl.playSound(null, sp.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.85F, gunType.getSoundPitch());
            sl.playSound(null, sp.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.30F, gunType.getSoundPitch() * 1.15F);
        }

        sp.getCooldowns().addCooldown(this, getEffectiveCooldown(stack));
        return InteractionResultHolder.pass(stack);
    }

    public boolean tryReload(ServerPlayer player, ItemStack stack) {
        int maxMag = getEffectiveMagSize(stack);
        int cur = getLoadedAmmo(stack);
        if (cur >= maxMag) {
            player.displayClientMessage(Component.literal("✓ Магазин полон (" + cur + "/" + maxMag + ")")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int needed = maxMag - cur;
        int reserve = countReserveAmmo(player, gunType.getAmmoItem());
        if (reserve <= 0 && !player.isCreative()) {
            player.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 1.4F);
            player.displayClientMessage(Component.literal("✖ Нет патронов (" + gunType.getAmmoLabelRu() + ")! Скрафтите на Оружейном верстаке.")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        int loaded = consumeReserveAmmo(player, gunType.getAmmoItem(), needed);
        setLoadedAmmo(stack, cur + loaded);
        player.getCooldowns().addCooldown(this, gunType.getReloadTicks());
        player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.65F, 1.55F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.75F, 1.25F);
        player.displayClientMessage(Component.literal("↻ Перезарядка: " + (cur + loaded) + "/" + maxMag + " (" + gunType.getAmmoLabelRu() + ")")
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int max = Math.max(1, getEffectiveMagSize(stack));
        return Math.round(13.0F * getLoadedAmmo(stack) / (float) max);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float frac = (float) getLoadedAmmo(stack) / Math.max(1, getEffectiveMagSize(stack));
        if (frac <= 0.25F) return 0xFFFF4433;
        return gunType.isPlasma() ? 0xFFCE6BFF : 0xFFFFC844;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("[" + gunType.getCategoryRu() + "]").withStyle(gunType.getChatColor(), ChatFormatting.BOLD));
        int cur = getLoadedAmmo(stack);
        int max = getEffectiveMagSize(stack);
        String dmgStr = gunType.getPellets() > 1
                ? String.format(Locale.ROOT, "%.1f×%d", getEffectiveDamage(stack), gunType.getPellets())
                : String.format(Locale.ROOT, "%.1f", getEffectiveDamage(stack));
        tooltip.add(Component.literal("Патроны: " + cur + " / " + max + "  (" + gunType.getAmmoLabelRu() + ")")
                .withStyle(cur > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED));
        tooltip.add(Component.literal(String.format(Locale.ROOT, "Урон: %s  ·  Разброс: %.1f°  ·  КД: %dт",
                dmgStr, getEffectiveSpread(stack), getEffectiveCooldown(stack))).withStyle(ChatFormatting.GRAY));
        boolean anyAtt = false;
        for (GunAttachment a : GunAttachment.values()) {
            if (hasAttachment(stack, a)) {
                if (!anyAtt) {
                    tooltip.add(Component.literal("Обвесы:").withStyle(ChatFormatting.DARK_AQUA));
                    anyAtt = true;
                }
                tooltip.add(Component.literal("  + " + a.getTitleRu()).withStyle(a.getChatColor()));
            }
        }
        tooltip.add(Component.literal("ПКМ — огонь · [R] — перезарядка · Shift — точнее").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("Обвесы ставятся на Оружейном верстаке в вагоне!").withStyle(ChatFormatting.DARK_GRAY));
    }
}
