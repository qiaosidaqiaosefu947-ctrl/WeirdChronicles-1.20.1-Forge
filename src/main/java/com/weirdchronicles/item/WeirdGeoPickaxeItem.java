package com.weirdchronicles.item;

import com.weirdchronicles.client.renderer.WeirdGeoItemRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

public class WeirdGeoPickaxeItem extends PickaxeItem implements GeoItem, IWeirdGeoWeapon {
    private static final RawAnimation EFFECT_STONE_RING = RawAnimation.begin().thenLoop("effect_stone_ring_sword");
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelId;
    private final String textureStem;
    private final boolean loopEffect;

    public WeirdGeoPickaxeItem(String modelId, String textureStem, boolean loopEffect, Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties) {
        super(tier, attackDamageModifier, attackSpeedModifier, properties);
        this.modelId = modelId;
        this.textureStem = textureStem;
        this.loopEffect = loopEffect;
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
            private WeirdGeoItemRenderer<WeirdGeoPickaxeItem> renderer;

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
