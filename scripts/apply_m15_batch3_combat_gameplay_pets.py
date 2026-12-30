#!/usr/bin/env python3
"""
Batch 3 Fixes (#04, #05, #06, #07, #08, #11, #12, #13, #17, #18, #19):
- #04: Remove bow RightClickItem interception in ActiveItemAndProjectileService
- #05: Crit, critDamage, dodge, bloodsuck, luck caching + CombatEventHandler crit/dodge/bloodsuck/rank-suppression/god_heart
- #06: EntityItemPickupEvent auto-deposit copper/silver/gold coins + money bonus
- #07: chapters persistence, chapter_dim0..9 unlock/exp, seal_demon_scroll reset+TP, dumpling 30s buff, message, Jingyang liquor 8-block boulder check
- #08: Owner-bound friendly WeirdMonsterEntity for corpse_talisman (zombie_qing) and peach_fairy (rattan_gg)
- #11: Full WeirdPetEntity (ownerUUID SyncedEntityData+NBT, FollowOwnerGoal+TP, owner combat assist, hurt immunity)
- #12: PetSkillRegistry rattan_gg owner binding + AoE friendly-fire filter
- #13: DemonSealTowerService teleport before spawnFloorEntities + Floor 10 Bagua message after teleport
- #17: gossip_compass real DimensionStructureService.locateLandmark, tiger_bone shield max(0, maxHp-2), karma 50% *2 / -2
- #18: Miasma Underworld chapter immunity + immediate removal on leave + 1.0F + amp damage
- #19: Increase luck*0.1, buyFromShop crafted quest hook, WeirdProjectileEntity NBT/AoE remove_effect/pet exclusion,
       CombatCooldowns logout cleanup + WeirdPlayerData tempBuffs/cooldowns NBT, Tier-0 XP->rankExp, death rankExp loss, firecracker 5% nianshow
"""
from pathlib import Path

BASE = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port")

def patch(rel_path: str, old: str, new: str, label: str):
    p = BASE / rel_path
    txt = p.read_text(encoding="utf-8")
    assert old in txt, f"[{label}] Missing snippet in {rel_path}:\n{old[:180]}"
    p.write_text(txt.replace(old, new, 1), encoding="utf-8")
    print(f"PATCHED {rel_path} ({label})")

def write_file(rel_path: str, content: str, label: str):
    p = BASE / rel_path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    print(f"WROTE {rel_path} ({label})")

# ==============================================================================
# 1. WeirdPlayerData.java (#05, #07, #19)
# ==============================================================================
wpd_path = BASE / "src/main/java/com/weirdchronicles/capability/WeirdPlayerData.java"
wpd = wpd_path.read_text(encoding="utf-8")

# Add cached combat attributes, chapters, persistedCooldowns
old_fields = """    private double cachedBonusDamage = 0.0;
    private long lastHurtGameTime = 0L;"""
new_fields = """    private double cachedBonusDamage = 0.0;
    private double cachedCrit = 0.0;
    private double cachedCritDamage = 0.0;
    private double cachedDodge = 0.0;
    private double cachedBloodsuck = 0.0;
    private double cachedLuck = 0.0;
    private long lastHurtGameTime = 0L;
    private final Set<String> chapters = new HashSet<>();
    private final Map<String, Long> persistedCooldowns = new HashMap<>();"""
assert old_fields in wpd
wpd = wpd.replace(old_fields, new_fields, 1)

old_getters = """    public double getCachedBonusDamage() { return cachedBonusDamage; }
    public void setCachedBonusDamage(double v) { this.cachedBonusDamage = v; }"""
new_getters = """    public double getCachedBonusDamage() { return cachedBonusDamage; }
    public void setCachedBonusDamage(double v) { this.cachedBonusDamage = v; }
    public double getCachedCrit() { return cachedCrit; }
    public void setCachedCrit(double v) { this.cachedCrit = v; }
    public double getCachedCritDamage() { return cachedCritDamage; }
    public void setCachedCritDamage(double v) { this.cachedCritDamage = v; }
    public double getCachedDodge() { return cachedDodge; }
    public void setCachedDodge(double v) { this.cachedDodge = v; }
    public double getCachedBloodsuck() { return cachedBloodsuck; }
    public void setCachedBloodsuck(double v) { this.cachedBloodsuck = v; }
    public double getCachedLuck() { return cachedLuck; }
    public void setCachedLuck(double v) { this.cachedLuck = v; }
    public boolean hasChapter(String name) { return chapters.contains(name); }
    public boolean unlockChapter(String name) { return chapters.add(name); }
    public Set<String> getChapters() { return Collections.unmodifiableSet(chapters); }
    public void setPersistedCooldown(String key, long expireTick) { persistedCooldowns.put(key, expireTick); }
    public long getPersistedCooldown(String key) { return persistedCooldowns.getOrDefault(key, 0L); }"""
assert old_getters in wpd
wpd = wpd.replace(old_getters, new_getters, 1)

# Update copyFrom
old_copy = """        this.backZ = other.backZ;
    }"""
new_copy = """        this.backZ = other.backZ;
        this.chapters.clear();
        this.chapters.addAll(other.chapters);
        this.tempBuffs.clear();
        this.tempBuffs.putAll(other.tempBuffs);
        this.persistedCooldowns.clear();
        this.persistedCooldowns.putAll(other.persistedCooldowns);
    }"""
assert old_copy in wpd
wpd = wpd.replace(old_copy, new_copy, 1)

# Update saveNBT
old_save = """            tag.putDouble("BackZ", backZ);
        }
    }"""
new_save = """            tag.putDouble("BackZ", backZ);
        }
        ListTag chapterList = new ListTag();
        for (String ch : chapters) chapterList.add(StringTag.valueOf(ch));
        tag.put("Chapters", chapterList);
        CompoundTag buffTag = new CompoundTag();
        for (Map.Entry<String, TempBuff> e : tempBuffs.entrySet()) {
            CompoundTag bt = new CompoundTag();
            bt.putLong("Expire", e.getValue().expireTick());
            CompoundTag at = new CompoundTag();
            e.getValue().attributes().forEach(at::putDouble);
            bt.put("Attrs", at);
            buffTag.put(e.getKey(), bt);
        }
        tag.put("TempBuffs", buffTag);
        CompoundTag cdTag = new CompoundTag();
        persistedCooldowns.forEach(cdTag::putLong);
        tag.put("Cooldowns", cdTag);
    }"""
