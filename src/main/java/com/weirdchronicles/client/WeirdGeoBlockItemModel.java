package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.item.WeirdGeoBlockItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class WeirdGeoBlockItemModel extends GeoModel<WeirdGeoBlockItem> {
    private static final ResourceLocation STATIC_ANIM =
        new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/block/static_block.animation.json");

    @Override
    public ResourceLocation getModelResource(WeirdGeoBlockItem animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/block/" + animatable.getModelKey() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(WeirdGeoBlockItem animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/block/geo/" + animatable.getModelKey() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(WeirdGeoBlockItem animatable) {
        return STATIC_ANIM;
    }
}
