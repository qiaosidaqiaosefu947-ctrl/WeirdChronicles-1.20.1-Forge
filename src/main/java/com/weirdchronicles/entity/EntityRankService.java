package com.weirdchronicles.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.config.ConfigManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Manages entity cultivation rank metadata (ranks_class 0..4, ranks_level, ranks_point),
 * rank HP/damage/scale scaling (respecting ignore_ranks, ignore_scale, wc_rank_locked, and wc_tower_hp_locked),
 * and global >1024 base virtual health initialization via EntityHealthService.
 * Note: Firework 5% Nian beast trigger lives exclusively in WorldGameplayEventHandler.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class EntityRankService {
    public static final String TAG_KEY = "weird_chronicles_ranks";
    public static final String TAG_RANK_LOCKED = "wc_rank_locked";
    public static final String[] CLASS_NAMES = {"黄阶", "玄阶", "地阶", "天阶", "圣阶"};
    public static final String[] CLASS_COLORS = {"§2", "§3", "§5", "§6", "§c"};

    public static String formatRankedEntityName(int rankClass, String name, int rankLevel) {
        int c = Math.max(0, Math.min(4, rankClass));
        return CLASS_COLORS[c] + CLASS_NAMES[c] + "§f " + name + " §a" + Math.max(1, rankLevel) + "级";
    }

    private EntityRankService() {}

    public static void setEntityRanks(LivingEntity entity, int rankClass, int rankLevel, int expPoint) {
        CompoundTag root = entity.getPersistentData();
        CompoundTag tag = new CompoundTag();
        tag.putInt("class", Math.max(0, Math.min(4, rankClass)));
        tag.putInt("level", Math.max(1, rankLevel));
        tag.putInt("point", Math.max(0, expPoint));
        root.put(TAG_KEY, tag);
    }

    public static boolean hasRanks(LivingEntity entity) {
        return entity.getPersistentData().contains(TAG_KEY);
    }

    public static boolean isRankLocked(LivingEntity entity) {
        return entity.getPersistentData().getBoolean(TAG_RANK_LOCKED);
    }

    /**
     * Applies exact fixed Demon Seal Tower (ranks_class, ranks_level) and locks final max HP
     * in the exact Bedrock DimensionManager.py dim4_spawn order:
     * set_ranks(entity, rankClass, rankLevel) -> set_max_health(entity, lockedMaxHp).
     * Sets wc_rank_locked so EntityJoinLevelEvent / chunk reloads never re-roll or double-scale.
     */
    public static void applyFixedTowerRank(LivingEntity entity, int rankClass, int rankLevel,
                                           double lockedMaxHp, @Nullable Component customNameOverride) {
        int clampedClass = Math.max(0, Math.min(4, rankClass));
        int clampedLevel = Math.max(1, rankLevel);

        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        JsonObject cfg = key != null ? ConfigManager.ENTITY_CONFIG.get(key.toString()) : null;

        int basePoint = (cfg != null && cfg.has("ranks_point") && cfg.get("ranks_point").isJsonPrimitive())
                ? cfg.get("ranks_point").getAsInt()
                : Math.max(5, (clampedClass + 1) * 15);
        int finalPoint = (int) (basePoint + basePoint * clampedLevel * 0.03);

        // Apply attack damage & visual scale once if not already rank-locked
        if (!isRankLocked(entity) && clampedLevel > 1) {
            AttributeInstance dmgAttr = entity.getAttribute(Attributes.ATTACK_DAMAGE);
            if (dmgAttr != null && dmgAttr.getBaseValue() > 0.0) {
                double baseDmg = dmgAttr.getBaseValue();
                dmgAttr.setBaseValue(baseDmg + baseDmg * clampedLevel * 0.03);
            }
            if (!shouldIgnoreScale(cfg) && entity instanceof WeirdGeoEntity geo) {
                float scale = EntityBaseScaleRegistry.computeEffectiveScale(geo.getEntityIdPath(), clampedLevel, false);
                geo.setRenderScale(scale);
            }
        }

        setEntityRanks(entity, clampedClass, clampedLevel, finalPoint);
        entity.getPersistentData().putBoolean(TAG_RANK_LOCKED, true);

        // Lock exact final max HP AFTER rank setup (matches Bedrock dim4_spawn order)
        EntityHealthService.initVirtualHealth(entity, lockedMaxHp, true);

        if (customNameOverride != null) {
            entity.setCustomName(customNameOverride);
            entity.setCustomNameVisible(true);
        } else if (cfg != null && cfg.has("name") && !entity.hasCustomName() && !(entity instanceof WeirdNpcEntity)) {
            String cname = cfg.get("name").getAsString();
            entity.setCustomName(Component.literal(formatRankedEntityName(clampedClass, cname, clampedLevel)));
        }
    }

    public static boolean shouldIgnoreRanks(LivingEntity entity) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null) return false;
        JsonObject cfg = ConfigManager.ENTITY_CONFIG.get(key.toString());
        return cfg != null && cfg.has("ignore_ranks") && cfg.get("ignore_ranks").getAsBoolean();
    }

    public static boolean shouldIgnoreScale(JsonObject cfg) {
        return cfg != null && cfg.has("ignore_scale") && cfg.get("ignore_scale").getAsBoolean();
    }

    public static int getRankClass(LivingEntity entity) {
        return getEntityTier(entity);
    }

    public static int getEntityTier(LivingEntity entity) {
        if (hasRanks(entity)) {
            return entity.getPersistentData().getCompound(TAG_KEY).getInt("class");
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            JsonObject def = ConfigManager.ENTITY_CONFIG.get(key.toString());
            if (def != null && !isIgnored(def) && def.has("ranks_class")) {
                return def.get("ranks_class").getAsInt();
            }
        }
        return 0;
    }

    public static int getEntityLevel(LivingEntity entity) {
        if (hasRanks(entity)) {
            return entity.getPersistentData().getCompound(TAG_KEY).getInt("level");
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            JsonObject def = ConfigManager.ENTITY_CONFIG.get(key.toString());
            if (def != null && !isIgnored(def) && def.has("ranks_level")) {
                return parseMinLevel(def.get("ranks_level"));
            }
        }
        return 0;
    }

    public static int getExpPoint(LivingEntity entity) {
        if (shouldIgnoreRanks(entity)) return 0;
        if (hasRanks(entity)) {
            return entity.getPersistentData().getCompound(TAG_KEY).getInt("point");
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            JsonObject def = ConfigManager.ENTITY_CONFIG.get(key.toString());
            if (def != null && !isIgnored(def) && def.has("ranks_point")) {
                int basePoint = def.get("ranks_point").getAsInt();
                int level = def.has("ranks_level") ? parseMinLevel(def.get("ranks_level")) : 1;
                return (int) (basePoint + basePoint * level * 0.03);
            }
        }
        return 0;
    }

    private static boolean isIgnored(JsonObject cfg) {
        return cfg.has("ignore_ranks") && cfg.get("ignore_ranks").getAsBoolean();
    }

    private static int parseMinLevel(JsonElement lv) {
        if (lv == null) return 1;
        if (lv.isJsonArray() && lv.getAsJsonArray().size() > 0) {
            return Math.max(1, lv.getAsJsonArray().get(0).getAsInt());
        }
        if (lv.isJsonPrimitive()) {
            return Math.max(1, lv.getAsInt());
        }
        return 1;
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity living)) return;

        // Always ensure >1024 base virtual health is initialized or synced (respects tower HP lock & persisted damage)
        EntityHealthService.ensureBaseHighHealth(living);

        if (isRankLocked(living) || hasRanks(living)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(living.getType());
        if (key == null) return;
        JsonObject cfg = ConfigManager.ENTITY_CONFIG.get(key.toString());
        if (cfg == null || isIgnored(cfg)) return;
        if (!cfg.has("ranks_class") && !cfg.has("ranks_level") && !cfg.has("ranks_point")) return;

        int rankClass = cfg.has("ranks_class") ? cfg.get("ranks_class").getAsInt() : 0;
        int rankLevel = 1;
        if (cfg.has("ranks_level")) {
            JsonElement lvEl = cfg.get("ranks_level");
            if (lvEl.isJsonArray()) {
                JsonArray arr = lvEl.getAsJsonArray();
                int lo = arr.size() > 0 ? arr.get(0).getAsInt() : 1;
                int hi = arr.size() > 1 ? arr.get(1).getAsInt() : lo;
                if (hi < lo) { int tmp = lo; lo = hi; hi = tmp; }
                rankLevel = lo + (hi > lo ? sl.random.nextInt(hi - lo + 1) : 0);
            } else if (lvEl.isJsonPrimitive()) {
                rankLevel = lvEl.getAsInt();
            }
        }
        rankLevel = Math.max(1, rankLevel);

        int basePoint = cfg.has("ranks_point") && cfg.get("ranks_point").isJsonPrimitive()
                ? cfg.get("ranks_point").getAsInt()
                : Math.max(5, (rankClass + 1) * 15);
        int finalPoint = (int) (basePoint + basePoint * rankLevel * 0.03);

        // Apply Bedrock modUtils.set_ranks scaling when level > 1 (skip HP override if Demon Seal Tower locked HP)
        if (rankLevel > 1) {
            if (!EntityHealthService.isTowerHpLocked(living)) {
                double baseHp = EntityHealthService.getTrueBaseMaxHealth(living);
                double scaledHp = baseHp + baseHp * rankLevel * 0.03;
                EntityHealthService.initVirtualHealth(living, scaledHp, false);
            }
            AttributeInstance dmgAttr = living.getAttribute(Attributes.ATTACK_DAMAGE);
            if (dmgAttr != null && dmgAttr.getBaseValue() > 0.0) {
                double baseDmg = dmgAttr.getBaseValue();
                dmgAttr.setBaseValue(baseDmg + baseDmg * rankLevel * 0.03);
            }
        }

        // Apply visual rank scale (base Bedrock minecraft:scale * rank multiplier) unless ignore_scale is true
        if (rankLevel > 1 && !shouldIgnoreScale(cfg) && living instanceof WeirdGeoEntity geo) {
            float scale = EntityBaseScaleRegistry.computeEffectiveScale(geo.getEntityIdPath(), rankLevel, false);
            geo.setRenderScale(scale);
        }

        setEntityRanks(living, rankClass, rankLevel, finalPoint);

        if (cfg.has("name") && !living.hasCustomName() && !(living instanceof WeirdNpcEntity)) {
            String cname = cfg.get("name").getAsString();
            living.setCustomName(Component.literal(formatRankedEntityName(rankClass, cname, rankLevel)));
        }
    }
}