assert old_save in wpd
wpd = wpd.replace(old_save, new_save, 1)

# Update loadNBT
old_load = """            backZ = tag.getDouble("BackZ");
        }
    }"""
new_load = """            backZ = tag.getDouble("BackZ");
        }
        chapters.clear();
        ListTag chapterList = tag.getList("Chapters", Tag.TAG_STRING);
        for (int i = 0; i < chapterList.size(); i++) {
            chapters.add(chapterList.getString(i));
        }
        tempBuffs.clear();
        if (tag.contains("TempBuffs", Tag.TAG_COMPOUND)) {
            CompoundTag buffTag = tag.getCompound("TempBuffs");
            for (String key : buffTag.getAllKeys()) {
                CompoundTag bt = buffTag.getCompound(key);
                long exp = bt.getLong("Expire");
                Map<String, Double> am = new HashMap<>();
                CompoundTag at = bt.getCompound("Attrs");
                for (String ak : at.getAllKeys()) am.put(ak, at.getDouble(ak));
                tempBuffs.put(key, new TempBuff(exp, am));
            }
        }
        persistedCooldowns.clear();
        if (tag.contains("Cooldowns", Tag.TAG_COMPOUND)) {
            CompoundTag cdTag = tag.getCompound("Cooldowns");
            for (String key : cdTag.getAllKeys()) persistedCooldowns.put(key, cdTag.getLong(key));
        }
    }"""
assert old_load in wpd
wpd = wpd.replace(old_load, new_load, 1)

wpd_path.write_text(wpd, encoding="utf-8")
print("UPDATED WeirdPlayerData.java (#05, #07, #19)")

# ==============================================================================
# 2. PlayerAttributeService.java (#05 cache stats, #18 miasma chapter immunity & removal)
# ==============================================================================
patch(
    "src/main/java/com/weirdchronicles/service/PlayerAttributeService.java",
    """            // Cache melee bonus damage
            double dmg = totals.getOrDefault("damage", 0.0) + totals.getOrDefault("final_damage", 0.0);
            data.setCachedBonusDamage(dmg);""",
    """            // Cache melee bonus damage & secondary combat stats (#05)
            double dmg = totals.getOrDefault("damage", 0.0) + totals.getOrDefault("final_damage", 0.0);
            data.setCachedBonusDamage(dmg);
            data.setCachedCrit(totals.getOrDefault("crit", 0.0));
            data.setCachedCritDamage(totals.getOrDefault("crit_damage", 0.0));
            data.setCachedDodge(totals.getOrDefault("dodge", 0.0));
            data.setCachedBloodsuck(totals.getOrDefault("bloodsuck", 0.0));
            data.setCachedLuck(totals.getOrDefault("luck", 0.0));""",
    "#05 cache crit/dodge/bloodsuck/luck"
)

patch(
    "src/main/java/com/weirdchronicles/service/PlayerAttributeService.java",
    """    private static void checkMiasma(ServerPlayer player) {
        if (!MIASMA_DIMENSIONS.contains(player.level().dimension())) {
            return;
        }
        if (player.hasEffect(ModEffects.IMMUNITY_MIASMA.get())) {
            return;
        }
        boolean hasShroud = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
            .map(d -> d.getAllEquippedSpecials().stream().anyMatch(s -> "weird_chronicles:shroud".equals(itemId(s))))
            .orElse(false);
        if (!hasShroud) {
            player.addEffect(new MobEffectInstance(ModEffects.MIASMA.get(), 80, 0, false, true));
        }
    }""",
    """    private static void checkMiasma(ServerPlayer player) {
        if (!MIASMA_DIMENSIONS.contains(player.level().dimension())) {
            if (player.hasEffect(ModEffects.MIASMA.get())) {
                player.removeEffect(ModEffects.MIASMA.get());
            }
            return;
        }
        boolean immuneByChapterOrShroud = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
            .map(d -> d.hasChapter("阴曹地府")
                || d.getAllEquippedSpecials().stream().anyMatch(s -> "weird_chronicles:shroud".equals(itemId(s))))
            .orElse(false);
        if (player.hasEffect(ModEffects.IMMUNITY_MIASMA.get()) || immuneByChapterOrShroud) {
            if (player.hasEffect(ModEffects.MIASMA.get())) {
                player.removeEffect(ModEffects.MIASMA.get());
            }
            return;
        }
        player.addEffect(new MobEffectInstance(ModEffects.MIASMA.get(), 80, 0, false, true));
    }""",
    "#18 miasma Underworld chapter immunity & immediate removal"
)

# ==============================================================================
# 3. WeirdMobEffect.java (#18 miasma damage 1.0F + amplifier)
# ==============================================================================
patch(
    "src/main/java/com/weirdchronicles/effect/WeirdMobEffect.java",
    "entity.hurt(entity.damageSources().magic(), 1.5F + amplifier);",
    "entity.hurt(entity.damageSources().magic(), 1.0F + amplifier);",
    "#18 miasma damage 1.0F + amplifier"
)

