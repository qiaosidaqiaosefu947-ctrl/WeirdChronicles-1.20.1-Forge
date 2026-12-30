package com.weirdchronicles.client.renderer;

import com.weirdchronicles.item.IWeirdGeoWeapon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import javax.annotation.Nullable;

public class WeirdGeoItemRenderer<T extends Item & GeoAnimatable & IWeirdGeoWeapon> extends GeoItemRenderer<T> {
    public WeirdGeoItemRenderer() {
        super(new WeirdGeoItemModel<>());
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
