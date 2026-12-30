import json
import os
import re
import zipfile

SRC_ZIP = "/working_dir/c_21ea969abea0a864/user_uploaded_files/ttl=63d/user_uploaded/怪异录_全解密.zip"
PROJ = "/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port"
JAVA_DIR = os.path.join(PROJ, "src/main/java/com/weirdchronicles")
RES_DIR = os.path.join(PROJ, "src/main/resources")
ASSETS_DIR = os.path.join(RES_DIR, "assets/weird_chronicles")
DATA_DIR = os.path.join(RES_DIR, "data/weird_chronicles")

RP_ROOT = "decrypted_packs/resource_packs/4643682169380159866_resource_packs_WeirdChroniclesRes"

# Strip Bedrock player-skeleton wrapper bones
WRAPPER_BONES = {"root", "waist", "body", "rightArm", "rightItem"}
# Rigid-body translation bringing Bedrock rightItem pivot [-6, 15, 1] -> [0, 0, 0]
SHIFT = (6.0, -15.0, -1.0)


def shift_vec3(v):
    return [round(float(v[0]) + SHIFT[0], 5), round(float(v[1]) + SHIFT[1], 5), round(float(v[2]) + SHIFT[2], 5)]


def convert_weapon_geo(geom_entry, item_id):
    desc = dict(geom_entry.get("description", {}))
    desc["identifier"] = f"geometry.weird_chronicles_{item_id}"
    new_bones = []
    for bone in geom_entry.get("bones", []):
        name = bone.get("name", "")
        if name in WRAPPER_BONES:
            continue
        nb = dict(bone)
        if nb.get("parent") in WRAPPER_BONES:
            nb.pop("parent", None)
        if "pivot" in nb and isinstance(nb["pivot"], list) and len(nb["pivot"]) == 3:
            nb["pivot"] = shift_vec3(nb["pivot"])
        if "cubes" in nb:
            new_cubes = []
            for c in nb["cubes"]:
                nc = dict(c)
                if "origin" in nc and isinstance(nc["origin"], list) and len(nc["origin"]) == 3:
                    nc["origin"] = shift_vec3(nc["origin"])
                if "pivot" in nc and isinstance(nc["pivot"], list) and len(nc["pivot"]) == 3:
                    nc["pivot"] = shift_vec3(nc["pivot"])
                new_cubes.append(nc)
            nb["cubes"] = new_cubes
        new_bones.append(nb)
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": desc,
                "bones": new_bones,
            }
        ],
    }


def make_builtin_entity_item_model():
    return {
        "parent": "builtin/entity",
        "gui_light": "front",
        "display": {
            "thirdperson_righthand": {
                "rotation": [0, 0, 0],
                "translation": [0, 0, 0],
                "scale": [0.85, 0.85, 0.85],
            },
            "thirdperson_lefthand": {
                "rotation": [0, 0, 0],
                "translation": [0, 0, 0],
                "scale": [0.85, 0.85, 0.85],
            },
            "firstperson_righthand": {
                "rotation": [-12, 5, 0],
                "translation": [1.5, 2.0, -1.0],
                "scale": [0.75, 0.75, 0.75],
            },
            "firstperson_lefthand": {
                "rotation": [-12, 5, 0],
                "translation": [1.5, 2.0, -1.0],
                "scale": [0.75, 0.75, 0.75],
            },
            "ground": {
                "rotation": [0, 0, 45],
                "translation": [0, 3, 0],
                "scale": [0.55, 0.55, 0.55],
            },
            "gui": {
                "rotation": [30, 135, 0],
                "translation": [0, 0, 0],
                "scale": [0.55, 0.55, 0.55],
            },
            "fixed": {
                "rotation": [0, 90, 0],
                "translation": [0, 0, 0],
                "scale": [0.65, 0.65, 0.65],
            },
        },
    }