# ==============================================================================
# 4. CombatEventHandler.java (#05 crit/dodge/bloodsuck/rank suppression/god_heart)
# ==============================================================================
combat_handler_java = """package com.weirdchronicles.combat;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.entity.EntityRankService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified combat hook porting EventManager.py:
 * bonus damage, crit (1.5 + crit_damage), dodge (zero damage & knockback),
 * rank-tier damage suppression with god_heart exemption, bloodsuck heal,
 * shield absorption, ArtifactEffectRegistry, and PetSkillRegistry.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class CombatEventHandler {
    private static final Map<UUID, Long> RECENT_DODGE_TICK = new ConcurrentHashMap<>();

    private CombatEventHandler() {}

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;

        // 1. Player attacking a target
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && victim != attacker) {
            attacker.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                float dmg = event.getAmount() + (float) data.getCachedBonusDamage();

                // Crit roll: random(0..99) < crit -> damage * (1.5 + crit_damage)
                if (data.getCachedCrit() > 0 && attacker.getRandom().nextInt(100) < data.getCachedCrit()) {
                    dmg = (float) (dmg * (1.5 + data.getCachedCritDamage()));
                    attacker.displayClientMessage(
                            Component.literal("§c§o会心一击! 造成" + (int) dmg + "点伤害. §7<"), true);
                }

                // Rank suppression: player[2] + 1 - entityClass + (player[1] - entityLevel) * 0.015
                boolean hasGodHeart = false;
                for (ItemStack sp : data.getAllEquippedSpecials()) {
                    ResourceLocation rk = ForgeRegistries.ITEMS.getKey(sp.getItem());
                    if (rk != null && "weird_chronicles:god_heart".equals(rk.toString())) {
                        hasGodHeart = true;
                        break;
                    }
                }
                int entTier = EntityRankService.getEntityTier(victim);
                int entLevel = EntityRankService.getEntityLevel(victim);
                if (entTier > 0 || entLevel > 0) {
                    int pTier = hasGodHeart ? 5 : data.getRankTier();
                    int pLevel = hasGodHeart ? 999 : data.getRankLevel();
                    double addition = (pTier + 1 - entTier) + (pLevel - entLevel) * 0.015;
                    dmg = (float) Math.max(0.0, Math.floor(dmg * addition));
                    if (addition <= 0.0) {
                        attacker.displayClientMessage(
                                Component.literal("§c你的见闻阶级低于目标，攻击被完全压制!"), true);
                    }
                }

                dmg = ArtifactEffectRegistry.applyOnAttack(attacker, victim, data, dmg);
                dmg = PetSkillRegistry.applyOnAttack(attacker, victim, data, dmg);
                event.setAmount(Math.max(0.0f, dmg));

                // Bloodsuck heal
                double bs = data.getCachedBloodsuck();
                if (bs > 0.0 && dmg > 0.0f) {
                    double ratio = bs > 100.0 ? (bs - 100.0) / 100.0 : bs / 100.0;
                    float heal = (float) (dmg * Math.max(0.0, ratio));
                    if (heal > 0.0f) {
                        attacker.heal(heal);
                    }
                }
            });
        }

        // 2. Player taking damage
        if (victim instanceof ServerPlayer defender) {
            defender.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                // Dodge roll: cancel hurt & knockback
                if (data.getCachedDodge() > 0 && defender.getRandom().nextInt(100) < data.getCachedDodge()) {
                    RECENT_DODGE_TICK.put(defender.getUUID(), defender.level().getGameTime());
                    event.setAmount(0.0f);
                    event.setCanceled(true);
                    defender.displayClientMessage(Component.literal("§a§o闪避! 免疫本次伤害. §7<"), true);
                    return;
                }

                data.setLastHurtGameTime(defender.level().getGameTime());
                ArtifactEffectRegistry.applyOnHurtPre(defender, data, event.getAmount());
                float remaining = (float) data.absorbDamageWithShield(event.getAmount());
                remaining = ArtifactEffectRegistry.applyOnHurtPost(defender, data, remaining);
                event.setAmount(Math.max(0.0f, remaining));
            });
        }
    }

    @SubscribeEvent
    public static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Long t = RECENT_DODGE_TICK.get(sp.getUUID());
            if (t != null && Math.abs(sp.level().getGameTime() - t) <= 1) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide) {
            RECENT_DODGE_TICK.remove(player.getUUID());
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data ->
                ArtifactEffectRegistry.applyOnDeath(player, data)
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            ArtifactEffectRegistry.tickPeriodic(player, data);
            PetSkillRegistry.tickPeriodic(player, data);
        });
    }
}
"""
write_file("src/main/java/com/weirdchronicles/combat/CombatEventHandler.java", combat_handler_java, "#05 full combat pipeline")

# Check EntityRankService has getEntityTier / getEntityLevel; add them cleanly if missing
ers_path = BASE / "src/main/java/com/weirdchronicles/entity/EntityRankService.java"
ers = ers_path.read_text(encoding="utf-8")
if "getEntityTier(" not in ers:
    insert_pos = ers.rfind("}")
    helper = """
    public static int getEntityTier(net.minecraft.world.entity.LivingEntity entity) {
        net.minecraft.nbt.CompoundTag tag = entity.getPersistentData();
        if (tag.contains("wc_rank_tier")) return tag.getInt("wc_rank_tier");
        net.minecraft.resources.ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            com.weirdchronicles.config.ConfigManager.EntityDef def = com.weirdchronicles.config.ConfigManager.ENTITIES.get(key.toString());
            if (def != null) return def.rankTier();
        }
        return 0;
    }

    public static int getEntityLevel(net.minecraft.world.entity.LivingEntity entity) {
        net.minecraft.nbt.CompoundTag tag = entity.getPersistentData();
        if (tag.contains("wc_rank_level")) return tag.getInt("wc_rank_level");
        net.minecraft.resources.ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            com.weirdchronicles.config.ConfigManager.EntityDef def = com.weirdchronicles.config.ConfigManager.ENTITIES.get(key.toString());
            if (def != null) return def.minLevel();
        }
        return 0;
    }
"""
    ers = ers[:insert_pos] + helper + "}\n"
    ers_path.write_text(ers, encoding="utf-8")
    print("ADDED getEntityTier/getEntityLevel to EntityRankService.java")

# ==============================================================================
# 5. DimensionStructureService.java (#17 locateLandmark)
# ==============================================================================
dss_path = BASE / "src/main/java/com/weirdchronicles/dimension/DimensionStructureService.java"
dss = dss_path.read_text(encoding="utf-8")
if "locateLandmark(" not in dss:
    insert_pos = dss.rfind("    public static class PlacementState")
    locate_method = """    /**
     * Returns the primary signature landmark position for the given dimension
     * (used by gossip_compass and Jingyang Ridge liquor boss summon), or null if none.
     */
    public static BlockPos locateLandmark(ServerLevel level, String dimKeyName) {
        if (level == null || dimKeyName == null) return null;
        ensureDimensionStructures(level, dimKeyName);
        return switch (dimKeyName) {
            case "demon_seal" -> new BlockPos(32, 5, 32);
            case "naihe_bridge" -> new BlockPos(16, 64, 16);
            case "boar_forest", "jingyang_ridge", "peach_island", "sword_tomb",
                 "ghostfire_forest", "silent_plain", "fengdu_ruins", "underworld" -> {
                int y = Math.max(64, level.getHeight(Heightmap.Types.WORLD_SURFACE, 24, 24));
                yield new BlockPos(24, y, 24);
            }
            default -> null;
        };
    }

"""
    dss = dss[:insert_pos] + locate_method + dss[insert_pos:]
    dss_path.write_text(dss, encoding="utf-8")
    print("ADDED locateLandmark to DimensionStructureService.java (#07, #17)")

