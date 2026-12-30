package com.weirdchronicles.entity;

import java.util.List;

/**
 * Per-entity GeckoLib 4 animation and variant texture profile,
 * built individually from each entity's original .animation.json and client .entity.json.
 */
public record EntityAnimationProfile(
    String idleAnim,
    String moveAnim,
    String runAnim,
    List<String> attackAnims,
    String summonAnim,
    String deathAnim,
    List<String> hurtAnims,
    String variantTexture
) {
    public static final EntityAnimationProfile EMPTY = new EntityAnimationProfile(
        "", "", "", List.of(), "", "", List.of(), ""
    );

    public boolean hasVariantTexture() {
        return variantTexture != null && !variantTexture.isEmpty();
    }
}
