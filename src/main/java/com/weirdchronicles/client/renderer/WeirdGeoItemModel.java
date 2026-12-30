package com.weirdchronicles.client.renderer;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.item.IWeirdGeoWeapon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

public class WeirdGeoItemModel<T extends Item & GeoAnimatable & IWeirdGeoWeapon> extends GeoModel<T> {
    @Override
    public ResourceLocation getModelResource(T animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/item/" + animatable.getModelId() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/item/model/" + animatable.getTextureStem() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        String animFile = animatable.hasLoopEffect() ? animatable.getModelId() : "default_weapon";
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/item/" + animFile + ".animation.json");
    }
}
