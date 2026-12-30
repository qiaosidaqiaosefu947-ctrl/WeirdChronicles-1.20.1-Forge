package com.weirdchronicles.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.weirdchronicles.combat.CombatCooldowns;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Full port of EventManager.projectile_hit:
 * - Syncs sourceItemId to remote clients via SynchedEntityData so clients render the real talisman/firecracker item.
 * - Delegates flight trail resolution to ProjectileTrailRegistry (8 real projectile items).
 * - Handles soul beast capture (soul_talisman), Zhongkui -> Zhongkui_s safe lightning transformation
 *   (talisman_soul_annihilate), lightning strike (talisman_soul_damage), explosions, and timed AoE zones.
 */
public class WeirdProjectileEntity extends ThrowableProjectile implements ItemSupplier, GeoEntity {
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private static final EntityDataAccessor<String> DATA_SOURCE_ITEM_ID =
            SynchedEntityData.defineId(WeirdProjectileEntity.class, EntityDataSerializers.STRING);

    private float customDamage = 6.0f;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Static 3D projectile/arrow geometry; flight rotation handled in WeirdProjectileGeoRenderer
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }

    public WeirdProjectileEntity(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_SOURCE_ITEM_ID, "");
    }

    public String getSourceItemId() {
        return this.entityData.get(DATA_SOURCE_ITEM_ID);
    }

    public void setSourceItemId(@Nullable String sourceItemId) {
        this.entityData.set(DATA_SOURCE_ITEM_ID, sourceItemId == null ? "" : sourceItemId);
    }

    public void configure(String sourceItemId, float damage) {
        setSourceItemId(sourceItemId);
        this.customDamage = damage;
    }

    public static @Nullable String resolveTrailParticle(@Nullable String itemId) {
        return ProjectileTrailRegistry.resolveTrailParticle(itemId);
    }

    @Override
    public ItemStack getItem() {
        String id = getSourceItemId();
        if (!id.isEmpty()) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (item != null && item != Items.AIR) return new ItemStack(item);
        }
        return new ItemStack(Items.FIRE_CHARGE);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel sl && this.tickCount % 2 == 0) {
            String trailParticle = ProjectileTrailRegistry.resolveTrailParticle(getSourceItemId());
            if (trailParticle != null) {
                WeirdParticleEffects.spawn(sl, trailParticle, this.getX(), this.getY(), this.getZ(), 2, 0.1);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel sl)) return;
        JsonObject projCfg = getProjSubConfig();
        String ptype = projCfg != null && projCfg.has("type") ? projCfg.get("type").getAsString() : "";

        // 1. Zhongkui -> Zhongkui_s safe transformation (talisman_soul_annihilate)
        if ("weird_chronicles:talisman_soul_annihilate".equals(ptype)) {
            ResourceLocation tKey = ForgeRegistries.ENTITY_TYPES.getKey(result.getEntity().getType());
            if (tKey != null && "weird_chronicles:zhongkui".equals(tKey.toString())) {
                Entity oldEnt = result.getEntity();
                EntityType<?> trueZk = ModEntities.getById("zhongkui_s");
                if (trueZk != null) {
                    Entity zk = trueZk.create(sl);
                    if (zk != null) {
                        zk.moveTo(oldEnt.getX(), oldEnt.getY(), oldEnt.getZ(), oldEnt.getYRot(), oldEnt.getXRot());
                        if (zk instanceof Mob newMob) {
                            LivingEntity prevTarget = oldEnt instanceof Mob oldMob ? oldMob.getTarget() : null;
                            if (prevTarget != null && prevTarget.isAlive()) {
                                newMob.setTarget(prevTarget);
                            } else if (this.getOwner() instanceof LivingEntity ownerLiving && ownerLiving.isAlive()) {
                                newMob.setTarget(ownerLiving);
                            }
                        }
                        if (sl.addFreshEntity(zk)) {
                            spawnLightning(sl, oldEnt.position());
                            WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_annihilate_projectile",
                                    oldEnt.getX(), oldEnt.getY() + 1.0, oldEnt.getZ(), 24, 0.8);
                            oldEnt.discard();
                        }
                    }
                }
                return;
            }
        }

        // 2. Soul Talisman capture (soul_talisman)
        if ("weird_chronicles:soul_talisman".equals(ptype) && result.getEntity() instanceof LivingEntity target) {
            ResourceLocation tKey = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
            if (tKey == null || !tKey.getPath().endsWith("_pet")) {
                if (this.getOwner() instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.literal("§c该生物非魂兽无法捕捉!"));
                }
                return;
            }
            if (target instanceof WeirdPetEntity pet && pet.getOwnerUUID() != null) {
                return;
            }
            float maxHp = target.getMaxHealth();
            if (maxHp > 60.0f) {
                WeirdParticleEffects.spawn(sl, "weird_chronicles:soul_talisman", target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.5);
                target.discard();
                return;
            }
            if (sl.random.nextInt(100) < 20) {
                String baseName = tKey.getPath().replace("_pet", "");
                Item talisman = ForgeRegistries.ITEMS.getValue(new ResourceLocation("weird_chronicles", "soul_talisman_" + baseName));
                if (talisman != null && talisman != Items.AIR) {
                    ItemStack drop = new ItemStack(talisman, 1);
                    int rankIdx = Math.max(1, Math.min(6, (int) (maxHp / 10.0f)));
                    CompoundTag tag = drop.getOrCreateTag();
                    tag.putString("wc_rank", "nian" + rankIdx);
                    if (target.getPersistentData().getBoolean("wc_mutation")) {
                        tag.putBoolean("wc_mutation", true);
                    }
                    sl.addFreshEntity(new ItemEntity(sl, target.getX(), target.getY(), target.getZ(), drop));
                }
                WeirdParticleEffects.spawn(sl, "weird_chronicles:soul_talisman", target.getX(), target.getY() + 1.0, target.getZ(), 22, 0.5);
                target.discard();
            } else {
                sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, target.getX(), target.getY() + 1, target.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
                target.hurt(this.damageSources().thrown(this, this.getOwner()), Math.max(1.0f, maxHp / 5.0f));
            }
            return;
        }

        // Standard direct hit damage (unless AoE radius handles it)
        if (customDamage > 0 && (projCfg == null || !projCfg.has("radius"))) {
            result.getEntity().hurt(this.damageSources().thrown(this, this.getOwner()), customDamage);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel sl)) return;
        JsonObject projCfg = getProjSubConfig();
        Vec3 pos = result.getLocation();

        if (projCfg != null) {
            String ptype = projCfg.has("type") ? projCfg.get("type").getAsString() : "";
            if ("weird_chronicles:talisman_soul_damage".equals(ptype)) {
                spawnLightning(sl, pos);
                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_damage_projectile", pos.x, pos.y + 0.5, pos.z, 20, 0.7);
            }
            if (projCfg.has("particle")) {
                WeirdParticleEffects.spawn(sl, projCfg.get("particle").getAsString(), pos.x, pos.y + 0.5, pos.z, 20, 0.8);
            }
            if (projCfg.has("explosion") && projCfg.get("explosion").isJsonArray()) {
                JsonArray ex = projCfg.getAsJsonArray("explosion");
                float radius = ex.size() > 0 ? ex.get(0).getAsFloat() : 2.0f;
                boolean fire = ex.size() > 1 && ex.get(1).getAsBoolean();
                boolean breaks = ex.size() > 2 && ex.get(2).getAsBoolean() && !ModDimensions.DEMON_SEAL.equals(sl.dimension());
                sl.explode(this.getOwner(), pos.x, pos.y, pos.z, radius, fire,
                    breaks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
            }
            if (projCfg.has("radius")) {
                double radius = projCfg.get("radius").getAsDouble();
                int age = projCfg.has("age") ? projCfg.get("age").getAsInt() : 1;
                float aoeDmg = projCfg.has("damage") ? projCfg.get("damage").getAsFloat() : 0f;
                JsonObject effObj = projCfg.has("effect") && projCfg.get("effect").isJsonObject() ? projCfg.getAsJsonObject("effect") : null;
                JsonArray removeArr = projCfg.has("remove_effect") && projCfg.get("remove_effect").isJsonArray() ? projCfg.getAsJsonArray("remove_effect") : null;
                String aoeParticle = projCfg.has("particle") ? projCfg.get("particle").getAsString() : "weird_chronicles:talisman_soul_suppress";
                Entity owner = this.getOwner();
                for (int sec = 0; sec <= age; sec++) {
                    CombatCooldowns.schedule(sec * 20 + 1, () -> {
                        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
                        WeirdParticleEffects.spawn(sl, aoeParticle, pos.x, pos.y + 0.5, pos.z, 14, radius * 0.4);
                        for (LivingEntity ent : sl.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                            if (aoeDmg > 0 && ent != owner) {
                                ent.hurt(sl.damageSources().indirectMagic(this, owner), aoeDmg);
                            }
                            if (effObj != null) {
                                for (Map.Entry<String, JsonElement> e : effObj.entrySet()) {
                                    MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(e.getKey()));
                                    if (me != null && e.getValue().isJsonArray()) {
                                        JsonArray ea = e.getValue().getAsJsonArray();
                                        int durSec = ea.size() > 0 ? ea.get(0).getAsInt() : 5;
                                        int amp = ea.size() > 1 ? ea.get(1).getAsInt() : 0;
                                        ent.addEffect(new MobEffectInstance(me, durSec * 20, amp));
                                    }
                                }
                            }
                            if (removeArr != null && removeArr.size() > 0) {
                                removeConfiguredEffects(ent, removeArr);
                            }
                        }
                    });
                }
            }
        }
        this.discard();
    }

    private JsonObject getProjSubConfig() {
        JsonObject root = ConfigManager.PROJECTILES.get(getSourceItemId());
        if (root != null && root.has("projectile") && root.get("projectile").isJsonObject()) {
            return root.getAsJsonObject("projectile");
        }
        return null;
    }

    private static void spawnLightning(ServerLevel sl, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(pos.x, pos.y, pos.z);
            sl.addFreshEntity(bolt);
        }
    }

    private static void removeConfiguredEffects(LivingEntity ent, JsonArray removeArr) {
        boolean purgeHarmful = false;
        for (JsonElement el : removeArr) {
            if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                purgeHarmful = true;
            } else if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
                String name = el.getAsString();
                MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(
                    new ResourceLocation(name.contains(":") ? name : "minecraft:" + name)
                );
                if (me != null) {
                    ent.removeEffect(me);
                }
            }
        }
        if (purgeHarmful) {
            List<MobEffect> toRemove = new ArrayList<>();
            for (MobEffectInstance inst : ent.getActiveEffects()) {
                if (inst.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                    toRemove.add(inst.getEffect());
                }
            }
            for (MobEffect me : toRemove) {
                ent.removeEffect(me);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("SourceItemId", getSourceItemId());
        tag.putFloat("CustomDamage", this.customDamage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SourceItemId")) setSourceItemId(tag.getString("SourceItemId"));
        if (tag.contains("CustomDamage")) this.customDamage = tag.getFloat("CustomDamage");
    }
}
