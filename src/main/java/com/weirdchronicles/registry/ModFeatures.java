package com.weirdchronicles.registry;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.worldgen.NbtStructureConfig;
import com.weirdchronicles.worldgen.NbtStructureFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, WeirdChroniclesMod.MOD_ID);

    public static final RegistryObject<Feature<NbtStructureConfig>> NBT_STRUCTURE =
            FEATURES.register("nbt_structure", () -> new NbtStructureFeature(NbtStructureConfig.CODEC));

    private ModFeatures() {}
}