def export_3d_weapons_assets():
    geo_item_dir = os.path.join(ASSETS_DIR, "geo/item")
    tex_item_dir = os.path.join(ASSETS_DIR, "textures/item/model")
    anim_item_dir = os.path.join(ASSETS_DIR, "animations/item")
    model_item_dir = os.path.join(ASSETS_DIR, "models/item")
    os.makedirs(geo_item_dir, exist_ok=True)
    os.makedirs(tex_item_dir, exist_ok=True)
    os.makedirs(anim_item_dir, exist_ok=True)

    weapon_meta = {}  # item_id -> texture_stem

    with zipfile.ZipFile(SRC_ZIP) as z:
        # 1. Read attachables to get exact item_id -> geo_id & texture_stem mapping
        for name in sorted(z.namelist()):
            if "/attachables/" in name and name.endswith(".json"):
                raw = re.sub(r"//.*", "", z.read(name).decode("utf-8", errors="replace"))
                data = json.loads(raw)
                desc = data.get("minecraft:attachable", {}).get("description", {})
                ident = desc.get("identifier", "")
                if any(k in ident for k in ("helmet", "chestplate", "leggings", "boots")):
                    continue
                item_id = ident.split(":")[-1]
                tex_path = desc.get("textures", {}).get("default", "")
                tex_stem = tex_path.split("/")[-1]
                geo_id = desc.get("geometry", {}).get("default", "")
                weapon_meta[item_id] = (geo_id, tex_stem)

        # 2. Extract all 34 weapon geometries individually
        raw_geo = re.sub(
            r"//.*",
            "",
            z.read(f"{RP_ROOT}/models/entity/weird_chronicles/weird_chronicles_item.json").decode("utf-8"),
        )
        geo_all = json.loads(raw_geo)
        by_gid = {g["description"]["identifier"]: g for g in geo_all["minecraft:geometry"]}

        geo_exported = 0
        for item_id, (geo_id, tex_stem) in sorted(weapon_meta.items()):
            g = by_gid.get(geo_id)
            if not g:
                raise RuntimeError(f"Missing geometry {geo_id} for {item_id}")
            converted = convert_weapon_geo(g, item_id)
            with open(os.path.join(geo_item_dir, f"{item_id}.geo.json"), "w", encoding="utf-8") as f:
                json.dump(converted, f, ensure_ascii=False, indent=2)
            # Update item model JSON to builtin/entity for GeckoLib 4 GeoItemRenderer
            with open(os.path.join(model_item_dir, f"{item_id}.json"), "w", encoding="utf-8") as f:
                json.dump(make_builtin_entity_item_model(), f, ensure_ascii=False, indent=2)
            geo_exported += 1

        # 3. Export all 19 3D item textures
        tex_exported = 0
        for tex_stem in sorted({v[1] for v in weapon_meta.values()}):
            src_png = f"{RP_ROOT}/textures/models/weird_chronicles/{tex_stem}.png"
            with open(os.path.join(tex_item_dir, f"{tex_stem}.png"), "wb") as f:
                f.write(z.read(src_png))
            tex_exported += 1

        # 4. Export stone_ring_sword flame-ring animation + default static idle animation
        raw_anim = re.sub(
            r"//.*",
            "",
            z.read(f"{RP_ROOT}/animations/weird_chronicles/weird_chronicles_item.json").decode("utf-8"),
        )
        anim_all = json.loads(raw_anim)
        stone_anim = {
            "format_version": "1.8.0",
            "animations": {
                "effect_stone_ring_sword": anim_all["animations"]["animation.weird_chronicles_item.effect_stone_ring_sword"]
            },
        }
        with open(os.path.join(anim_item_dir, "stone_ring_sword.animation.json"), "w", encoding="utf-8") as f:
            json.dump(stone_anim, f, ensure_ascii=False, indent=2)

        default_anim = {
            "format_version": "1.8.0",
            "animations": {
                "idle": {
                    "loop": True,
                    "animation_length": 1.0,
                    "bones": {},
                }
            },
        }
        with open(os.path.join(anim_item_dir, "default_weapon.animation.json"), "w", encoding="utf-8") as f:
            json.dump(default_anim, f, ensure_ascii=False, indent=2)

    print(f"Exported {geo_exported} 3D weapon/tool geos + models, {tex_exported} textures, 2 animation files.")
    return weapon_meta


