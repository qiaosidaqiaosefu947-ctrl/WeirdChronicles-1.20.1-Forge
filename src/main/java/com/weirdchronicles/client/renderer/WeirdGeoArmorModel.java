package com.weirdchronicles.client.renderer;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.item.WeirdGeoArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class WeirdGeoArmorModel extends GeoModel<WeirdGeoArmorItem> {
    @Override
    public ResourceLocation getModelResource(WeirdGeoArmorItem animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/armor/" + animatable.getGeoId() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(WeirdGeoArmorItem animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/entity/models/" + animatable.getTextureStem() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(WeirdGeoArmorItem animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/item/default_weapon.animation.json");
    }
}
