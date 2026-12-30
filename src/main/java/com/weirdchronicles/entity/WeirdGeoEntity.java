package com.weirdchronicles.entity;

import com.weirdchronicles.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Base GeckoLib 4 entity supporting per-entity locomotion (idle/walk/run/death),
 * synced action/attack/skill trigger animations, synced variant/Phase-2 textures,
 * and synced cultivation rank render scale.
 */
public class WeirdGeoEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_VARIANT =
        SynchedEntityData.defineId(WeirdGeoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RENDER_SCALE =
        SynchedEntityData.defineId(WeirdGeoEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String geoFile;
    private final String textureFile;
    private final String animationFile;
    private final String fallbackIdle;
    private final String fallbackMove;
    private EntityAnimationProfile cachedProfile;

    public WeirdGeoEntity(EntityType<? extends PathfinderMob> type, Level level,
                          String geoFile, String textureFile, String animationFile,
                          String idleAnim, String moveAnim) {
        super(type, level);
        this.geoFile = geoFile;
        this.textureFile = textureFile;
        this.animationFile = animationFile;
        this.fallbackIdle = idleAnim != null ? idleAnim : "";
        this.fallbackMove = moveAnim != null ? moveAnim : "";
        float baseScale = EntityBaseScaleRegistry.getBaseScale(getEntityIdPath());
        if (Math.abs(baseScale - 1.0f) > 0.001f) {
            setRenderScale(baseScale);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_VARIANT, 0);
        this.entityData.define(DATA_RENDER_SCALE, 1.0f);
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, variant);
    }

    public float getRenderScale() {
        return this.entityData.get(DATA_RENDER_SCALE);
    }

    public void setRenderScale(float scale) {
        float clamped = Math.max(0.15f, Math.min(6.0f, scale));
        if (Math.abs(this.entityData.get(DATA_RENDER_SCALE) - clamped) > 0.0005f) {
            this.entityData.set(DATA_RENDER_SCALE, clamped);
            this.refreshDimensions();
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_RENDER_SCALE.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float scale = getRenderScale();
        EntityDimensions base = super.getDimensions(pose);
        return Math.abs(scale - 1.0f) > 0.001f ? base.scale(scale) : base;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("WeirdVariant", getVariant());
        tag.putFloat("WeirdRenderScale", getRenderScale());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WeirdVariant")) setVariant(tag.getInt("WeirdVariant"));
        if (tag.contains("WeirdRenderScale")) setRenderScale(tag.getFloat("WeirdRenderScale"));
    }

    public String getEntityIdPath() {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        return key != null ? key.getPath() : "";
    }

    public EntityAnimationProfile getAnimProfile() {
        if (this.cachedProfile == null) {
            this.cachedProfile = EntityAnimationProfiles.get(getEntityIdPath());
        }
        return this.cachedProfile;
    }

    public String getGeoFile() { return geoFile; }
    public String getTextureFile() { return textureFile; }
    public String getAnimationFile() { return animationFile; }

    public static String resolveFanTexture(int variant) {
        int idx = Math.max(1, Math.min(6, variant + 1));
        return "fan_" + idx + ".png";
    }

    public String getActiveTextureFile() {
        if ("fan".equals(getEntityIdPath())) {
            return EntityAnimationProfiles.resolveFanTexture(getVariant());
        }
        EntityAnimationProfile profile = getAnimProfile();
        if (getVariant() == 1 && profile.hasVariantTexture()) {
            return profile.variantTexture();
        }
        return textureFile;
    }

    /** Triggers a specific named animation clip on the synced action controller. */
    public void playActionAnim(String clipName) {
        if (clipName == null || clipName.isEmpty() || this.level().isClientSide) {
            return;
        }
        this.triggerAnim("action_controller", clipName);
    }

    /** Triggers the entity's Nth attack/skill animation clip (wraps cleanly if fewer clips exist). */
    public void playAttackAnim(int index) {
        List<String> attacks = getAnimProfile().attackAnims();
        if (attacks.isEmpty()) {
            return;
        }
        int safeIdx = Math.floorMod(index, attacks.size());
        playActionAnim(attacks.get(safeIdx));
    }

    public void playSummonAnim() {
        String s = getAnimProfile().summonAnim();
        if (s != null && !s.isEmpty()) {
            playActionAnim(s);
        } else {
            playAttackAnim(0);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide) {
            List<String> hurts = getAnimProfile().hurtAnims();
            if (!hurts.isEmpty()) {
                playActionAnim(hurts.get(this.random.nextInt(hurts.size())));
            }
        }
        return result;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        if (animationFile == null || animationFile.isEmpty()) {
            return;
        }
        EntityAnimationProfile profile = getAnimProfile();
        String idle = !profile.idleAnim().isEmpty() ? profile.idleAnim() : fallbackIdle;
        String move = !profile.moveAnim().isEmpty() ? profile.moveAnim() : fallbackMove;
        String run = profile.runAnim();
        String dead = profile.deathAnim();

        // Controller 1: Locomotion (dead / run / walk / idle) with R12 robust movement check & calm hurt speed
        controllers.add(new AnimationController<>(this, "locomotion", 4, state -> {
            if (this.isDeadOrDying() && dead != null && !dead.isEmpty()) {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(dead));
            }
            boolean moving = state.isMoving()
                || this.walkAnimation.speed() > 0.04F
                || this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4D;
            boolean recentlyHurt = this.hurtTime > 0
                || (this.getLastHurtByMobTimestamp() > 0 && (this.tickCount - this.getLastHurtByMobTimestamp()) < 80);
            if (moving) {
                boolean running = run != null && !run.isEmpty()
                    && !recentlyHurt
                    && (this.isAggressive() || this.getDeltaMovement().horizontalDistanceSqr() > 0.04D);
                double sizeScale = computeSizeAnimSpeedMultiplier();
                state.getController().setAnimationSpeed(
                    EntityAnimationProfiles.computeLocomotionAnimSpeed(true, recentlyHurt, running) * sizeScale
                );
                if (running) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(run));
                }
                if (move != null && !move.isEmpty()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(move));
                }
            }
            state.getController().setAnimationSpeed(1.0D);
            if (idle != null && !idle.isEmpty()) {
                return state.setAndContinue(RawAnimation.begin().thenLoop(idle));
            }
            return PlayState.STOP;
        }));

        // Controller 2: Combat / Skill / Special triggered actions
        AnimationController<WeirdGeoEntity> actionController =
            new AnimationController<>(this, "action_controller", 2, state -> {
                state.getController().setAnimationSpeed(computeSizeAnimSpeedMultiplier());
                return PlayState.STOP;
            });
        Set<String> allActions = new LinkedHashSet<>(profile.attackAnims());
        if (profile.summonAnim() != null && !profile.summonAnim().isEmpty()) {
            allActions.add(profile.summonAnim());
        }
        allActions.addAll(profile.hurtAnims());
        for (String clip : allActions) {
            actionController.triggerableAnim(clip, RawAnimation.begin().thenPlay(clip));
        }
        controllers.add(actionController);
    }

    /**
     * Scales animation playback speed smoothly by entity physical size so medium/large mobs
     * (e.g. 藤羊, 天铁熊, 封豕, 链铁兽) move and strike with grounded weight instead of looking sped-up.
     */
    public double computeSizeAnimSpeedMultiplier() {
        float maxDim = Math.max(this.getBbWidth(), this.getBbHeight());
        return EntityCombatProfileRegistry.get(getEntityIdPath(), maxDim).animSpeedMultiplier();
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    protected SoundEvent resolveEntitySound() {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key == null) return null;
        return switch (key.getPath()) {
            case "black_minister" -> ModSounds.BLACK_MINISTER.get();
            case "branches" -> ModSounds.BRANCHES_ATTACK.get();
            case "cow_head_man" -> ModSounds.COW_HEAD_MAN.get();
            case "demon_spider" -> ModSounds.DEMON_SPIDER.get();
            case "demon_tree_spirit" -> ModSounds.DEMON_TREE_SPIRIT.get();
            case "disaster_fox" -> this.getRandom().nextBoolean() ? ModSounds.DISASTER_FOX.get() : ModSounds.DISASTER_FOX_1.get();
            case "drought_demon" -> ModSounds.DROUGHT_DEMON.get();
            case "ghost", "ghost_red" -> ModSounds.GHOST.get();
            case "goblin" -> ModSounds.GOBLIN.get();
            case "greed_ghost" -> ModSounds.GREED_GHOST.get();
            case "lizard" -> ModSounds.LIZARD.get();
            case "mengpo" -> ModSounds.MENGPO.get();
            case "prison_wolf" -> ModSounds.PRISON_WOLF.get();
            case "python" -> ModSounds.PYTHON.get();
            case "specter" -> ModSounds.SPECTER.get();
            case "stele_spirit" -> ModSounds.STELE_SPIRIT.get();
            case "sword_lion" -> ModSounds.SWORD_LION.get();
            case "sword_rhinoceros" -> ModSounds.SWORD_RHINOCEROS.get();
            case "sword_soul" -> ModSounds.SWORD_SOUL.get();
            case "sword_tiger" -> ModSounds.SWORD_TIGER.get();
            case "taoist_lin" -> ModSounds.TAOIST_LIN.get();
            case "uang" -> ModSounds.UANG.get();
            case "viper" -> ModSounds.VIPER.get();
            case "weird_traveler" -> ModSounds.WEIRD_TRAVELER.get();
            case "zhongkui", "zhongkui_s" -> ModSounds.ZHONGKUI.get();
            case "zombie_qing", "zombie_green", "zombie_red", "zombie_white" -> ModSounds.ZOMBIE_QING.get();
            default -> null;
        };
    }

    @Override
    protected SoundEvent getAmbientSound() {
        SoundEvent s = resolveEntitySound();
        return s != null ? s : super.getAmbientSound();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        SoundEvent s = resolveEntitySound();
        return s != null ? s : super.getHurtSound(source);
    }

    @Override
    protected SoundEvent getDeathSound() {
        SoundEvent s = resolveEntitySound();
        return s != null ? s : super.getDeathSound();
    }
}
