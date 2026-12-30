package com.weirdchronicles.entity;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global >1024 HP Virtual Health System for MC 1.20.1 (RangedAttribute MAX_HEALTH caps at 1024.0).
 * R4 authoritative damage resolution:
 * - Virtual HP deduction executes in LivingDamageEvent (EventPriority.LOWEST), AFTER vanilla armor,
 *   resistance/enchantment reduction, absorption hearts, and all cancelable LivingAttack/LivingHurt checks.
 * - Eliminates premature LivingHurtEvent deduction, 0.001f and +100f hacks: non-lethal hits sync
 *   vanilla HP bar proportionally and set event amount to 0.0f; lethal hits pass exact current vanilla
 *   health so vanilla die() triggers drops, kill credit, quests, and boss bar cleanly (no discard()).
 * - Preserves persisted damaged virtual HP across chunk unload/reload.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class EntityHealthService {
    public static final double VANILLA_MAX_HEALTH_CAP = 1024.0;
    public static final String TAG_VIRTUAL_MAX_HP = "wc_virtual_max_hp";
    public static final String TAG_VIRTUAL_HP = "wc_virtual_hp";
    public static final String TAG_TOWER_HP_LOCKED = "wc_tower_hp_locked";

    public record DamageResolution(
            double newVirtualHp,
            float vanillaDamageToApply,
            float syncedVanillaHealth,
            boolean lethal
    ) {}

    private static final Map<String, Double> BASE_HIGH_HP = new LinkedHashMap<>();

    static {
        // All 32 registered entities whose original Bedrock base HP exceeds MC 1.20.1's 1024.0 cap
        BASE_HIGH_HP.put("bamboo_ghost", 2000.0);
        BASE_HIGH_HP.put("black_fox", 2500.0);
        BASE_HIGH_HP.put("black_minister", 30000.0);
        BASE_HIGH_HP.put("chain_iron_beast", 5000.0);
        BASE_HIGH_HP.put("chain_iron_man", 3500.0);
        BASE_HIGH_HP.put("cow_head_man", 20000.0);
        BASE_HIGH_HP.put("dead_tiger", 3000.0);
        BASE_HIGH_HP.put("demon_scorpion", 2000.0);
        BASE_HIGH_HP.put("demon_spider", 2000.0);
        BASE_HIGH_HP.put("demon_tree_spirit", 5000.0);
        BASE_HIGH_HP.put("disaster_fox", 40000.0);
        BASE_HIGH_HP.put("drought_demon", 35000.0);
        BASE_HIGH_HP.put("goblin", 1500.0);
        BASE_HIGH_HP.put("greed_ghost", 2000.0);
        BASE_HIGH_HP.put("horse_head_man", 20000.0);
        BASE_HIGH_HP.put("jade_ender_dragon", 1500.0);
        BASE_HIGH_HP.put("magic_bear", 2500.0);
        BASE_HIGH_HP.put("meteor_wither", 1500.0);
        BASE_HIGH_HP.put("nianshow", 3500.0);
        BASE_HIGH_HP.put("prison_wolf", 2000.0);
        BASE_HIGH_HP.put("scarecrow", 114514.0);
        BASE_HIGH_HP.put("specter", 3000.0);
        BASE_HIGH_HP.put("stele_spirit", 5000.0);
        BASE_HIGH_HP.put("taoist_lin", 25000.0);
        BASE_HIGH_HP.put("teleport_stone", 114514.0);
        BASE_HIGH_HP.put("white_minister", 25000.0);
        BASE_HIGH_HP.put("zhongkui", 1000000.0);
        BASE_HIGH_HP.put("zhongkui_s", 50000.0);
        BASE_HIGH_HP.put("zombie_green", 2000.0);
        BASE_HIGH_HP.put("zombie_qing", 1600.0);
        BASE_HIGH_HP.put("zombie_red", 2000.0);
        BASE_HIGH_HP.put("zombie_white", 2000.0);
    }

    private EntityHealthService() {}

    public static Map<String, Double> getBaseHighHpMap() {
        return Collections.unmodifiableMap(BASE_HIGH_HP);
    }

    public static boolean requiresVirtualHealth(double desiredMaxHp) {
        return desiredMaxHp > VANILLA_MAX_HEALTH_CAP;
    }

    /**
     * Pure deterministic virtual damage calculation (called directly by LivingDamageEvent & JUnit tests).
     * Guaranteed single deduction per valid hit, zero deduction on <=0 damage, exact lethal handoff.
     */
    public static DamageResolution computeVirtualDamage(double currentVirtualHp, double maxVirtualHp,
                                                        double finalDamage, float currentVanillaHealth,
                                                        float vanillaMaxHealth) {
        double safeMax = Math.max(1.0, maxVirtualHp);
        double safeCur = Math.max(0.0, Math.min(safeMax, currentVirtualHp));
        if (finalDamage <= 0.0 || !Double.isFinite(finalDamage)) {
            return new DamageResolution(safeCur, 0.0f, currentVanillaHealth, false);
        }
        double newHp = Math.max(0.0, safeCur - finalDamage);
        if (newHp <= 0.0) {
            float lethalDamage = Math.max(1.0f, currentVanillaHealth);
            return new DamageResolution(0.0, lethalDamage, 0.0f, true);
        }
        float syncedVanilla = computeSyncedVanillaHealth(newHp, safeMax, vanillaMaxHealth);
        return new DamageResolution(newHp, 0.0f, syncedVanilla, false);
    }

    /**
     * Pure deterministic virtual heal calculation capped at maxVirtualHp (called by healEntity & JUnit tests).
     */
    public static double computeVirtualHeal(double currentVirtualHp, double maxVirtualHp, double healAmount) {
        double safeMax = Math.max(1.0, maxVirtualHp);
        double safeCur = Math.max(0.0, Math.min(safeMax, currentVirtualHp));
        if (healAmount <= 0.0 || !Double.isFinite(healAmount)) {
            return safeCur;
        }
        return Math.min(safeMax, safeCur + healAmount);
    }

    /**
     * Maps live virtual HP (>0) to proportional vanilla HP bar in [1.0, vanillaMaxHealth].
     */
    public static float computeSyncedVanillaHealth(double virtualHp, double virtualMaxHp, float vanillaMaxHealth) {
        if (virtualHp <= 0.0) return 0.0f;
        double ratio = Math.max(0.0, Math.min(1.0, virtualHp / Math.max(1.0, virtualMaxHp)));
        float cap = Math.max(1.0f, vanillaMaxHealth);
        return (float) Math.max(1.0, Math.min(cap, cap * ratio));
    }

    public static double getTrueBaseMaxHealth(LivingEntity entity) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null && WeirdChroniclesMod.MOD_ID.equals(key.getNamespace())) {
            Double high = BASE_HIGH_HP.get(key.getPath());
            if (high != null) return high;
        }
        AttributeInstance attr = entity.getAttribute(Attributes.MAX_HEALTH);
        return attr != null ? attr.getBaseValue() : entity.getMaxHealth();
    }

    public static boolean isTowerHpLocked(LivingEntity entity) {
        return entity.getPersistentData().getBoolean(TAG_TOWER_HP_LOCKED);
    }

    public static boolean hasVirtualHealth(LivingEntity entity) {
        return entity.getPersistentData().contains(TAG_VIRTUAL_MAX_HP)
                && entity.getPersistentData().getDouble(TAG_VIRTUAL_MAX_HP) > VANILLA_MAX_HEALTH_CAP;
    }

    public static double getVirtualMaxHealth(LivingEntity entity) {
        if (hasVirtualHealth(entity)) {
            return entity.getPersistentData().getDouble(TAG_VIRTUAL_MAX_HP);
        }
        return entity.getMaxHealth();
    }

    public static double getVirtualHealth(LivingEntity entity) {
        if (hasVirtualHealth(entity)) {
            CompoundTag data = entity.getPersistentData();
            double maxHp = data.getDouble(TAG_VIRTUAL_MAX_HP);
            return data.contains(TAG_VIRTUAL_HP) ? data.getDouble(TAG_VIRTUAL_HP) : maxHp;
        }
        return entity.getHealth();
    }

    public static void initVirtualHealth(LivingEntity entity, double desiredMaxHp, boolean lockForTower) {
        CompoundTag data = entity.getPersistentData();
        if (lockForTower) {
            data.putBoolean(TAG_TOWER_HP_LOCKED, true);
        }
        AttributeInstance hpAttr = entity.getAttribute(Attributes.MAX_HEALTH);
        if (requiresVirtualHealth(desiredMaxHp)) {
            if (hpAttr != null) hpAttr.setBaseValue(VANILLA_MAX_HEALTH_CAP);
            data.putDouble(TAG_VIRTUAL_MAX_HP, desiredMaxHp);
            data.putDouble(TAG_VIRTUAL_HP, desiredMaxHp);
            entity.setHealth((float) VANILLA_MAX_HEALTH_CAP);
        } else {
            double clamped = Math.max(1.0, desiredMaxHp);
            if (hpAttr != null) hpAttr.setBaseValue(clamped);
            data.remove(TAG_VIRTUAL_MAX_HP);
            data.remove(TAG_VIRTUAL_HP);
            entity.setHealth((float) clamped);
        }
    }

    /**
     * Ensures >1024 base virtual health is initialized for newly spawned entities,
     * and preserves + re-syncs persisted damaged virtual HP on chunk/world reload.
     */
    public static void ensureBaseHighHealth(LivingEntity entity) {
        if (hasVirtualHealth(entity)) {
            CompoundTag data = entity.getPersistentData();
            double maxHp = data.getDouble(TAG_VIRTUAL_MAX_HP);
            double curHp = data.contains(TAG_VIRTUAL_HP) ? data.getDouble(TAG_VIRTUAL_HP) : maxHp;
            AttributeInstance hpAttr = entity.getAttribute(Attributes.MAX_HEALTH);
            if (hpAttr != null && hpAttr.getBaseValue() < VANILLA_MAX_HEALTH_CAP) {
                hpAttr.setBaseValue(VANILLA_MAX_HEALTH_CAP);
            }
            if (curHp > 0.0) {
                syncVanillaHealthBar(entity, curHp, maxHp);
            }
            return;
        }
        if (isTowerHpLocked(entity)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null || !WeirdChroniclesMod.MOD_ID.equals(key.getNamespace())) return;
        Double baseHigh = BASE_HIGH_HP.get(key.getPath());
        if (baseHigh != null && requiresVirtualHealth(baseHigh)) {
            initVirtualHealth(entity, baseHigh, false);
        }
    }

    public static void healEntity(LivingEntity entity, double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) return;
        if (hasVirtualHealth(entity)) {
            CompoundTag data = entity.getPersistentData();
            double maxHp = data.getDouble(TAG_VIRTUAL_MAX_HP);
            double curHp = data.contains(TAG_VIRTUAL_HP) ? data.getDouble(TAG_VIRTUAL_HP) : maxHp;
            double newHp = computeVirtualHeal(curHp, maxHp, amount);
            data.putDouble(TAG_VIRTUAL_HP, newHp);
            syncVanillaHealthBar(entity, newHp, maxHp);
        } else {
            entity.heal((float) amount);
        }
    }

    public static double getEffectiveHealthRatio(LivingEntity entity) {
        if (hasVirtualHealth(entity)) {
            CompoundTag data = entity.getPersistentData();
            double maxHp = Math.max(1.0, data.getDouble(TAG_VIRTUAL_MAX_HP));
            double curHp = data.contains(TAG_VIRTUAL_HP) ? data.getDouble(TAG_VIRTUAL_HP) : maxHp;
            return Math.max(0.0, Math.min(1.0, curHp / maxHp));
        }
        return Math.max(0.0, Math.min(1.0, entity.getHealth() / Math.max(1.0f, entity.getMaxHealth())));
    }

    private static void syncVanillaHealthBar(LivingEntity entity, double virtualHp, double virtualMaxHp) {
        float targetVanilla = computeSyncedVanillaHealth(virtualHp, virtualMaxHp, entity.getMaxHealth());
        entity.setHealth(targetVanilla);
    }

    /**
     * Authoritative post-mitigation virtual HP deduction.
     * Fires AFTER LivingAttackEvent, LivingHurtEvent, armor, resistance, and absorption hearts.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled()) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0.0f) return;
        if (!hasVirtualHealth(victim)) return;

        CompoundTag data = victim.getPersistentData();
        double maxHp = data.getDouble(TAG_VIRTUAL_MAX_HP);
        double curHp = data.contains(TAG_VIRTUAL_HP) ? data.getDouble(TAG_VIRTUAL_HP) : maxHp;
        // If entity survived a prior lethal hit (e.g. Totem / canceled LivingDeathEvent), resync from live vanilla HP
        if (curHp <= 0.0 && victim.getHealth() > 0.0f) {
            curHp = computeRescuedVirtualHealth(victim.getHealth(), victim.getMaxHealth(), maxHp);
        }

        DamageResolution res = computeVirtualDamage(curHp, maxHp, event.getAmount(), victim.getHealth(), victim.getMaxHealth());
        data.putDouble(TAG_VIRTUAL_HP, res.newVirtualHp());

        if (res.lethal()) {
            event.setAmount(res.vanillaDamageToApply());
        } else {
            victim.getCombatTracker().recordDamage(event.getSource(), event.getAmount());
            victim.setHealth(res.syncedVanillaHealth());
            event.setAmount(0.0f);
        }
    }

    /**
     * Pure helper to recover virtual HP proportionally when a lethal blow is canceled/saved (e.g., Totem/death protection).
     */
    public static double computeRescuedVirtualHealth(float liveVanillaHealth, float vanillaMaxHealth, double maxVirtualHp) {
        if (liveVanillaHealth <= 0.0f) return 0.0;
        double ratio = Math.max(0.0, Math.min(1.0, liveVanillaHealth / Math.max(1.0f, vanillaMaxHealth)));
        return Math.max(1.0, Math.min(maxVirtualHp, maxVirtualHp * ratio));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onLivingDeathCanceledResync(LivingDeathEvent event) {
        if (!event.isCanceled()) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !hasVirtualHealth(victim)) return;
        if (victim.getHealth() > 0.0f && getVirtualHealth(victim) <= 0.0) {
            CompoundTag data = victim.getPersistentData();
            double maxHp = data.getDouble(TAG_VIRTUAL_MAX_HP);
            double rescued = computeRescuedVirtualHealth(victim.getHealth(), victim.getMaxHealth(), maxHp);
            data.putDouble(TAG_VIRTUAL_HP, rescued);
            syncVanillaHealthBar(victim, rescued, maxHp);
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.isCanceled()) return;
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || event.getAmount() <= 0.0f) return;
        if (hasVirtualHealth(entity)) {
            healEntity(entity, event.getAmount());
            event.setCanceled(true);
        }
    }
}
