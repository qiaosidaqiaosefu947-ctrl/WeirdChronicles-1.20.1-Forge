package com.weirdchronicles.item;

import com.weirdchronicles.client.renderer.WeirdGeoItemRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

public class WeirdGeoSwordItem extends SwordItem implements GeoItem, IWeirdGeoWeapon {
    private static final RawAnimation EFFECT_STONE_RING = RawAnimation.begin().thenLoop("effect_stone_ring_sword");
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelId;
    private final String textureStem;
    private final boolean loopEffect;
    private final boolean unbreakable;

    public WeirdGeoSwordItem(String modelId, String textureStem, boolean loopEffect, Tier tier,
                             int attackDamageModifier, float attackSpeedModifier, Properties properties) {
        this(modelId, textureStem, loopEffect, tier, attackDamageModifier, attackSpeedModifier, properties, false);
    }

    public WeirdGeoSwordItem(String modelId, String textureStem, boolean loopEffect, Tier tier,
                             int attackDamageModifier, float attackSpeedModifier, Properties properties,
                             boolean unbreakable) {
        super(tier, attackDamageModifier, attackSpeedModifier, unbreakable ? properties.durability(0) : properties);
        this.modelId = modelId;
        this.textureStem = textureStem;
        this.loopEffect = loopEffect;
        this.unbreakable = unbreakable;
    }

    public boolean isInfiniteDurability() {
        return unbreakable;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return !unbreakable && super.isDamageable(stack);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return unbreakable ? 0 : super.getMaxDamage(stack);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !unbreakable && super.isBarVisible(stack);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (unbreakable) {
            return true;
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (unbreakable) {
            return true;
        }
        return super.mineBlock(stack, level, state, pos, entity);
    }

    @Override
    public String getModelId() {
        return modelId;
    }

    @Override
    public String getTextureStem() {
        return textureStem;
    }

    @Override
    public boolean hasLoopEffect() {
        return loopEffect;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private WeirdGeoItemRenderer<WeirdGeoSwordItem> renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new WeirdGeoItemRenderer<>();
                }
                return this.renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle_controller", 0, state -> {
            if (this.loopEffect) {
                return state.setAndContinue(EFFECT_STONE_RING);
            }
            return state.setAndContinue(IDLE_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
