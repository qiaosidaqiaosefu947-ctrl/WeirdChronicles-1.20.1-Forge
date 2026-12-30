package com.weirdchronicles.block;

import com.weirdchronicles.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * GeckoLib 4 BlockEntity for complex 3D custom blocks (statues, boss altars, oversized props, multi-axis models).
 */
public class WeirdGeoBlockEntity extends BlockEntity implements GeoBlockEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public WeirdGeoBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WEIRD_GEO_BLOCK_ENTITY.get(), pos, state);
    }

    public String getModelKey() {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(this.getBlockState().getBlock());
        return key != null ? key.getPath() : "statue_0";
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Static 3D block geometry; no per-tick animation controller required.
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
