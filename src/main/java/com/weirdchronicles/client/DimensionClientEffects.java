package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers vanilla Overworld dimension special effects for all 10 WeirdChronicles dimension IDs
 * as a clean fallback for existing saves whose cached dimension_type still references
 * weird_chronicles:<dim>. New worlds use "effects": "minecraft:overworld" directly.
 *
 * - Zero custom cubemap skybox (100% compatible with vanilla and Oculus/Iris shaderpacks).
 * - Zero artificial fog.
 * - Permanent day (fixed_time: 6000) for the 5 upper realms and permanent night (fixed_time: 18000)
 *   for the 5 underworld realms are configured in data/weird_chronicles/dimension_type/*.json.
 */
public final class DimensionClientEffects {
    private static final String[] DIMENSION_PATHS = {
            "boar_forest",
            "jingyang_ridge",
            "peach_island",
            "sword_tomb",
            "demon_seal",
            "ghostfire_forest",
            "silent_plain",
            "fengdu_ruins",
            "naihe_bridge",
            "underworld"
    };

    private DimensionClientEffects() {}

    @Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusRegistration {
        @SubscribeEvent
        public static void onRegisterDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
            for (String path : DIMENSION_PATHS) {
                event.register(
                        new ResourceLocation(WeirdChroniclesMod.MOD_ID, path),
                        new DimensionSpecialEffects.OverworldEffects()
                );
            }
        }
    }
}
