package com.weirdchronicles.client;

import com.weirdchronicles.item.WeirdGeoBlockItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public class WeirdGeoBlockItemRenderer extends GeoItemRenderer<WeirdGeoBlockItem> {
    public WeirdGeoBlockItemRenderer() {
        super(new WeirdGeoBlockItemModel());
    }

    @Override
    public RenderType getRenderType(WeirdGeoBlockItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
