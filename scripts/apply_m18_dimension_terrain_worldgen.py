#!/usr/bin/env python3
"""
M18 Complete 10-Dimension Custom Terrain, Biomes, Noise Settings, Surface Rules & Features Port.

Faithfully translates all 10 original Bedrock dimensions (690 netease_biomes + biomes_client.json
+ netease_features_merge + netease_feature_rules_merge) into native Minecraft 1.20.1 Forge worldgen:
  1. Custom Feature<NbtStructureConfig> (`weird_chronicles:nbt_structure`) + ModFeatures registration
  2. 10 custom worldgen/noise_settings/<dim>.json with unique 3D terrain shapes, default_block & surface_rule
  3. 10 custom worldgen/biome/<dim>.json with exact water/fog/sky/grass colors, ambient particles & feature lists
  4. 10 dimension/<dim>.json wired to custom noise_settings + custom biome
  5. All 11 gloomy flora/surface-ore configured+placed features + 58 NBT tree/sword/chain/ruin features
  6. Overworld forest peach tree biome modifier (w_taoshu_0..4, p_taoshu_0..4)
"""
import json
from pathlib import Path

ROOT = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port")
DATA = ROOT / "src/main/resources/data/weird_chronicles"


def hex_to_int(h: str) -> int:
    return int(h.lstrip("#"), 16)


