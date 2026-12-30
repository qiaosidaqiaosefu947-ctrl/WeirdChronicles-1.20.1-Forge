package com.weirdchronicles.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.weirdchronicles.entity.WeirdProjectileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * GeckoLib 4 EntityRenderer for 3D arrows and Boss/weapon skill projectiles.
 */
public class WeirdProjectileGeoRenderer extends GeoEntityRenderer<WeirdProjectileEntity> {
    public WeirdProjectileGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WeirdProjectileGeoModel());
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(WeirdProjectileEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw - 90.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(pitch));
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(WeirdProjectileEntity animatable) {
        return getGeoModel().getTextureResource(animatable);
    }

    @Override
    public RenderType getRenderType(WeirdProjectileEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