def write_geo_weapon_java_classes():
    item_pkg = os.path.join(JAVA_DIR, "item")
    renderer_pkg = os.path.join(JAVA_DIR, "client/renderer")
    os.makedirs(item_pkg, exist_ok=True)
    os.makedirs(renderer_pkg, exist_ok=True)

    # 1. WeirdGeoItemModel.java
    model_java = """package com.weirdchronicles.client.renderer;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.item.IWeirdGeoWeapon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

public class WeirdGeoItemModel<T extends Item & GeoAnimatable & IWeirdGeoWeapon> extends GeoModel<T> {
    @Override
    public ResourceLocation getModelResource(T animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "geo/item/" + animatable.getModelId() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/item/model/" + animatable.getTextureStem() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        String animFile = animatable.hasLoopEffect() ? animatable.getModelId() : "default_weapon";
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "animations/item/" + animFile + ".animation.json");
    }
}
"""
    with open(os.path.join(renderer_pkg, "WeirdGeoItemModel.java"), "w", encoding="utf-8") as f:
        f.write(model_java)

    # 2. WeirdGeoItemRenderer.java
    renderer_java = """package com.weirdchronicles.client.renderer;

import com.weirdchronicles.item.IWeirdGeoWeapon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import javax.annotation.Nullable;

public class WeirdGeoItemRenderer<T extends Item & GeoAnimatable & IWeirdGeoWeapon> extends GeoItemRenderer<T> {
    public WeirdGeoItemRenderer() {
        super(new WeirdGeoItemModel<>());
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
"""
    with open(os.path.join(renderer_pkg, "WeirdGeoItemRenderer.java"), "w", encoding="utf-8") as f:
        f.write(renderer_java)

    # 3. IWeirdGeoWeapon.java
    iface_java = """package com.weirdchronicles.item;

public interface IWeirdGeoWeapon {
    String getModelId();
    String getTextureStem();
    boolean hasLoopEffect();
}
"""
    with open(os.path.join(item_pkg, "IWeirdGeoWeapon.java"), "w", encoding="utf-8") as f:
        f.write(iface_java)

    # 4. Four concrete tool/weapon classes: Sword, Axe, Pickaxe, Shovel
    tool_specs = [
        ("WeirdGeoSwordItem", "SwordItem", "int attackDamageModifier, float attackSpeedModifier", "tier, attackDamageModifier, attackSpeedModifier, properties"),
        ("WeirdGeoAxeItem", "AxeItem", "float attackDamageModifier, float attackSpeedModifier", "tier, attackDamageModifier, attackSpeedModifier, properties"),
        ("WeirdGeoPickaxeItem", "PickaxeItem", "int attackDamageModifier, float attackSpeedModifier", "tier, attackDamageModifier, attackSpeedModifier, properties"),
        ("WeirdGeoShovelItem", "ShovelItem", "float attackDamageModifier, float attackSpeedModifier", "tier, attackDamageModifier, attackSpeedModifier, properties"),
    ]
    for cls_name, parent_cls, ctor_params, super_args in tool_specs:
        code = f"""package com.weirdchronicles.item;

import com.weirdchronicles.client.renderer.WeirdGeoItemRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.{parent_cls};
import net.minecraft.world.item.Tier;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

public class {cls_name} extends {parent_cls} implements GeoItem, IWeirdGeoWeapon {{
    private static final RawAnimation EFFECT_STONE_RING = RawAnimation.begin().thenLoop("effect_stone_ring_sword");
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelId;
    private final String textureStem;
    private final boolean loopEffect;

    public {cls_name}(String modelId, String textureStem, boolean loopEffect, Tier tier, {ctor_params}, Properties properties) {{
        super({super_args});
        this.modelId = modelId;
        this.textureStem = textureStem;
        this.loopEffect = loopEffect;
    }}

    @Override
    public String getModelId() {{
        return modelId;
    }}

    @Override
    public String getTextureStem() {{
        return textureStem;
    }}

    @Override
    public boolean hasLoopEffect() {{
        return loopEffect;
    }}

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {{
        consumer.accept(new IClientItemExtensions() {{
            private WeirdGeoItemRenderer<{cls_name}> renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {{
                if (this.renderer == null) {{
                    this.renderer = new WeirdGeoItemRenderer<>();
                }}
                return this.renderer;
            }}
        }});
    }}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {{
        controllers.add(new AnimationController<>(this, "idle_controller", 0, state -> {{
            if (this.loopEffect) {{
                return state.setAndContinue(EFFECT_STONE_RING);
            }}
            return state.setAndContinue(IDLE_ANIM);
        }}));
    }}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {{
        return this.cache;
    }}
}}
"""
        with open(os.path.join(item_pkg, f"{cls_name}.java"), "w", encoding="utf-8") as f:
            f.write(code)
    print("Wrote 7 GeckoLib 4 3D weapon/tool Java classes.")