def write_json(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# ============================================================
# 1. Java: NbtStructureConfig, NbtStructureFeature, ModFeatures
# ============================================================
def write_java_worldgen():
    wg_dir = ROOT / "src/main/java/com/weirdchronicles/worldgen"
    wg_dir.mkdir(parents=True, exist_ok=True)

    (wg_dir / "NbtStructureConfig.java").write_text("""package com.weirdchronicles.worldgen;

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
""", encoding="utf-8")

    (wg_dir / "NbtStructureFeature.java").write_text("""package com.weirdchronicles.worldgen;

import com.mojang.serialization.Codec;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/**
 * Native 1.20.1 worldgen Feature that places lossless .nbt trees, planted/floating swords,
 * iron chains, tombs, altars, and ruins directly during chunk generation.
 */
public class NbtStructureFeature extends Feature<NbtStructureConfig> {
    private static final ResourceLocation RUIN_CHEST_LOOT =
            new ResourceLocation(WeirdChroniclesMod.MOD_ID, "chests/ruin_chest");

    public NbtStructureFeature(Codec<NbtStructureConfig> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NbtStructureConfig> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();
        NbtStructureConfig cfg = ctx.config();

        // Keep fixed landmark footprints clear in Demon Seal Tower & Naihe Bridge
        var dim = level.getLevel().dimension();
        if (ModDimensions.DEMON_SEAL.equals(dim)
                && origin.getX() >= -16 && origin.getX() <= 80
                && origin.getZ() >= -16 && origin.getZ() <= 80) {
            return false;
        }
        if (ModDimensions.NAIHE_BRIDGE.equals(dim)
                && origin.getX() >= -16 && origin.getX() <= 48
                && origin.getZ() >= -16 && origin.getZ() <= 48) {
            return false;
        }

        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        int placeY;
        if (cfg.fixedY() > NbtStructureConfig.USE_SURFACE_HEIGHT + 100) {
            placeY = cfg.fixedY();
        } else {
            if (!cfg.allowWater()) {
                BlockState ground = level.getBlockState(new BlockPos(origin.getX(), surfaceY - 1, origin.getZ()));
                if (ground.isAir() || !ground.getFluidState().isEmpty()) {
                    return false;
                }
            }
            placeY = surfaceY + cfg.yOffset();
        }

        if (placeY < level.getMinBuildHeight() + 2 || placeY >= level.getMaxBuildHeight() - 8) {
            return false;
        }

        Optional<StructureTemplate> opt = level.getLevel().getStructureManager().get(cfg.structure());
        if (opt.isEmpty()) {
            return false;
        }
        StructureTemplate template = opt.get();
        BlockPos placePos = new BlockPos(origin.getX(), placeY, origin.getZ());
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(false);

        boolean placed = template.placeInWorld(level, placePos, placePos, settings, random, 2);
        if (placed) {
            Vec3i size = template.getSize();
            for (BlockPos pos : BlockPos.betweenClosed(
                    placePos,
                    placePos.offset(Math.max(0, size.getX() - 1), Math.max(0, size.getY() - 1), Math.max(0, size.getZ() - 1)))) {
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.isEmpty()) {
                    chest.setLootTable(RUIN_CHEST_LOOT, random.nextLong());
                }
            }
        }
        return placed;
    }
}
""", encoding="utf-8")

    (ROOT / "src/main/java/com/weirdchronicles/registry/ModFeatures.java").write_text("""package com.weirdchronicles.registry;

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
""", encoding="utf-8")

    # Register ModFeatures in WeirdChroniclesMod.java
    mod_cls = ROOT / "src/main/java/com/weirdchronicles/WeirdChroniclesMod.java"
    txt = mod_cls.read_text(encoding="utf-8")
    if "ModFeatures.FEATURES.register(modBus);" not in txt:
        anchor = "        ModCreativeTabs.TABS.register(modBus);"
        assert anchor in txt
        txt = txt.replace(anchor, anchor + "\n        ModFeatures.FEATURES.register(modBus);", 1)
        mod_cls.write_text(txt, encoding="utf-8")
    print("[OK] Java worldgen classes + ModFeatures registration")


# ============================================================
# 2. Noise Settings Builder (10 distinct terrain profiles)
# ============================================================
def density_noise(noise_id: str, xz: float, y: float, amp: float):
    return {
        "type": "minecraft:mul",
        "argument1": amp,
        "argument2": {
            "type": "minecraft:noise",
            "noise": noise_id,
            "xz_scale": xz,
            "y_scale": y
        }
    }


def make_terrain_density(archetype: str):
    """Build valid 1.20.1 DensityFunction trees with distinct elevation & relief per dimension."""
    if archetype == "lowlands":
        # Gentle rolling lowlands around y=66..84 (boar_forest, jingyang_ridge, peach_island)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 208, "from_value": 2.0, "to_value": -2.0}
        n1 = density_noise("minecraft:continentalness", 0.65, 0.0, 0.24)
        n2 = density_noise("minecraft:surface", 1.2, 0.25, 0.08)
        return {"type": "minecraft:add", "argument1": base, "argument2": {"type": "minecraft:add", "argument1": n1, "argument2": n2}}

    if archetype == "mesa_bryce":
        # Dramatic eroded stone spires & canyons around y=64..118 (sword_tomb)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 212, "from_value": 2.0, "to_value": -2.0}
        spires = {
            "type": "minecraft:mul",
            "argument1": 0.68,
            "argument2": {
                "type": "minecraft:abs",
                "argument": {
                    "type": "minecraft:noise",
                    "noise": "minecraft:ridge",
                    "xz_scale": 1.7,
                    "y_scale": 0.12
                }
            }
        }
        erosion = density_noise("minecraft:erosion", 0.9, 0.0, 0.28)
        return {"type": "minecraft:add", "argument1": base, "argument2": {"type": "minecraft:add", "argument1": spires, "argument2": erosion}}

    if archetype == "dark_forest":
        # Rolling shadowed hills around y=62..90 (ghostfire_forest)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 204, "from_value": 2.0, "to_value": -2.0}
        n1 = density_noise("minecraft:continentalness", 0.85, 0.0, 0.34)
        n2 = density_noise("minecraft:surface", 1.4, 0.35, 0.14)
        return {"type": "minecraft:add", "argument1": base, "argument2": {"type": "minecraft:add", "argument1": n1, "argument2": n2}}

    if archetype == "flat_plains":
        # Eerie flat open plains around y=64..73 (silent_plain)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 200, "from_value": 2.0, "to_value": -2.0}
        n1 = density_noise("minecraft:continentalness", 0.5, 0.0, 0.12)
        n2 = density_noise("minecraft:surface", 1.0, 0.1, 0.04)
        return {"type": "minecraft:add", "argument1": base, "argument2": {"type": "minecraft:add", "argument1": n1, "argument2": n2}}

    if archetype == "swampland":
        # Marshy flats right around sea level y=58..71 with shallow pools (fengdu_ruins)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 193, "from_value": 2.0, "to_value": -2.0}
        n1 = density_noise("minecraft:continentalness", 0.9, 0.0, 0.17)
        n2 = density_noise("minecraft:surface", 1.5, 0.15, 0.07)
        return {"type": "minecraft:add", "argument1": base, "argument2": {"type": "minecraft:add", "argument1": n1, "argument2": n2}}

    if archetype == "ocean_basin":
        # Deep ocean basin below sea level y=40..54 (demon_seal blood sea & naihe_bridge river)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 156, "from_value": 2.0, "to_value": -2.0}
        n1 = density_noise("minecraft:continentalness", 0.7, 0.0, 0.18)
        return {"type": "minecraft:add", "argument1": base, "argument2": n1}

    if archetype == "archipelago":
        # Gloomy underworld ocean with scattered dark rocky islands y=48..80 (underworld)
        base = {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": 180, "from_value": 2.0, "to_value": -2.0}
        n1 = density_noise("minecraft:continentalness", 0.75, 0.0, 0.40)
        n2 = density_noise("minecraft:surface", 1.2, 0.2, 0.12)
        return {"type": "minecraft:add", "argument1": base, "argument2": {"type": "minecraft:add", "argument1": n1, "argument2": n2}}

    raise ValueError(archetype)


def make_surface_rule(top_block: str, mid_block: str, sea_floor: str, patch_block: str | None = None, patch_max: float = 1.0):
    bedrock_rule = {
        "type": "minecraft:condition",
        "if_true": {
            "type": "minecraft:vertical_gradient",
            "random_name": "minecraft:bedrock_floor",
            "true_at_and_below": {"above_bottom": 0},
            "false_at_and_above": {"above_bottom": 5}
        },
        "then_run": {
            "type": "minecraft:block",
            "result_state": {"Name": "minecraft:bedrock"}
        }
    }

    if patch_block:
        land_top = {
            "type": "minecraft:sequence",
            "sequence": [
                {
                    "type": "minecraft:condition",
                    "if_true": {
                        "type": "minecraft:noise_threshold",
                        "noise": "minecraft:surface",
                        "min_threshold": 0.0,
                        "max_threshold": patch_max
                    },
                    "then_run": {
                        "type": "minecraft:block",
                        "result_state": {"Name": patch_block}
                    }
                },
                {
                    "type": "minecraft:block",
                    "result_state": {"Name": top_block}
                }
            ]
        }
    else:
        land_top = {
            "type": "minecraft:block",
            "result_state": {"Name": top_block}
        }

    top_layer_rule = {
        "type": "minecraft:condition",
        "if_true": {
            "type": "minecraft:stone_depth",
            "offset": 0,
            "add_surface_depth": False,
            "secondary_depth_range": 0,
            "surface_type": "floor"
        },
        "then_run": {
            "type": "minecraft:sequence",
            "sequence": [
                {
                    "type": "minecraft:condition",
                    "if_true": {
                        "type": "minecraft:water",
                        "offset": -1,
                        "surface_depth_multiplier": 0,
                        "add_stone_depth": False
                    },
                    "then_run": land_top
                },
                {
                    "type": "minecraft:block",
                    "result_state": {"Name": sea_floor}
                }
            ]
        }
    }

    mid_layer_rule = {
        "type": "minecraft:condition",
        "if_true": {
            "type": "minecraft:stone_depth",
            "offset": 0,
            "add_surface_depth": True,
            "secondary_depth_range": 0,
            "surface_type": "floor"
        },
        "then_run": {
            "type": "minecraft:block",
            "result_state": {"Name": mid_block}
        }
    }

    return {
        "type": "minecraft:sequence",
        "sequence": [bedrock_rule, top_layer_rule, mid_layer_rule]
    }


def make_noise_settings(archetype: str, default_block: str, top_block: str, mid_block: str, sea_floor: str, patch_block=None, patch_max=1.0):
    density = make_terrain_density(archetype)
    return {
        "sea_level": 63,
        "disable_mob_generation": False,
        "aquifers_enabled": False,
        "ore_veins_enabled": False,
        "legacy_random_source": False,
        "default_block": {"Name": default_block},
        "default_fluid": {"Name": "minecraft:water", "Properties": {"level": "0"}},
        "noise": {
            "min_y": -64,
            "height": 384,
            "size_horizontal": 1,
            "size_vertical": 2
        },
        "noise_router": {
            "barrier": 0,
            "fluid_level_floodedness": 0,
            "fluid_level_spread": 0,
            "lava": 0,
            "temperature": 0,
            "vegetation": 0,
            "continents": 0,
            "erosion": 0,
            "depth": 0,
            "ridges": 0,
            "initial_density_without_jaggedness": density,
            "final_density": density,
            "vein_toggle": 0,
            "vein_ridged": 0,
            "vein_gap": 0
        },
        "spawn_target": [],
        "surface_rule": make_surface_rule(top_block, mid_block, sea_floor, patch_block, patch_max)
    }


# ============================================================
# 3. Feature Builders (flora, surface ores, NBT structures)
# ============================================================
def register_flora_feature(name: str, block_id: str, valid_ground: list[str], count_per_chunk: int = 1, rarity: int = 1):
    write_json(DATA / f"worldgen/configured_feature/{name}.json", {
        "type": "minecraft:simple_block",
        "config": {
            "to_place": {
                "type": "minecraft:simple_state_provider",
                "state": {"Name": block_id}
            }
        }
    })
    placement = []
    if rarity > 1:
        placement.append({"type": "minecraft:rarity_filter", "chance": rarity})
    if count_per_chunk > 1:
        placement.append({"type": "minecraft:count", "count": count_per_chunk})
    placement.extend([
        {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {
                "type": "minecraft:all_of",
                "predicates": [
                    {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                    {"type": "minecraft:matching_blocks", "offset": [0, -1, 0], "blocks": valid_ground}
                ]
            }
        },
        {"type": "minecraft:biome"}
    ])
    write_json(DATA / f"worldgen/placed_feature/{name}.json", {
        "feature": f"weird_chronicles:{name}",
        "placement": placement
    })
    return f"weird_chronicles:{name}"


def register_nbt_feature(feat_name: str, struct_name: str, rarity: int, y_offset: int = 0, allow_water: bool = False, fixed_y: int = -9999):
    cfg = {
        "structure": f"weird_chronicles:{struct_name}",
        "y_offset": y_offset,
        "allow_water": allow_water,
        "fixed_y": fixed_y
    }
    write_json(DATA / f"worldgen/configured_feature/{feat_name}.json", {
        "type": "weird_chronicles:nbt_structure",
        "config": cfg
    })
    write_json(DATA / f"worldgen/placed_feature/{feat_name}.json", {
        "feature": f"weird_chronicles:{feat_name}",
        "placement": [
            {"type": "minecraft:rarity_filter", "chance": max(1, rarity)},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
            {"type": "minecraft:biome"}
        ]
    })
    return f"weird_chronicles:{feat_name}"


def make_biome(dim_key: str, temp: float, downfall: float, has_precip: bool,
               water_hex: str, sky_hex: str, fog_hex: str, grass_hex: str, foliage_hex: str,
               ores: list[str], vegetal: list[str], particle: dict | None = None):
    effects = {
        "sky_color": hex_to_int(sky_hex),
        "fog_color": hex_to_int(fog_hex),
        "water_color": hex_to_int(water_hex),
        "water_fog_color": hex_to_int(water_hex),
        "grass_color": hex_to_int(grass_hex),
        "foliage_color": hex_to_int(foliage_hex)
    }
    if particle:
        effects["particle"] = particle

    # 11 decoration steps (0..10); index 6 = UNDERGROUND_ORES, index 9 = VEGETAL_DECORATION
    features = [[] for _ in range(11)]
    features[6] = ores
    features[9] = vegetal

    return {
        "has_precipitation": has_precip,
        "temperature": temp,
        "downfall": downfall,
        "effects": effects,
        "carvers": {},
        "features": features,
        "spawners": {},
        "spawn_costs": {}
    }


def main():
    write_java_worldgen()

    # --- 1. Gloomy flora & surface ores ---
    gloomy_ground = ["weird_chronicles:gloomy_grass", "weird_chronicles:gloomy_dirt"]
    f_reed = register_flora_feature("dim_reed", "weird_chronicles:reed", gloomy_ground, count_per_chunk=14, rarity=1)
    f_reed_tall = register_flora_feature("dim_reed_tall", "weird_chronicles:reed_tall", gloomy_ground, count_per_chunk=14, rarity=1)
    f_ghost_grass = register_flora_feature("dim_ghost_grass", "weird_chronicles:ghost_grass", gloomy_ground, count_per_chunk=2, rarity=3)
    f_wrong_soul_grass = register_flora_feature("dim_wrong_soul_grass", "weird_chronicles:wrong_soul_grass", gloomy_ground, count_per_chunk=6, rarity=1)
    f_wrong_soul_flower = register_flora_feature("dim_wrong_soul_flower", "weird_chronicles:wrong_soul_flower", gloomy_ground, count_per_chunk=1, rarity=10)
    f_ethereal_grass = register_flora_feature("dim_ethereal_grass", "weird_chronicles:ethereal_grass", gloomy_ground, count_per_chunk=6, rarity=1)
    f_ethereal_flower = register_flora_feature("dim_ethereal_flower", "weird_chronicles:ethereal_flower", gloomy_ground, count_per_chunk=1, rarity=10)
    f_higan_flower = register_flora_feature("dim_higan_flower", "weird_chronicles:higan_flower", gloomy_ground, count_per_chunk=1, rarity=20)
    f_wrong_soul_ore = register_flora_feature("dim_wrong_soul_ore", "weird_chronicles:wrong_soul_ore", gloomy_ground, count_per_chunk=1, rarity=40)
    f_dark_soul_ore = register_flora_feature("dim_dark_soul_ore", "weird_chronicles:dark_soul_ore", gloomy_ground, count_per_chunk=1, rarity=40)
    f_rebirth_ore = register_flora_feature("dim_rebirth_ore", "weird_chronicles:rebirth_ore", gloomy_ground, count_per_chunk=1, rarity=40)

    # --- 2. All NBT structure features per dimension ---
    tier1_ores = [
        "weird_chronicles:overworld_cinnabar_ore",
        "weird_chronicles:overworld_jade_ore",
        "weird_chronicles:overworld_tungsten_steel_ore",
    ]
    sword_tomb_ores = tier1_ores + [
        "weird_chronicles:overworld_black_iron_ore",
        "weird_chronicles:overworld_blood_jade_ore",
    ]
    tier1_pickups = [
        "weird_chronicles:overworld_berry",
        "weird_chronicles:overworld_gravel",
    ]

    # Boar Forest (dm168704030): xiaoshu_0..4 (10%), shu_0..2 (5%), lierenfang/touliezhe/yezhuchaoxue (0.2%)
    boar_veg = list(tier1_pickups)
    for i in range(5):
        boar_veg.append(register_nbt_feature(f"dim_boar_xiaoshu_{i}", f"xiaoshu_{i}", rarity=10, y_offset=-1))
    for i in range(3):
        boar_veg.append(register_nbt_feature(f"dim_boar_shu_{i}", f"shu_{i}", rarity=20, y_offset=-1))
    for s in ["lierenfang", "touliezhe", "yezhuchaoxue"]:
        boar_veg.append(register_nbt_feature(f"dim_boar_{s}", s, rarity=180, y_offset=0))

    # Jingyang Ridge (dm169126609): xiaoshu_2..6 (10%), gaoshu_0,1,3,4 (5%), jiuguan/shanzaiqianxian/jushi
    jingyang_veg = list(tier1_pickups)
    for i in range(2, 7):
        jingyang_veg.append(register_nbt_feature(f"dim_jingyang_xiaoshu_{i}", f"xiaoshu_{i}", rarity=10, y_offset=-1))
    for i in [0, 1, 3, 4]:
        jingyang_veg.append(register_nbt_feature(f"dim_jingyang_gaoshu_{i}", f"gaoshu_{i}", rarity=20, y_offset=-1))
    jingyang_veg.append(register_nbt_feature("dim_jingyang_jiuguan", "jiuguan", rarity=180, y_offset=-1))
    jingyang_veg.append(register_nbt_feature("dim_jingyang_shanzaiqianxian", "shanzaiqianxian", rarity=180, y_offset=0))
    jingyang_veg.append(register_nbt_feature("dim_jingyang_jushi", "jushi", rarity=180, y_offset=0))

    # Peach Island (dm1551336042): xiaoshu_6..10 (10%), shu_2..4 (5%), w_taoshu_0..4 (10%), p_taoshu_0..4 (5%), r_taoshu_0..4 (1%), nongyuantianju/nupufang
    peach_veg = list(tier1_pickups)
    for i in range(6, 11):
        peach_veg.append(register_nbt_feature(f"dim_peach_xiaoshu_{i}", f"xiaoshu_{i}", rarity=10, y_offset=-1))
    for i in range(2, 5):
        peach_veg.append(register_nbt_feature(f"dim_peach_shu_{i}", f"shu_{i}", rarity=20, y_offset=-1))
    for i in range(5):
        peach_veg.append(register_nbt_feature(f"dim_peach_w_taoshu_{i}", f"w_taoshu_{i}", rarity=10, y_offset=-1))
        peach_veg.append(register_nbt_feature(f"dim_peach_p_taoshu_{i}", f"p_taoshu_{i}", rarity=20, y_offset=-1))
        peach_veg.append(register_nbt_feature(f"dim_peach_r_taoshu_{i}", f"r_taoshu_{i}", rarity=80, y_offset=-1))
    for s in ["nongyuantianju", "nupufang"]:
        peach_veg.append(register_nbt_feature(f"dim_peach_{s}", s, rarity=180, y_offset=0))

    # Sword Tomb (dm174387273): kushu_0..4 (5%), jian_0..2 (3%), xuankongjian_0..2 (3%), fengjiantai
    sword_veg = list(tier1_pickups)
    for i in range(5):
        sword_veg.append(register_nbt_feature(f"dim_sword_kushu_{i}", f"kushu_{i}", rarity=20, y_offset=-1))
    for i in range(3):
        sword_veg.append(register_nbt_feature(f"dim_sword_jian_{i}", f"jian_{i}", rarity=30, y_offset=0))
        sword_veg.append(register_nbt_feature(f"dim_sword_xuankongjian_{i}", f"xuankongjian_{i}", rarity=30, y_offset=0))
    sword_veg.append(register_nbt_feature("dim_sword_fengjiantai", "fengjiantai", rarity=180, y_offset=0))

    # Demon Seal (dm182807940): tielian_0..4 (2%, y=0, allowWater=True)
    demon_veg = []
    for i in range(5):
        demon_veg.append(register_nbt_feature(f"dim_demon_tielian_{i}", f"tielian_{i}", rarity=45, y_offset=0, allow_water=True, fixed_y=0))

    # Ghostfire Forest (dm696058471): huaishu0..3 (20%), gaoshu_0..4 (10%), flora + gufen0..1 (y-9) + zhenhunbei + luanzanggang
    ghostfire_veg = [f_reed, f_reed_tall, f_ghost_grass, f_wrong_soul_grass, f_wrong_soul_flower, f_wrong_soul_ore, f_dark_soul_ore]
    for i in range(4):
        ghostfire_veg.append(register_nbt_feature(f"dim_ghostfire_huaishu{i}", f"huaishu{i}", rarity=5, y_offset=-1))
    for i in range(5):
        ghostfire_veg.append(register_nbt_feature(f"dim_ghostfire_gaoshu_{i}", f"gaoshu_{i}", rarity=10, y_offset=-1))
    for i in range(2):
        ghostfire_veg.append(register_nbt_feature(f"dim_ghostfire_gufen{i}", f"gufen{i}", rarity=90, y_offset=-9))
    ghostfire_veg.append(register_nbt_feature("dim_ghostfire_zhenhunbei", "zhenhunbei", rarity=140, y_offset=0))
    ghostfire_veg.append(register_nbt_feature("dim_ghostfire_luanzanggang", "luanzanggang", rarity=140, y_offset=0))

    # Silent Plain (dm303327100): sparse huaishu0..3 (1%), flora + gufen0..1 + zhenhunbei + suihunlong + huyaojitan + posuihundeng0..5
    silent_veg = [f_reed, f_reed_tall, f_ghost_grass, f_wrong_soul_grass, f_wrong_soul_flower, f_wrong_soul_ore, f_dark_soul_ore]
    for i in range(4):
        silent_veg.append(register_nbt_feature(f"dim_silent_huaishu{i}", f"huaishu{i}", rarity=80, y_offset=-1))
    for i in range(2):
        silent_veg.append(register_nbt_feature(f"dim_silent_gufen{i}", f"gufen{i}", rarity=90, y_offset=-9))
    silent_veg.append(register_nbt_feature("dim_silent_zhenhunbei", "zhenhunbei", rarity=180, y_offset=0))
    silent_veg.append(register_nbt_feature("dim_silent_suihunlong", "suihunlong", rarity=140, y_offset=0))
    silent_veg.append(register_nbt_feature("dim_silent_huyaojitan", "huyaojitan", rarity=180, y_offset=0))
    for i in range(6):
        silent_veg.append(register_nbt_feature(f"dim_silent_posuihundeng{i}", f"posuihundeng{i}", rarity=160, y_offset=0))

    # Fengdu Ruins (dm154185337): huaishu0..3 (10%), flora (ethereal + higan_flower + rebirth_ore) + zhenhunbei + fengdufeixu0..4 (2 at y-8)
    fengdu_veg = [f_reed, f_reed_tall, f_ghost_grass, f_ethereal_grass, f_ethereal_flower, f_higan_flower, f_wrong_soul_ore, f_rebirth_ore]
    for i in range(4):
        fengdu_veg.append(register_nbt_feature(f"dim_fengdu_huaishu{i}", f"huaishu{i}", rarity=10, y_offset=-1))
    fengdu_veg.append(register_nbt_feature("dim_fengdu_zhenhunbei", "zhenhunbei", rarity=180, y_offset=0))
    for i in range(5):
        yoff = -8 if i == 2 else 0
        fengdu_veg.append(register_nbt_feature(f"dim_fengdu_fengdufeixu{i}", f"fengdufeixu{i}", rarity=80, y_offset=yoff))

    # Naihe Bridge (dm1238166703): crimson Forgetfulness River (bridge placed by DimensionStructureService)
    naihe_veg = [f_higan_flower]

    # Underworld (dm382184126): dark-crimson underworld sea & gloomy islands
    underworld_veg = [f_reed, f_ghost_grass, f_wrong_soul_grass, f_higan_flower, f_wrong_soul_ore, f_rebirth_ore]

    # Overworld forest peach trees (w_taoshu_0..4 at 0.5%, p_taoshu_0..4 at 0.1%)
    ow_peach_trees = []
    for i in range(5):
        ow_peach_trees.append(register_nbt_feature(f"overworld_w_taoshu_{i}", f"w_taoshu_{i}", rarity=200, y_offset=-1))
        ow_peach_trees.append(register_nbt_feature(f"overworld_p_taoshu_{i}", f"p_taoshu_{i}", rarity=500, y_offset=-1))
    write_json(DATA / "forge/biome_modifier/overworld_peach_trees.json", {
        "type": "forge:add_features",
        "biomes": "#minecraft:is_forest",
        "features": ow_peach_trees,
        "step": "vegetal_decoration"
    })

    # --- 3. Write all 10 noise_settings, biomes, and dimension JSONs ---
    dims = [
        # (key, archetype, def_blk, top_blk, mid_blk, sea_floor, patch_blk, patch_max,
        #  temp, downfall, precip, water, sky, fog, grass, foliage, ores, veg, particle)
        ("boar_forest", "lowlands", "minecraft:stone", "minecraft:grass_block", "minecraft:dirt", "minecraft:gravel",
         "minecraft:dirt_path", 1.0,
         0.7, 0.8, True, "#52c596", "#78a7ff", "#52c596", "#59c93c", "#4eb832", tier1_ores, boar_veg, None),

        ("jingyang_ridge", "lowlands", "minecraft:stone", "minecraft:grass_block", "minecraft:dirt", "minecraft:gravel",
         "minecraft:dirt_path", 1.0,
         1.2, 0.0, False, "#ffdca9", "#ffdca9", "#ffdca9", "#bfb755", "#aea42a", tier1_ores, jingyang_veg, None),

        ("peach_island", "lowlands", "minecraft:stone", "minecraft:grass_block", "minecraft:dirt", "minecraft:gravel",
         "minecraft:mossy_cobblestone", 1.0,
         0.7, 0.8, True, "#ffa9af", "#ffc6cc", "#ffa9af", "#68c958", "#5ab84c", tier1_ores, peach_veg, None),

        ("sword_tomb", "mesa_bryce", "minecraft:stone", "minecraft:podzol", "minecraft:cobblestone", "minecraft:gravel",
         None, 0.0,
         1.5, 0.0, False, "#edb84c", "#d6b06b", "#edb84c", "#90814d", "#9e814d", sword_tomb_ores, sword_veg, None),

        ("demon_seal", "ocean_basin", "minecraft:netherrack", "minecraft:netherrack", "minecraft:netherrack", "minecraft:netherrack",
         None, 0.0,
         0.8, 0.0, False, "#ff0000", "#550000", "#880000", "#6a3a3a", "#6a3a3a", [], demon_veg,
         {"options": {"type": "minecraft:ash"}, "probability": 0.015}),

        ("ghostfire_forest", "dark_forest", "weird_chronicles:gloomy_stone", "weird_chronicles:gloomy_grass",
         "weird_chronicles:gloomy_dirt", "weird_chronicles:gloomy_gravel", "weird_chronicles:gloomy_dirt", 0.5,
         0.5, 0.4, False, "#f7ff67", "#2c3322", "#6e7330", "#4b5a3a", "#3d4c2f", [], ghostfire_veg,
         {"options": {"type": "minecraft:ash"}, "probability": 0.02}),

        ("silent_plain", "flat_plains", "weird_chronicles:gloomy_stone", "weird_chronicles:gloomy_grass",
         "weird_chronicles:gloomy_dirt", "weird_chronicles:gloomy_gravel", "weird_chronicles:gloomy_dirt", 0.5,
         0.5, 0.2, False, "#ffc727", "#3a3120", "#8f7122", "#59533a", "#4e4931", [], silent_veg,
         {"options": {"type": "minecraft:crimson_spore"}, "probability": 0.025}),

        ("fengdu_ruins", "swampland", "weird_chronicles:gloomy_stone", "weird_chronicles:gloomy_grass",
         "weird_chronicles:gloomy_dirt", "weird_chronicles:gloomy_gravel", "weird_chronicles:gloomy_dirt", 0.5,
         0.6, 0.5, False, "#ff8727", "#361e12", "#8f4a19", "#5c4334", "#4d382c", [], fengdu_veg,
         {"options": {"type": "minecraft:crimson_spore"}, "probability": 0.04}),

        ("naihe_bridge", "ocean_basin", "weird_chronicles:gloomy_stone", "weird_chronicles:gloomy_grass",
         "weird_chronicles:gloomy_dirt", "weird_chronicles:gloomy_gravel", None, 0.0,
         0.5, 0.3, False, "#c7372f", "#2b1214", "#70201d", "#4a3030", "#4a3030", [], naihe_veg,
         {"options": {"type": "minecraft:ash"}, "probability": 0.02}),

        ("underworld", "archipelago", "weird_chronicles:gloomy_stone", "weird_chronicles:gloomy_grass",
         "weird_chronicles:gloomy_dirt", "weird_chronicles:gloomy_gravel", None, 0.0,
         0.4, 0.3, False, "#871737", "#1d0912", "#4d1022", "#3e2230", "#3e2230", [], underworld_veg,
         {"options": {"type": "minecraft:ash"}, "probability": 0.03}),
    ]

    for (key, arch, def_blk, top_blk, mid_blk, sea_floor, patch_blk, patch_max,
         temp, downfall, precip, water, sky, fog, grass, foliage, ores, veg, particle) in dims:
        # noise_settings
        ns = make_noise_settings(arch, def_blk, top_blk, mid_blk, sea_floor, patch_blk, patch_max)
        write_json(DATA / f"worldgen/noise_settings/{key}.json", ns)
        # biome
        bm = make_biome(key, temp, downfall, precip, water, sky, fog, grass, foliage, ores, veg, particle)
        write_json(DATA / f"worldgen/biome/{key}.json", bm)
        # dimension
        dim_json = {
            "type": f"weird_chronicles:{key}",
            "generator": {
                "type": "minecraft:noise",
                "settings": f"weird_chronicles:{key}",
                "biome_source": {
                    "type": "minecraft:fixed",
                    "biome": f"weird_chronicles:{key}"
                }
            }
        }
        write_json(DATA / f"dimension/{key}.json", dim_json)
        print(f"  [DIM] {key:18s} | terrain={arch:12s} | base={def_blk:30s} | ores={len(ores)} | vegetal={len(veg)}")

    print("=== M18 Custom Terrain & Worldgen Complete ===")


if __name__ == "__main__":
    main()