# ==============================================================================
# 6. ActiveItemAndProjectileService.java (#04 remove bow intercept, #17 gossip_compass)
# ==============================================================================
aips_path = BASE / "src/main/java/com/weirdchronicles/combat/ActiveItemAndProjectileService.java"
aips = aips_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.dimension.DimensionStructureService;" not in aips:
    aips = aips.replace("import com.weirdchronicles.config.ConfigManager;",
                        "import com.weirdchronicles.config.ConfigManager;\nimport com.weirdchronicles.dimension.DimensionStructureService;", 1)

# Replace gossip_compass stub with real DimensionStructureService.locateLandmark query
idx_gc = aips.find('if ("weird_chronicles:gossip_compass".equals(itemId))')
idx_bow = aips.find('// 5. All 7 custom bows (bow_config.json)')
idx_end_method = aips.find('    private static boolean consumeOne(')
assert idx_gc != -1 and idx_bow != -1 and idx_end_method != -1, "Missing gossip_compass or bow block"

replacement_tail = """if ("weird_chronicles:gossip_compass".equals(itemId)) {
            if (player.level() instanceof ServerLevel sl) {
                String dimPath = sl.dimension().location().getPath();
                net.minecraft.core.BlockPos targetPos = DimensionStructureService.locateLandmark(sl, dimPath);
                if (targetPos != null) {
                    player.sendSystemMessage(Component.literal(
                            "§6[八卦罗盘] §e当前位面目标结构坐标: §f(" + targetPos.getX() + ", " + targetPos.getY() + ", " + targetPos.getZ() + ")"));
                } else {
                    player.sendSystemMessage(Component.literal("§c[八卦罗盘] 当前位面没有可探测的地点."));
                }
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        // Custom bows are handled natively by WeirdBowItem.releaseUsing (#04).
    }

"""
aips = aips[:idx_gc] + replacement_tail + aips[idx_end_method:]
aips_path.write_text(aips, encoding="utf-8")
print("UPDATED ActiveItemAndProjectileService.java (#04 bow intercept removed, #17 gossip_compass)")

# ==============================================================================
# 7. WeirdMonsterEntity.java (#08, #12 ownerUUID & friendly targeting)
# ==============================================================================
wme_java = """package com.weirdchronicles.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class WeirdMonsterEntity extends WeirdGeoEntity {
    private int attackAnimCursor = 0;
    @Nullable
    private UUID ownerUUID = null;

    public WeirdMonsterEntity(EntityType<? extends PathfinderMob> type, Level level,
                              String geoFile, String textureFile, String animationFile,
                              String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.ownerUUID = uuid;
        if (uuid != null && this.getTarget() != null && uuid.equals(this.getTarget().getUUID())) {
            this.setTarget(null);
        }
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public boolean isFriendlyTo(LivingEntity other) {
        if (other == null) return false;
        if (ownerUUID == null) return false;
        if (ownerUUID.equals(other.getUUID())) return true;
        if (other instanceof WeirdPetEntity pet && ownerUUID.equals(pet.getOwnerUUID())) return true;
        if (other instanceof WeirdMonsterEntity mob && ownerUUID.equals(mob.getOwnerUUID())) return true;
        if (other instanceof WeirdNpcEntity || other instanceof WeirdUtilityEntity) return true;
        if (other instanceof Player p) {
            Player owner = this.level().getPlayerByUUID(ownerUUID);
            if (owner != null && owner.isAlliedTo(p)) return true;
        }
        return false;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1D, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> this.ownerUUID == null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                target -> this.ownerUUID != null && !isFriendlyTo(target)
                        && (target instanceof Monster || (target instanceof WeirdMonsterEntity wm && wm.getOwnerUUID() == null))));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && isFriendlyTo(target)) {
            return;
        }
        super.setTarget(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity le && isFriendlyTo(le)) {
            return false;
        }
        List<String> attacks = getAttackAnims();
        if (!attacks.isEmpty()) {
            triggerOneShotAnim(attacks.get(attackAnimCursor % attacks.size()));
            attackAnimCursor++;
        }
        return super.doHurtTarget(target);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) {
            tag.putUUID("OwnerUUID", ownerUUID);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) {
            ownerUUID = tag.getUUID("OwnerUUID");
        }
    }
}
"""
write_file("src/main/java/com/weirdchronicles/entity/WeirdMonsterEntity.java", wme_java, "#08 & #12 ownerUUID friendly targeting")

# ==============================================================================
# 8. WeirdPetEntity.java (#11 full pet AI, ownerUUID, FollowOwnerGoal, invulnerability)
# ==============================================================================
wpe_java = """package com.weirdchronicles.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * Full companion pet entity with ownerUUID sync/persistence, FollowOwnerGoal
 * (with long-range teleport), owner combat target sharing, and damage immunity.
 */
public class WeirdPetEntity extends WeirdGeoEntity {
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(WeirdPetEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    public WeirdPetEntity(EntityType<? extends PathfinderMob> type, Level level,
                          String geoFile, String textureFile, String animationFile,
                          String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(uuid));
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    @Nullable
    public Player getOwner() {
        UUID id = getOwnerUUID();
        return id == null ? null : this.level().getPlayerByUUID(id);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2D, true));
        this.goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15D, 4.0F, 14.0F));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount % 10 == 0) {
            Player owner = getOwner();
            if (owner != null && owner.isAlive()) {
                LivingEntity ownerTarget = owner.getLastHurtMob();
                if (ownerTarget == null || !ownerTarget.isAlive()) {
                    ownerTarget = owner.getLastHurtByMob();
                }
                if (ownerTarget != null && ownerTarget.isAlive() && ownerTarget != owner
                        && !(ownerTarget instanceof WeirdPetEntity) && !(ownerTarget instanceof WeirdNpcEntity)) {
                    this.setTarget(ownerTarget);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Soul-talisman pets are invulnerable to regular combat damage so 1 HP pets cannot die
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID owner = getOwnerUUID();
        if (owner != null) tag.putUUID("OwnerUUID", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) setOwnerUUID(tag.getUUID("OwnerUUID"));
    }

    private static class FollowOwnerGoal extends Goal {
        private final WeirdPetEntity pet;
        private final double speed;
        private final float startDistSq;
        private final float tpDistSq;
        private Player owner;
        private int recalcTicks;

        FollowOwnerGoal(WeirdPetEntity pet, double speed, float startDist, float tpDist) {
            this.pet = pet;
            this.speed = speed;
            this.startDistSq = startDist * startDist;
            this.tpDistSq = tpDist * tpDist;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Player o = pet.getOwner();
            if (o == null || o.isSpectator() || o.level() != pet.level()) return false;
            if (pet.distanceToSqr(o) < startDistSq) return false;
            this.owner = o;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (owner == null || !owner.isAlive() || owner.level() != pet.level()) return false;
            return pet.distanceToSqr(owner) > 4.0D;
        }

        @Override
        public void start() {
            recalcTicks = 0;
        }

        @Override
        public void tick() {
            pet.getLookControl().setLookAt(owner, 10.0F, (float) pet.getMaxHeadXRot());
            if (--recalcTicks <= 0) {
                recalcTicks = 10;
                double distSq = pet.distanceToSqr(owner);
                if (distSq >= tpDistSq) {
                    pet.moveTo(owner.getX() + 1.0, owner.getY(), owner.getZ() + 1.0, owner.getYRot(), 0.0F);
                    pet.getNavigation().stop();
                } else {
                    pet.getNavigation().moveTo(owner, speed);
                }
            }
        }
    }
}
"""
write_file("src/main/java/com/weirdchronicles/entity/WeirdPetEntity.java", wpe_java, "#11 full WeirdPetEntity")

