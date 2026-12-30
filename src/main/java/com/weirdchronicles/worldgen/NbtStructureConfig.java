package com.weirdchronicles.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Data-driven configuration for placing a WeirdChronicles .nbt structure during chunk generation.
 */
public record NbtStructureConfig(
        ResourceLocation structure,
        int yOffset,
        boolean allowWater,
        int fixedY
) implements FeatureConfiguration {
    public static final int USE_SURFACE_HEIGHT = -9999;

    public static final Codec<NbtStructureConfig> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("structure").forGetter(NbtStructureConfig::structure),
                    Codec.INT.optionalFieldOf("y_offset", 0).forGetter(NbtStructureConfig::yOffset),
                    Codec.BOOL.optionalFieldOf("allow_water", false).forGetter(NbtStructureConfig::allowWater),
                    Codec.INT.optionalFieldOf("fixed_y", USE_SURFACE_HEIGHT).forGetter(NbtStructureConfig::fixedY)
            ).apply(instance, NbtStructureConfig::new)
    );
}
