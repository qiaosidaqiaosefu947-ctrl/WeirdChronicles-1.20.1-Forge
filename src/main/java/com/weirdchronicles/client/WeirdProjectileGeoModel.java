package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.entity.WeirdProjectileEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.model.GeoModel;

import java.util.Set;

/**
 * GeckoLib 4 GeoModel for 3D arrows (all 7 bow-tier arrow textures on common_arrow.geo.json)
 * and 7 Boss/weapon skill projectile entities with authentic Bedrock 3D models.
 */
public class WeirdProjectileGeoModel extends GeoModel<WeirdProjectileEntity> {
    private static final ResourceLocation EMPTY_ANIM =
            new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/block/static_block.animation.json");
    private static final Set<String> ARROW_TIERS = Set.of(
            "hunter_arrow", "tungsten_steel_arrow", "heroic_arrow",
            "black_iron_arrow", "seal_demon_arrow", "wrong_soul_arrow", "rebirth_arrow"
    );

    @Override
    public ResourceLocation getModelResource(WeirdProjectileEntity entity) {
        String path = entityPath(entity);
        String geoName = switch (path) {
            case "common_arrow" -> "common_arrow.geo.json";
            case "disaster_fox_sword_effect" -> "disaster_fox_sword_effect.geo.json";
            case "drought_demon_skill" -> "drought_demon_skill.geo.json";
            case "evil_sworder_sword" -> "evil_sworder_jn.geo.json";
            case "nianshow_jn" -> "nianshow_jn.geo.json";
            case "soul_fire" -> "soul_fire.geo.json";
            case "sword_sparrow_effect" -> "sword_sparrow_effect.geo.json";
            case "sworder_effect" -> "sworder_effect.geo.json";
            default -> "common_arrow.geo.json";
        };
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/" + geoName);
    }

    @Override
    public ResourceLocation getTextureResource(WeirdProjectileEntity entity) {
        String path = entityPath(entity);
        if ("common_arrow".equals(path)) {
            String src = entity.getSourceItemId();
            if (src != null && !src.isEmpty()) {
                String p = src.contains(":") ? src.substring(src.indexOf(':') + 1) : src;
                if (p.endsWith("_bow")) {
                    p = p.substring(0, p.length() - 4) + "_arrow";
                }
                if (ARROW_TIERS.contains(p)) {
                    return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/entity/arrow/" + p + ".png");
                }
            }
            return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/entity/arrow/hunter_arrow.png");
        }
        String tex = switch (path) {
            case "disaster_fox_sword_effect" -> "evil_fox_translucent.png";
            case "drought_demon_skill" -> "drought_demon_skill.png";
            case "evil_sworder_sword" -> "evil_sworder.png";
            case "nianshow_jn" -> "nianshow_jn.png";
            case "soul_fire" -> "soul_fire.png";
            case "sword_sparrow_effect" -> "sword_sparrow_effect.png";
            case "sworder_effect" -> "sworder_effect.png";
            default -> "arrow/hunter_arrow.png";
        };
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/entity/" + tex);
    }

    @Override
    public ResourceLocation getAnimationResource(WeirdProjectileEntity entity) {
        return EMPTY_ANIM;
    }

    private static String entityPath(WeirdProjectileEntity entity) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return key == null ? "common_arrow" : key.getPath();
    }
}