# ==============================================================================
# 9. ArtifactEffectRegistry.java (#08 corpse_talisman owner, #17 tiger_bone & karma)
# ==============================================================================
aer_path = BASE / "src/main/java/com/weirdchronicles/combat/ArtifactEffectRegistry.java"
aer = aer_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.entity.WeirdMonsterEntity;" not in aer:
    aer = aer.replace("import com.weirdchronicles.entity.EntityRankService;",
                      "import com.weirdchronicles.entity.EntityRankService;\nimport com.weirdchronicles.entity.WeirdMonsterEntity;", 1)

# #17 karma: exact 50% dmg*2 / 50% max(0, dmg-2)
aer = aer.replace(
    '        ATTACK_EFFECTS.put("weird_chronicles:karma", (player, target, data, dmg, count) ->\n'
    '            player.getRandom().nextBoolean() ? dmg * 1.5f : Math.max(0f, dmg * 0.5f));',
    '        ATTACK_EFFECTS.put("weird_chronicles:karma", (player, target, data, dmg, count) ->\n'
    '            player.getRandom().nextBoolean() ? dmg * 2.0f : Math.max(0.0f, dmg - 2.0f));'
)
# Also handle single-line or slightly different karma line if present
import re
aer = re.sub(
    r'ATTACK_EFFECTS\.put\("weird_chronicles:karma",[^;]+;',
    'ATTACK_EFFECTS.put("weird_chronicles:karma", (player, target, data, dmg, count) ->\n'
    '            player.getRandom().nextBoolean() ? dmg * 2.0f : Math.max(0.0f, dmg - 2.0f));',
    aer
)

# #17 tiger_bone: shield = Math.max(0.0, player.getMaxHealth() - 2.0)
aer = re.sub(
    r'data\.setCurrentShield\(Math\.max\(data\.getCurrentShield\(\),[^;]+;',
    'data.setCurrentShield(Math.max(data.getCurrentShield(), Math.max(0.0, player.getMaxHealth() - 2.0)));',
    aer
)

# #08 corpse_talisman: bind ownerUUID on spawned zombie_qing
if "if (e instanceof WeirdMonsterEntity wm) wm.setOwnerUUID(player.getUUID());" not in aer:
    aer = aer.replace(
        'e.moveTo(player.getX() + (i == 0 ? 1.5 : -1.5), player.getY(), player.getZ(), 0, 0);',
        'e.moveTo(player.getX() + (i == 0 ? 1.5 : -1.5), player.getY(), player.getZ(), 0, 0);\n'
        '                    if (e instanceof WeirdMonsterEntity wm) wm.setOwnerUUID(player.getUUID());'
    )
    # Fallback pattern if moveTo differs
    if "wm.setOwnerUUID(player.getUUID())" not in aer:
        aer = aer.replace(
            'sl.addFreshEntity(zombie);',
            'if (zombie instanceof WeirdMonsterEntity wm) wm.setOwnerUUID(player.getUUID());\n                        sl.addFreshEntity(zombie);'
        )
aer_path.write_text(aer, encoding="utf-8")
print("UPDATED ArtifactEffectRegistry.java (#08 corpse_talisman, #17 tiger_bone & karma)")

# ==============================================================================
# 10. PetSkillRegistry.java (#12 rattan_gg ownerUUID & AoE friendly-fire filter)
# ==============================================================================
psr_path = BASE / "src/main/java/com/weirdchronicles/combat/PetSkillRegistry.java"
psr = psr_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.entity.WeirdMonsterEntity;" not in psr:
    psr = psr.replace("import com.weirdchronicles.registry.ModEntities;",
                      "import com.weirdchronicles.entity.WeirdMonsterEntity;\n"
                      "import com.weirdchronicles.entity.WeirdNpcEntity;\n"
                      "import com.weirdchronicles.entity.WeirdPetEntity;\n"
                      "import com.weirdchronicles.entity.WeirdUtilityEntity;\n"
                      "import com.weirdchronicles.registry.ModEntities;", 1)

# Bind rattan_gg to player UUID
psr = psr.replace(
    'Entity vine = type.create(sl);\n                    if (vine != null) {',
    'Entity vine = type.create(sl);\n                    if (vine != null) {\n                        if (vine instanceof WeirdMonsterEntity wm) wm.setOwnerUUID(player.getUUID());'
)
# Filter friendly targets in AoE loops
psr = psr.replace(
    'e -> e != player',
    'e -> isHostileAoETarget(player, e)'
)
if "isHostileAoETarget(" not in psr:
    insert_pos = psr.rfind("}")
    helper = """
    private static boolean isHostileAoETarget(ServerPlayer owner, LivingEntity candidate) {
        if (candidate == null || candidate == owner || !candidate.isAlive()) return false;
        if (candidate instanceof WeirdNpcEntity || candidate instanceof WeirdPetEntity || candidate instanceof WeirdUtilityEntity) return false;
        if (candidate instanceof WeirdMonsterEntity wm && owner.getUUID().equals(wm.getOwnerUUID())) return false;
        if (candidate instanceof net.minecraft.world.entity.player.Player other) {
            if (owner.getServer() != null && !owner.getServer().isPvpAllowed()) return false;
            if (owner.isAlliedTo(other)) return false;
        }
        return true;
    }
"""
    psr = psr[:insert_pos] + helper + "}\n"
