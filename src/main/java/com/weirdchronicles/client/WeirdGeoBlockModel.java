package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.block.WeirdGeoBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class WeirdGeoBlockModel extends GeoModel<WeirdGeoBlockEntity> {
    private static final ResourceLocation STATIC_ANIM =
        new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/block/static_block.animation.json");

    @Override
    public ResourceLocation getModelResource(WeirdGeoBlockEntity animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/block/" + animatable.getModelKey() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(WeirdGeoBlockEntity animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/block/geo/" + animatable.getModelKey() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(WeirdGeoBlockEntity animatable) {
        return STATIC_ANIM;
    }
}
