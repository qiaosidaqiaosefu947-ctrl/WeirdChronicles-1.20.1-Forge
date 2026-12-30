package com.weirdchronicles.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.weirdchronicles.entity.WeirdGeoEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * GeckoLib 4 EntityRenderer using entityTranslucent so high-poly Bosses, ghosts,
 * and alpha wings/effects render cleanly, and applying synced rank render scale.
 */
public class WeirdGeoRenderer<T extends WeirdGeoEntity> extends GeoEntityRenderer<T> {
    public WeirdGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WeirdGeoModel<>());
        this.shadowRadius = 0.6f;
    }

    @Override
    public void preRender(PoseStack poseStack, T animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight,
                          int packedOverlay, float red, float green, float blue, float alpha) {
        float scale = animatable.getRenderScale();
        if (Math.abs(scale - 1.0f) > 0.001f) {
            poseStack.scale(scale, scale, scale);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public ResourceLocation getTextureLocation(T animatable) {
        return getGeoModel().getTextureResource(animatable);
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