def patch_mod_items(weapon_meta):
    mod_items_path = os.path.join(JAVA_DIR, "registry/ModItems.java")
    with open(mod_items_path, "r", encoding="utf-8") as f:
        src = f.read()

    # Add imports if not present
    needed_imports = [
        "import com.weirdchronicles.item.WeirdGeoAxeItem;",
        "import com.weirdchronicles.item.WeirdGeoPickaxeItem;",
        "import com.weirdchronicles.item.WeirdGeoShovelItem;",
        "import com.weirdchronicles.item.WeirdGeoSwordItem;",
    ]
    for imp in needed_imports:
        if imp not in src:
            src = src.replace("import com.weirdchronicles.WeirdChroniclesMod;\n", f"import com.weirdchronicles.WeirdChroniclesMod;\n{imp}\n", 1)

    replaced = 0
    for item_id, (_, tex_stem) in sorted(weapon_meta.items()):
        # Match: ITEMS.register("<item_id>", () -> new SwordItem(Tiers.DIAMOND, <dmg>, -2.4f, <props>))
        pat = re.compile(
            rf'ITEMS\.register\("{re.escape(item_id)}",\s*\(\)\s*->\s*new\s+SwordItem\(Tiers\.DIAMOND,\s*(\d+),\s*(-?[\d.]+f),\s*([^)]+\))'
        )
        m = pat.search(src)
        if not m:
            raise RuntimeError(f"Could not find registration for {item_id} in ModItems.java")
        dmg = int(m.group(1))
        props = m.group(3)
        loop_flag = "true" if item_id == "stone_ring_sword" else "false"
        if item_id.endswith("_axe"):
            rep = f'ITEMS.register("{item_id}", () -> new WeirdGeoAxeItem("{item_id}", "{tex_stem}", {loop_flag}, Tiers.DIAMOND, {dmg}f, -3.0f, {props}'
        elif item_id.endswith("_pickaxe"):
            rep = f'ITEMS.register("{item_id}", () -> new WeirdGeoPickaxeItem("{item_id}", "{tex_stem}", {loop_flag}, Tiers.DIAMOND, {dmg}, -2.8f, {props}'
        elif item_id.endswith("_shovel"):
            rep = f'ITEMS.register("{item_id}", () -> new WeirdGeoShovelItem("{item_id}", "{tex_stem}", {loop_flag}, Tiers.DIAMOND, {dmg}f, -3.0f, {props}'
        else:
            rep = f'ITEMS.register("{item_id}", () -> new WeirdGeoSwordItem("{item_id}", "{tex_stem}", {loop_flag}, Tiers.DIAMOND, {dmg}, -2.4f, {props}'
        src = pat.sub(rep, src, count=1)
        replaced += 1

    with open(mod_items_path, "w", encoding="utf-8") as f:
        f.write(src)
    print(f"Patched {replaced}/34 weapon/tool registrations in ModItems.java.")