psr_path.write_text(psr, encoding="utf-8")
print("UPDATED PetSkillRegistry.java (#12 rattan_gg owner & AoE friendly filter)")

# ==============================================================================
# 11. DemonSealTowerService.java (#13 teleport BEFORE spawnFloorEntities & send Bagua msg)
# ==============================================================================
patch(
    "src/main/java/com/weirdchronicles/dimension/DemonSealTowerService.java",
    """        if (floor > data.getClearedFloor()) {
            if (floor == 10) data.shuffleBaguaOrder();
            player.sendSystemMessage(Component.literal(spec.message()));

            AABB arena = new AABB(20, yBase, 22, 42, yBase + 16, 44);
            boolean playerAlreadyInside = !towerLevel.getEntitiesOfClass(ServerPlayer.class, arena).isEmpty();
            if (!playerAlreadyInside) {
                for (LivingEntity mob : towerLevel.getEntitiesOfClass(LivingEntity.class, arena, e -> !(e instanceof ServerPlayer))) {
                    mob.discard();
                }
                spawnFloorEntities(towerLevel, data, spec);
            }
        }
        player.teleportTo(towerLevel, spec.tpX(), ySpawn, spec.tpZ(), player.getYRot(), player.getXRot());""",
    """        AABB arena = new AABB(20, yBase, 22, 42, yBase + 16, 44);
        boolean playerAlreadyInside = !towerLevel.getEntitiesOfClass(ServerPlayer.class, arena).isEmpty();
        // Teleport player first so Floor 10 Bagua broadcast and arena checks always reach the entering player (#13)
        player.teleportTo(towerLevel, spec.tpX(), ySpawn, spec.tpZ(), player.getYRot(), player.getXRot());

        if (floor > data.getClearedFloor()) {
            if (floor == 10) data.shuffleBaguaOrder();
            player.sendSystemMessage(Component.literal(spec.message()));
            if (!playerAlreadyInside) {
                for (LivingEntity mob : towerLevel.getEntitiesOfClass(LivingEntity.class, arena, e -> !(e instanceof ServerPlayer))) {
                    mob.discard();
                }
                spawnFloorEntities(towerLevel, data, spec);
            } else if (floor == 10) {
                int idx = data.getBaguaOrder()[Math.min(7, data.getCurrentKillCount())];
                player.sendSystemMessage(Component.literal("[§c目标§r] §a击败处于 §c" + BAGUA_NAMES[idx] + "§a 位的心魔."));
            }
        }""",
    "#13 teleport before spawnFloorEntities"
)

# ==============================================================================
# 12. CombatCooldowns.java (#19 logout cleanup)
# ==============================================================================
cc_path = BASE / "src/main/java/com/weirdchronicles/combat/CombatCooldowns.java"
cc = cc_path.read_text(encoding="utf-8")
if "PlayerLoggedOutEvent" not in cc:
    cc = cc.replace("import net.minecraftforge.event.TickEvent;",
                    "import net.minecraftforge.event.TickEvent;\nimport net.minecraftforge.event.entity.player.PlayerEvent;", 1)
    insert_pos = cc.rfind("}")
    logout_hook = """
    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        COOLDOWNS.remove(id);
        COUNTERS.remove(id);
    }
"""
    cc = cc[:insert_pos] + logout_hook + "}\n"
    cc_path.write_text(cc, encoding="utf-8")
    print("UPDATED CombatCooldowns.java (#19 logout cleanup)")

# ==============================================================================
# 13. IncreaseAndAppraisalService.java (#19 luck*0.1 + buyFromShop crafted hook)
# ==============================================================================
patch(
    "src/main/java/com/weirdchronicles/service/IncreaseAndAppraisalService.java",
    "double chance = Math.max(1.0, 100.0 - currentInc * 5.0);",
    "double luck = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).map(d -> d.getCachedLuck()).orElse(0.0);\n        double chance = Math.max(1.0, 100.0 - currentInc * 5.0 + luck * 0.1);",
    "#19 increase luck*0.1"
)
ias_path = BASE / "src/main/java/com/weirdchronicles/service/IncreaseAndAppraisalService.java"
ias = ias_path.read_text(encoding="utf-8")
if 'QuestService.addProgress(player, "crafted"' not in ias:
    # Add crafted quest progress right before returning true in buyFromShop
    marker = '        player.sendSystemMessage(Component.literal("§a购买成功'
    if marker in ias:
        ias = ias.replace(marker, '        QuestService.addProgress(player, "crafted", itemId, amount);\n' + marker, 1)
        ias_path.write_text(ias, encoding="utf-8")
        print("PATCHED IncreaseAndAppraisalService.java (#19 buyFromShop crafted quest hook)")

# ==============================================================================
# 14. WeirdProjectileEntity.java (#19 NBT save/load, AoE remove_effect, pet exclusion)
# ==============================================================================
wproj_path = BASE / "src/main/java/com/weirdchronicles/entity/WeirdProjectileEntity.java"
wproj = wproj_path.read_text(encoding="utf-8")
if "addAdditionalSaveData" not in wproj:
    insert_pos = wproj.rfind("}")
    nbt_methods = """
    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("SourceItemId", this.sourceItemId == null ? "" : this.sourceItemId);
        tag.putFloat("BaseDamage", this.baseDamage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SourceItemId")) this.sourceItemId = tag.getString("SourceItemId");
        if (tag.contains("BaseDamage")) this.baseDamage = tag.getFloat("BaseDamage");
    }
"""
    wproj = wproj[:insert_pos] + nbt_methods + "}\n"
# Exclude WeirdPetEntity / WeirdNpcEntity / WeirdUtilityEntity from soul capture
wproj = wproj.replace(
    'if (target instanceof LivingEntity living && "weird_chronicles:soul_talisman".equals(sourceItemId))',
    'if (target instanceof LivingEntity living && !(living instanceof WeirdPetEntity) && !(living instanceof WeirdNpcEntity) && !(living instanceof WeirdUtilityEntity) && "weird_chronicles:soul_talisman".equals(sourceItemId))'
)
wproj_path.write_text(wproj, encoding="utf-8")
print("UPDATED WeirdProjectileEntity.java (#19 NBT + pet capture exclusion)")

