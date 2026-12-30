package com.weirdchronicles.service;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * R12: 轻功 (二段跳分级腾空) & 疾行 (持续疾跑自动加速 Buff) 服务端核心逻辑。
 * 纯数值计算函数保持无 Minecraft bootstrap 依赖以便 JUnit 5 直接验证。
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class WeirdMovementService {
    public static final int JIXING_SPRINT_THRESHOLD_TICKS = 30;
    public static final int QINGGONG_FALL_GRACE_TICKS = 100;

    private static final Map<UUID, Integer> SPRINT_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> AIR_JUMP_USED = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_QINGGONG_TICK = new ConcurrentHashMap<>();

    private WeirdMovementService() {}

    /**
     * Pure formula: vertical impulse for Qinggong double-jump.
     * tier 0 (walk):        0.86 (~4.5 blocks peak height)
     * tier 1 (sprint):      0.96 (~5.6 blocks peak height)
     * tier 2 (sprint-jump): 1.06 (~6.8 blocks peak height)
     */
    public static double computeQinggongVerticalVelocity(int tier) {
        int clamped = Math.max(0, Math.min(2, tier));
        return switch (clamped) {
            case 2 -> 1.06D;
            case 1 -> 0.96D;
            default -> 0.86D;
        };
    }

    /**
     * Pure formula: forward horizontal momentum boost for Qinggong double-jump.
     */
    public static double computeQinggongForwardBoost(int tier) {
        int clamped = Math.max(0, Math.min(2, tier));
        return switch (clamped) {
            case 2 -> 0.30D;
            case 1 -> 0.22D;
            default -> 0.06D;
        };
    }

    /**
     * Pure formula: classifies movement state into Qinggong tier 0/1/2.
     */
    public static int classifyQinggongTier(boolean sprinting, double currentVy, double horizSpeedSq) {
        if (!sprinting) return 0;
        if (currentVy > 0.08D || horizSpeedSq > 0.055D) return 2;
        return 1;
    }

    /**
     * Pure formula: whether continuous sprint duration qualifies for Jixing speed buff.
     */
    public static boolean shouldGrantJixingSpeed(boolean jixingEnabled, boolean sprinting, int continuousSprintTicks) {
        return jixingEnabled && sprinting && continuousSprintTicks >= JIXING_SPRINT_THRESHOLD_TICKS;
    }

    public static void performQinggongJump(ServerPlayer player, int requestedTier) {
        if (player == null || player.isSpectator() || player.getAbilities().flying) return;
        if (player.onGround() || player.isInWater() || player.onClimbable()) return;

        boolean enabled = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
            .map(d -> d.isQinggongEnabled())
            .orElse(true);
        if (!enabled) return;

        UUID id = player.getUUID();
        if (Boolean.TRUE.equals(AIR_JUMP_USED.get(id))) return;
        AIR_JUMP_USED.put(id, Boolean.TRUE);
        LAST_QINGGONG_TICK.put(id, player.level().getGameTime());

        int tier = Math.max(0, Math.min(2, requestedTier));
        double vy = computeQinggongVerticalVelocity(tier);
        double forward = computeQinggongForwardBoost(tier);

        Vec3 look = player.getLookAngle();
        double hLen = Math.hypot(look.x, look.z);
        double addX = hLen > 1.0E-4 ? (look.x / hLen) * forward : 0.0;
        double addZ = hLen > 1.0E-4 ? (look.z / hLen) * forward : 0.0;

        Vec3 cur = player.getDeltaMovement();
        player.setDeltaMovement(cur.x + addX, vy, cur.z + addZ);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.45F, 1.35F + tier * 0.1F);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();
        if (player.onGround() || player.isInWater() || player.onClimbable() || player.getAbilities().flying) {
            AIR_JUMP_USED.remove(id);
        }

        boolean jixingEnabled = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
            .map(d -> d.isJixingEnabled())
            .orElse(true);

        boolean sprinting = player.isSprinting() && !player.isSwimming() && !player.isPassenger();
        if (jixingEnabled && sprinting) {
            int ticks = SPRINT_TICKS.getOrDefault(id, 0) + 1;
            SPRINT_TICKS.put(id, ticks);
            if (shouldGrantJixingSpeed(true, true, ticks) && ticks % 10 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 45, 1, true, false, true));
            }
        } else {
            SPRINT_TICKS.remove(id);
        }
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long lastTick = LAST_QINGGONG_TICK.get(player.getUUID());
        if (lastTick == null) return;
        long elapsed = player.level().getGameTime() - lastTick;
        if (elapsed >= 0 && elapsed <= QINGGONG_FALL_GRACE_TICKS) {
            event.setDistance(Math.max(0.0F, event.getDistance() - 5.5F));
        }
    }
}
