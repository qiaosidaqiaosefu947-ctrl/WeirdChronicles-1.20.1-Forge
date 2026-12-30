package com.weirdchronicles.registry;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.LinkedHashMap;
import java.util.Map;

public class ModDimensions {
    public static final Map<String, ResourceKey<Level>> ALL = new LinkedHashMap<>();

    // Tier 1 | 野猪林 (NetEase dimId: 168704030)
    public static final ResourceKey<Level> BOAR_FOREST = register("boar_forest");
    public static final ResourceKey<DimensionType> BOAR_FOREST_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "boar_forest"));
    // Tier 1 | 景阳冈 (NetEase dimId: 169126609)
    public static final ResourceKey<Level> JINGYANG_RIDGE = register("jingyang_ridge");
    public static final ResourceKey<DimensionType> JINGYANG_RIDGE_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "jingyang_ridge"));
    // Tier 1 | 桃花岛 (NetEase dimId: 1551336042)
    public static final ResourceKey<Level> PEACH_ISLAND = register("peach_island");
    public static final ResourceKey<DimensionType> PEACH_ISLAND_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "peach_island"));
    // Tier 1 | 剑冢 (NetEase dimId: 174387273)
    public static final ResourceKey<Level> SWORD_TOMB = register("sword_tomb");
    public static final ResourceKey<DimensionType> SWORD_TOMB_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "sword_tomb"));
    // Tier 1 | 封魔 (NetEase dimId: 182807940)
    public static final ResourceKey<Level> DEMON_SEAL = register("demon_seal");
    public static final ResourceKey<DimensionType> DEMON_SEAL_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "demon_seal"));
    // Tier 2 | 鬼火之森 (NetEase dimId: 696058471)
    public static final ResourceKey<Level> GHOSTFIRE_FOREST = register("ghostfire_forest");
    public static final ResourceKey<DimensionType> GHOSTFIRE_FOREST_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "ghostfire_forest"));
    // Tier 2 | 寂静平原 (NetEase dimId: 303327100)
    public static final ResourceKey<Level> SILENT_PLAIN = register("silent_plain");
    public static final ResourceKey<DimensionType> SILENT_PLAIN_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "silent_plain"));
    // Tier 2 | 酆都废墟 (NetEase dimId: 154185337)
    public static final ResourceKey<Level> FENGDU_RUINS = register("fengdu_ruins");
    public static final ResourceKey<DimensionType> FENGDU_RUINS_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "fengdu_ruins"));
    // Tier 2 | 奈何桥畔 (NetEase dimId: 1238166703)
    public static final ResourceKey<Level> NAIHE_BRIDGE = register("naihe_bridge");
    public static final ResourceKey<DimensionType> NAIHE_BRIDGE_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "naihe_bridge"));
    // Tier 2 | 阴曹地府 (NetEase dimId: 382184126)
    public static final ResourceKey<Level> UNDERWORLD = register("underworld");
    public static final ResourceKey<DimensionType> UNDERWORLD_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation(WeirdChroniclesMod.MOD_ID, "underworld"));

    private static ResourceKey<Level> register(String id) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(WeirdChroniclesMod.MOD_ID, id));
        ALL.put(id, key);
        return key;
    }
}
