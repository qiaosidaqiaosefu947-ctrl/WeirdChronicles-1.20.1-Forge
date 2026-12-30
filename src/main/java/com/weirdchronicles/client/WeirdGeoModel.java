package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.entity.WeirdGeoEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * GeckoLib 4 GeoModel supporting synced variant/Phase-2 textures,
 * guaranteed non-null animation resources, and smooth head look-at-target tracking.
 */
public class WeirdGeoModel<T extends WeirdGeoEntity> extends GeoModel<T> {
    private static final ResourceLocation EMPTY_ANIM =
        new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/block/static_block.animation.json");

    @Override
    public ResourceLocation getModelResource(T entity) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/" + entity.getGeoFile());
    }

    @Override
    public ResourceLocation getTextureResource(T entity) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/entity/" + entity.getActiveTextureFile());
    }

    @Override
    public ResourceLocation getAnimationResource(T entity) {
        String anim = entity.getAnimationFile();
        if (anim == null || anim.isEmpty()) {
            return EMPTY_ANIM;
        }
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/" + anim);
    }

    @Override
    public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> animationState) {
        CoreGeoBone head = getAnimationProcessor().getBone("head");
        if (head != null) {
            EntityModelData entityData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
            if (entityData != null) {
                head.setRotX(entityData.headPitch() * Mth.DEG_TO_RAD);
                head.setRotY(entityData.netHeadYaw() * Mth.DEG_TO_RAD);
            }
        }
    }
}