def upgrade_void_dimensions_and_structure_service():
    # 1. Switch demon_seal.json and naihe_bridge.json to clean void flat generators
    for dim_id in ("demon_seal", "naihe_bridge"):
        dim_json_path = os.path.join(DATA_DIR, f"dimension/{dim_id}.json")
        void_dim = {
            "type": f"weird_chronicles:{dim_id}",
            "generator": {
                "type": "minecraft:flat",
                "settings": {
                    "biome": "minecraft:the_void",
                    "lakes": False,
                    "features": False,
                    "layers": [],
                    "structure_overrides": [],
                },
            },
        }
        with open(dim_json_path, "w", encoding="utf-8") as f:
            json.dump(void_dim, f, ensure_ascii=False, indent=2)
    print("Switched demon_seal.json and naihe_bridge.json to void flat generators.")

    # 2. Write DimensionStructureService.java
    dim_pkg = os.path.join(JAVA_DIR, "dimension")
    os.makedirs(dim_pkg, exist_ok=True)
    service_java = """package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Optional;

/**
 * Places dimension-specific .nbt structures (converted from NetEase .mcstructure)
 * once per ServerLevel and persists completion state in SavedData.
 *
 * - demon_seal (封魔塔): exact 4x4 chunk grid fengmo_0..15 at (0..48, 0, 0..48)
 * - naihe_bridge (奈何桥畔): exact 2x2 chunk grid naiheqiao_1..4 at (0..16, 63, 0..16)
 * - 7 exploration dimensions: signature landmark structures around spawn surface
 */
public class DimensionStructureService {

    public static void ensureDimensionStructures(ServerLevel level, String dimKeyName) {
        if (level == null || dimKeyName == null || "overworld".equals(dimKeyName)) {
            return;
        }
        PlacementState state = level.getDataStorage().computeIfAbsent(
                PlacementState::load,
                PlacementState::new,
                "weird_chronicles_dim_structures"
        );
        if (state.isPlaced()) {
            return;
        }

        switch (dimKeyName) {
            case "demon_seal" -> placeDemonSealTower(level);
            case "naihe_bridge" -> placeNaiheBridge(level);
            case "boar_forest" -> {
                placeAtSurface(level, "lierenfang", 24, 24);
                placeAtSurface(level, "touliezhe", -48, 32);
                placeAtSurface(level, "yezhuchaoxue", 64, -48);
            }
            case "jingyang_ridge" -> {
                placeAtSurface(level, "jiuguan", 24, 24);
                placeAtSurface(level, "shanzaiqianxian", -56, 40);
                placeAtSurface(level, "jushi", 72, -40);
            }
            case "peach_island" -> {
                placeAtSurface(level, "nongyuantianju", 24, 24);
                placeAtSurface(level, "nupufang", -52, 36);
                place2x2AtSurface(level, "juxingtaoshu_0", "juxingtaoshu_1", "juxingtaoshu_2", "juxingtaoshu_3", 64, -64);
            }
            case "sword_tomb" -> {
                place2x2AtSurface(level, "jiange_0", "jiange_1", "jiange_2", "jiange_3", 24, 24);
                placeAtSurface(level, "fengjiantai", -64, -48);
            }
            case "ghostfire_forest" -> {
                placeAtSurface(level, "zhenhunbei", 20, 20);
                placeAtSurface(level, "luanzanggang", -56, 40);
                placeAtSurface(level, "gufen0", 56, -40);
                placeAtSurface(level, "gufen1", -48, -56);
            }
            case "silent_plain" -> {
                placeAtSurface(level, "zhenhunbei", 20, 20);
                placeAtSurface(level, "suihunlong", -56, 36);
                placeAtSurface(level, "huyaojitan", 64, -52);
            }
            case "fengdu_ruins" -> {
                placeAtSurface(level, "zhenhunbei", 20, 20);
                place2x2AtSurface(level, "zhongkuijitan_1", "zhongkuijitan_2", "zhongkuijitan_3", "zhongkuijitan_4", 64, -64);
                placeAtSurface(level, "fengdufeixu0", -52, 32);
                placeAtSurface(level, "fengdufeixu1", -52, -48);
            }
            default -> {
                // underworld or other open dimension without fixed landmark override
            }
        }

        state.markPlaced();
    }

    private static void placeDemonSealTower(ServerLevel level) {
        // Exact coordinates from netease_feature_rules_merge/WeirdChroniclesBeh.json (dm182807940)
        int index = 0;
        for (int z = 0; z <= 48; z += 16) {
            for (int x = 0; x <= 48; x += 16) {
                placeStructure(level, "fengmo_" + index, new BlockPos(x, 0, z));
                index++;
            }
        }
    }

    private static void placeNaiheBridge(ServerLevel level) {
        // Exact coordinates from netease_feature_rules_merge/WeirdChroniclesBeh.json (dm1238166703)
        placeStructure(level, "naiheqiao_1", new BlockPos(0, 63, 0));
        placeStructure(level, "naiheqiao_2", new BlockPos(0, 63, 16));
        placeStructure(level, "naiheqiao_3", new BlockPos(16, 63, 0));
        placeStructure(level, "naiheqiao_4", new BlockPos(16, 63, 16));
    }

    private static void placeAtSurface(ServerLevel level, String structureName, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int y = Math.max(level.getMinBuildHeight() + 4, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
        placeStructure(level, structureName, new BlockPos(x, y, z));
    }

    private static void place2x2AtSurface(ServerLevel level, String s00, String s10, String s01, String s11, int baseX, int baseZ) {
        level.getChunk(baseX >> 4, baseZ >> 4);
        int y = Math.max(level.getMinBuildHeight() + 4, level.getHeight(Heightmap.Types.WORLD_SURFACE, baseX + 16, baseZ + 16) - 1);
        placeStructure(level, s00, new BlockPos(baseX, y, baseZ));
        placeStructure(level, s10, new BlockPos(baseX + 16, y, baseZ));
        placeStructure(level, s01, new BlockPos(baseX, y, baseZ + 16));
        placeStructure(level, s11, new BlockPos(baseX + 16, y, baseZ + 16));
    }

    private static void placeStructure(ServerLevel level, String structureName, BlockPos origin) {
        ResourceLocation id = new ResourceLocation(WeirdChroniclesMod.MOD_ID, structureName);
        Optional<StructureTemplate> opt = level.getStructureManager().get(id);
        if (opt.isEmpty()) {
            WeirdChroniclesMod.LOGGER.warn("Missing structure template: {}", id);
            return;
        }
        // Ensure target chunks are loaded before placement
        for (int dx = 0; dx <= 16; dx += 16) {
            for (int dz = 0; dz <= 16; dz += 16) {
                level.getChunk((origin.getX() + dx) >> 4, (origin.getZ() + dz) >> 4);
            }
        }
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(false);
        opt.get().placeInWorld(level, origin, origin, settings, level.random, 2);
    }

    public static class PlacementState extends SavedData {
        private boolean placed = false;

        public boolean isPlaced() {
            return placed;
        }

        public void markPlaced() {
            this.placed = true;
            this.setDirty();
        }

        public static PlacementState load(CompoundTag tag) {
            PlacementState s = new PlacementState();
            s.placed = tag.getBoolean("placed");
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("placed", placed);
            return tag;
        }
    }
}
"""
    with open(os.path.join(dim_pkg, "DimensionStructureService.java"), "w", encoding="utf-8") as f:
        f.write(service_java)

    # 3. Hook DimensionStructureService into IncreaseAndAppraisalService.teleportToDimension
    ias_path = os.path.join(JAVA_DIR, "service/IncreaseAndAppraisalService.java")
    with open(ias_path, "r", encoding="utf-8") as f:
        ias = f.read()

    imp_line = "import com.weirdchronicles.dimension.DimensionStructureService;"
    if imp_line not in ias:
        ias = ias.replace("import com.weirdchronicles.registry.ModDimensions;\n", f"import com.weirdchronicles.registry.ModDimensions;\n{imp_line}\n", 1)

    hook_call = "        DimensionStructureService.ensureDimensionStructures(target, dimKeyName);\n"
    if hook_call not in ias:
        anchor = "        ServerLevel target = player.getServer().getLevel(targetKey);\n        if (target == null) return;\n"
        if anchor not in ias:
            raise RuntimeError("Could not find teleportToDimension anchor in IncreaseAndAppraisalService.java")
        ias = ias.replace(anchor, anchor + "\n" + hook_call, 1)

    with open(ias_path, "w", encoding="utf-8") as f:
        f.write(ias)
    print("Wrote DimensionStructureService.java and hooked into IncreaseAndAppraisalService.teleportToDimension.")


if __name__ == "__main__":
    weapon_meta = export_3d_weapons_assets()
    write_geo_weapon_java_classes()
    patch_mod_items(weapon_meta)
    upgrade_void_dimensions_and_structure_service()
    print("M10 COMPLETE.")