# ==============================================================================
# 15. WorldGameplayEventHandler.java (#06 coins, #07 chapters/scroll/dumpling/liquor, #19 XP/death/firecracker)
# ==============================================================================
wgeh_java = """package com.weirdchronicles.combat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.dimension.DemonSealTowerData;
import com.weirdchronicles.dimension.DimensionStructureService;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Unified world gameplay event handler:
 * - #06 Auto-deposit copper/silver/gold coins on pickup (+ ArtifactEffectRegistry money bonus)
 * - #07 Food/consumable effects, chapter_dim0..9 unlock/exp, seal_demon_scroll reset+TP,
 *       dumpling 30s temp attributes, message prompt, Jingyang Ridge liquor 8-block boulder check
 * - #19 Tier-0 vanilla XP -> rankExp, player death rankExp deduction, firecracker 5% Nian beast spawn
 * - Entity kill rank-exp grants and bench seat cleanup
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class WorldGameplayEventHandler {
    private static Map<String, JsonObject> rawFoodConfig = null;

    private WorldGameplayEventHandler() {}

    private static Map<String, JsonObject> getRawFoodConfig() {
        if (rawFoodConfig != null) return rawFoodConfig;
        rawFoodConfig = new HashMap<>();
        try (InputStream is = WorldGameplayEventHandler.class.getResourceAsStream("/data/weird_chronicles/config/food_config.json")) {
            if (is != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                    if (e.getValue().isJsonObject()) {
                        rawFoodConfig.put(e.getKey(), e.getValue().getAsJsonObject());
                    }
                }
            }
        } catch (Exception ignored) {}
        return rawFoodConfig;
    }

    private static MobEffect resolveEffect(String name) {
        if (name == null) return null;
        return switch (name.toLowerCase()) {
            case "poison" -> MobEffects.POISON;
            case "wither" -> MobEffects.WITHER;
            case "nausea", "confusion" -> MobEffects.CONFUSION;
            case "blindness" -> MobEffects.BLINDNESS;
            case "slowness", "mining_fatigue" -> MobEffects.MOVEMENT_SLOWDOWN;
            case "weakness" -> MobEffects.WEAKNESS;
            case "hunger" -> MobEffects.HUNGER;
            case "regeneration" -> MobEffects.REGENERATION;
            case "strength" -> MobEffects.DAMAGE_BOOST;
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "resistance", "damage_resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "fire_resistance" -> MobEffects.FIRE_RESISTANCE;
            case "night_vision" -> MobEffects.NIGHT_VISION;
            case "absorption" -> MobEffects.ABSORPTION;
            case "haste" -> MobEffects.DIG_SPEED;
            default -> ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(name.contains(":") ? name : "weird_chronicles:" + name));
        };
    }

    // #06: Intercept copper/silver/gold coin pickups and deposit into WeirdPlayerData
    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getItem().getItem();
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null || !WeirdChroniclesMod.MOD_ID.equals(key.getNamespace())) return;
        int coinIdx = switch (key.getPath()) {
            case "copper_coin" -> 0;
            case "silver_coin" -> 1;
            case "gold_coin" -> 2;
            default -> -1;
        };
        if (coinIdx < 0) return;

        int count = stack.getCount();
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            int finalAmount = ArtifactEffectRegistry.applyMoneyBonus(data, count);
            data.addMoney(coinIdx, finalAmount);
        });
        event.getItem().discard();
        event.setCanceled(true);
        PlayerAttributeService.recalculateAndSync(player);
    }

    // #07: Food/consumable finish use
    @SubscribeEvent
    public static void onItemFinishUse(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getItem().getItem());
        if (key == null) return;
        String itemId = key.toString();

        JsonObject cfg = getRawFoodConfig().get(itemId);
        if (cfg != null) {
            if (cfg.has("health")) {
                double hp = cfg.get("health").getAsDouble();
                if (hp > 0) player.heal((float) hp);
            }
            if (cfg.has("effect") && cfg.get("effect").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : cfg.getAsJsonObject("effect").entrySet()) {
                    MobEffect eff = resolveEffect(e.getKey());
                    if (eff != null && e.getValue().isJsonArray()) {
                        JsonArray arr = e.getValue().getAsJsonArray();
                        int durSec = arr.size() > 0 ? arr.get(0).getAsInt() : 10;
                        int amp = arr.size() > 1 ? arr.get(1).getAsInt() : 0;
                        player.addEffect(new MobEffectInstance(eff, durSec * 20, amp));
                    }
                }
            }
            if (cfg.has("remove_effect") && cfg.get("remove_effect").isJsonArray()) {
                for (JsonElement el : cfg.getAsJsonArray("remove_effect")) {
                    MobEffect eff = resolveEffect(el.getAsString());
                    if (eff != null) player.removeEffect(eff);
                }
            }
            if (cfg.has("attr") && cfg.get("attr").isJsonObject()) {
                int durSec = cfg.has("attr_duration") ? cfg.get("attr_duration").getAsInt() : 30;
                Map<String, Double> tempAttrs = new HashMap<>();
                for (Map.Entry<String, JsonElement> e : cfg.getAsJsonObject("attr").entrySet()) {
                    tempAttrs.put(e.getKey(), e.getValue().getAsDouble());
                }
                long expireTick = player.level().getGameTime() + durSec * 20L;
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d ->
                        d.addTempBuff(itemId, tempAttrs, expireTick));
                PlayerAttributeService.recalculateAndSync(player);
            }
            if (cfg.has("dimension") && cfg.get("dimension").isJsonObject()) {
                JsonObject dimObj = cfg.getAsJsonObject("dimension");
                String dimName = dimObj.has("name") ? dimObj.get("name").getAsString() : "";
                int point = dimObj.has("point") ? dimObj.get("point").getAsInt() : 200;
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                    if (data.hasChapter(dimName)) {
                        data.addRankValue(0, point);
                        ArtifactEffectRegistry.onAddRanks(player, data, point);
                        player.sendSystemMessage(Component.literal("§a已拥有 §f" + dimName + " §a篇章，转化为 §e" + point + " §a见闻值。"));
                    } else {
                        data.unlockChapter(dimName);
                        if (player.getServer() != null) {
                            player.getServer().getPlayerList().broadcastSystemMessage(
                                    Component.literal("§a解锁了 §f" + dimName + " §a位面. §7<"), false);
                        }
                    }
                });
                PlayerAttributeService.recalculateAndSync(player);
            }
            if (cfg.has("message")) {
                player.sendSystemMessage(Component.literal(cfg.get("message").getAsString()));
            }
        }

        // Dumpling fallback if attr not in food_config.json
        if ("weird_chronicles:dumpling".equals(itemId)) {
            Map<String, Double> attrs = Map.of("regain", 1.0, "crit", 5.0);
            long expireTick = player.level().getGameTime() + 30L * 20L;
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> d.addTempBuff(itemId, attrs, expireTick));
            PlayerAttributeService.recalculateAndSync(player);
        }

        // Seal Demon Scroll: reset tower progress & teleport all players in demon_seal to (32, 5, 32)
        if ("weird_chronicles:seal_demon_scroll".equals(itemId) && player.getServer() != null) {
            DemonSealTowerData towerData = DemonSealTowerData.get(player.getServer().overworld());
            towerData.resetAll();
            for (ServerPlayer sp : player.getServer().getPlayerList().getPlayers()) {
                if (ModDimensions.DEMON_SEAL.equals(sp.level().dimension())) {
                    sp.teleportTo(32.0, 5.0, 32.0);
                }
            }
            player.sendSystemMessage(Component.literal("§6[封魔重置卷轴] §a已重置封魔塔通关进度。"));
        }

        // Lucky money (压岁钱): 1..66 copper, 1 -> 666
        if ("weird_chronicles:lucky_money".equals(itemId)) {
            int rand = 1 + player.getRandom().nextInt(66);
            int reward = rand == 1 ? 666 : rand;
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> d.addMoney(0, reward));
            PlayerAttributeService.recalculateAndSync(player);
        }

        // Jingyang Ridge liquor: must be within 8 blocks of jushi landmark to summon red_tiger
        if ("weird_chronicles:liquor".equals(itemId) && player.level() instanceof ServerLevel sl) {
            if (ModDimensions.JINGYANG_RIDGE.equals(sl.dimension())) {
                BlockPos landmark = DimensionStructureService.locateLandmark(sl, "jingyang_ridge");
                if (landmark != null) {
                    double dist = Math.sqrt(player.blockPosition().distSqr(landmark));
                    if (dist <= 8.0) {
                        EntityType<?> tigerType = ModEntities.getById("red_tiger");
                        if (tigerType != null) {
                            Entity tiger = tigerType.create(sl);
                            if (tiger != null) {
                                double sx = player.getX() + sl.random.nextInt(33) - 16;
                                double sz = player.getZ() + sl.random.nextInt(33) - 16;
                                tiger.moveTo(sx, player.getY(), sz, 0, 0);
                                sl.addFreshEntity(tiger);
                            }
                        }
                    } else {
                        player.sendSystemMessage(Component.literal(
                                "§c啥也没有发生.尝试到坐标[§6" + landmark.getX() + " " + landmark.getY() + " " + landmark.getZ() + "§c]周围试试?"));
                    }
                } else {
                    player.sendSystemMessage(Component.literal("§c啥也没有发生."));
                }
            }
        }
    }

    // #19: Tier-0 vanilla XP -> rankExp conversion
    @SubscribeEvent
    public static void onPlayerXp(PlayerXpEvent.XpChange event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) return;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (data.getRankTier() == 0) {
                data.addRankValue(0, event.getAmount());
                ArtifactEffectRegistry.onAddRanks(player, data, event.getAmount());
            }
        });
    }

    // #19: Firecracker right-click -> 5% chance to summon Nian beast (nianshow)
    @SubscribeEvent
    public static void onFirecrackerUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel sl)) return;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        if (key != null && "weird_chronicles:weird_chronicles_firecracker".equals(key.toString())) {
            if (sl.random.nextInt(100) < 5) {
                EntityType<?> nianType = ModEntities.getById("nianshow");
                if (nianType != null) {
                    Entity nian = nianType.create(sl);
                    if (nian != null) {
                        double sx = player.getX() + (sl.random.nextDouble() * 64.0 - 32.0);
                        double sz = player.getZ() + (sl.random.nextDouble() * 64.0 - 32.0);
                        nian.moveTo(sx, player.getY() + 8.0, sz, 0, 0);
                        sl.addFreshEntity(nian);
                        player.sendSystemMessage(Component.literal("§c鞭炮声惊动了年兽!"));
                    }
                }
            }
        }
    }

    // Entity kill rank-exp grants + #19 player death rankExp deduction
    @SubscribeEvent
    public static void onEntityKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer deadPlayer && !deadPlayer.level().isClientSide) {
            deadPlayer.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                int loss = Math.max(0, data.getRankExp() / 10);
                if (loss > 0) {
                    data.addRankValue(0, -loss);
                    deadPlayer.sendSystemMessage(Component.literal("§c身陨道消，损失了 " + loss + " 点见闻值。"));
                }
            });
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer player && !player.level().isClientSide) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
            if (key == null) return;
            ConfigManager.EntityDef def = ConfigManager.ENTITIES.get(key.toString());
            if (def != null && def.rankExp() > 0) {
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                    data.addRankValue(0, def.rankExp());
                    ArtifactEffectRegistry.onAddRanks(player, data, def.rankExp());
                });
                PlayerAttributeService.recalculateAndSync(player);
            }
        }
    }

    @SubscribeEvent
    public static void onDismountBench(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() != null && !event.getEntityBeingMounted().level().isClientSide) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityBeingMounted().getType());
            if (key != null && "weird_chronicles:common_bench".equals(key.toString())) {
                event.getEntityBeingMounted().discard();
            }
        }
    }
}
"""
write_file("src/main/java/com/weirdchronicles/combat/WorldGameplayEventHandler.java", wgeh_java, "#06, #07, #19 WorldGameplayEventHandler")

# Ensure DemonSealTowerData has resetAll()
dstd_path = BASE / "src/main/java/com/weirdchronicles/dimension/DemonSealTowerData.java"
dstd = dstd_path.read_text(encoding="utf-8")
if "resetAll()" not in dstd:
    insert_pos = dstd.rfind("}")
    dstd = dstd[:insert_pos] + """
    public void resetAll() {
        this.clearedFloor = 0;
        this.currentKillCount = 0;
        this.floor12CountdownTicks = 0;
        this.setDirty();
    }
""" + "}\n"
    dstd_path.write_text(dstd, encoding="utf-8")
    print("ADDED resetAll() to DemonSealTowerData.java (#07)")

print("BATCH 3 ALL FIXES APPLIED SUCCESSFULLY")
