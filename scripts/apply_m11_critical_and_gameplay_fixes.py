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
BP_ROOT = "decrypted_packs/behavior_packs/4643682169380159866_behavior_packs_WeirdChroniclesBeh"

BOW_MAP = [
    ("weird_chronicles_hunter:bow", "hunter_bow", "猎人弓", 384, "BOW"),
    ("weird_chronicles_tungsten_steel:bow", "tungsten_steel_bow", "钨钢弓", 520, "BOW_ITEM"),
    ("weird_chronicles_heroic:bow", "heroic_bow", "侠客弓", 680, "BOW_ITEM_2"),
    ("weird_chronicles_black_iron:bow", "black_iron_bow", "玄铁弓", 850, "BOW_ITEM_3"),
    ("weird_chronicles_seal_demon:bow", "seal_demon_bow", "封魔弓", 1024, "BOW_ITEM_4"),
    ("weird_chronicles_wrong_soul:bow", "wrong_soul_bow", "冤魂弓", 1280, "BOW_ITEM_5"),
    ("weird_chronicles_rebirth:bow", "rebirth_bow", "轮回弓", 1560, "BOW_ITEM_6"),
]

DM_TO_DIM = {
    "dm168704030": "boar_forest",
    "dm169126609": "jingyang_ridge",
    "dm1551336042": "peach_island",
    "dm174387273": "sword_tomb",
    "dm182807940": "demon_seal",
    "dm696058471": "ghostfire_forest",
    "dm303327100": "silent_plain",
    "dm154185337": "fengdu_ruins",
    "dm1238166703": "naihe_bridge",
    "dm382184126": "underworld",
}

OVERWORLD_BIOME_TAGS = {
    "overworld", "overworld_generation", "forest", "forest_generation", "flower_forest",
    "plains", "birch", "taiga", "savanna", "swamp", "desert", "jungle", "hills", "mountain",
    "extreme_hills", "roofed", "mesa", "animal", "monster",
}


def fix_1_compile_errors_and_purify():
    p = os.path.join(JAVA_DIR, "combat/ActiveItemAndProjectileService.java")
    src = open(p, encoding="utf-8").read()

    # Fix L67 & L98 Double -> float compile errors
    old1 = """dmg = (float) player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                        .map(d -> Math.max(4.0, d.getCachedBonusDamage() / 2.0)).orElse(6.0);"""
    new1 = """dmg = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                        .map(d -> Math.max(4.0, d.getCachedBonusDamage() / 2.0)).orElse(6.0).floatValue();"""
    assert old1 in src, "Anchor 1 not found in ActiveItemAndProjectileService.java"
    src = src.replace(old1, new1, 1)

    old2 = """float dmg = (float) player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                    .map(d -> Math.max(8.0, d.getCachedBonusDamage())).orElse(8.0);"""
    new2 = """float dmg = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                    .map(d -> Math.max(8.0, d.getCachedBonusDamage())).orElse(8.0).floatValue();"""
    assert old2 in src, "Anchor 2 not found in ActiveItemAndProjectileService.java"
    src = src.replace(old2, new2, 1)

    # Add remove_effect support for talisman_purify / talisman_vitality
    if "remove_effect" not in src:
        imp_anchor = "import net.minecraft.world.effect.MobEffect;\n"
        if "MobEffectCategory" not in src:
            src = src.replace(imp_anchor, imp_anchor + "import net.minecraft.world.effect.MobEffectCategory;\n", 1)
        if "java.util.ArrayList" not in src and "java.util.*" not in src:
            src = src.replace("import java.util.Map;\n", "import java.util.ArrayList;\nimport java.util.List;\nimport java.util.Map;\n", 1)
        eff_anchor = """            if (projRoot.has("effect") && projRoot.get("effect").isJsonObject()) {"""
        purify_block = """            if (projRoot.has("remove_effect") && projRoot.get("remove_effect").isJsonArray()) {
                List<MobEffect> toRemove = new ArrayList<>();
                for (MobEffectInstance inst : player.getActiveEffects()) {
                    if (inst.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                        toRemove.add(inst.getEffect());
                    }
                }
                for (MobEffect me : toRemove) {
                    player.removeEffect(me);
                }
            }
"""
        assert eff_anchor in src, "eff_anchor not found"
        src = src.replace(eff_anchor, purify_block + eff_anchor, 1)

    open(p, "w", encoding="utf-8").write(src)
    print("[1/10] Fixed L67 & L98 Double->float compile errors + talisman_purify/vitality effect cleansing.")


def fix_2_demon_seal_tower_init():
    p = os.path.join(JAVA_DIR, "dimension/DemonSealTowerService.java")
    src = open(p, encoding="utf-8").read()
    # Find joinFloor method and ensureDimensionStructures(towerLevel, "demon_seal") right after towerLevel null check
    m = re.search(r'(ServerLevel\s+towerLevel\s*=\s*[^;]+;\s*if\s*\(towerLevel\s*==\s*null\)\s*return;)', src)
    assert m, "towerLevel anchor not found in DemonSealTowerService.java"
    call = '\n        DimensionStructureService.ensureDimensionStructures(towerLevel, "demon_seal");'
    if "DimensionStructureService.ensureDimensionStructures" not in src:
        src = src.replace(m.group(1), m.group(1) + call, 1)
    open(p, "w", encoding="utf-8").write(src)
    print("[2/10] Hooked DimensionStructureService.ensureDimensionStructures into DemonSealTowerService.joinFloor().")


def fix_3_beggar_quest_tag_7():
    p = os.path.join(JAVA_DIR, "entity/WeirdNpcEntity.java")
    new_code = """package com.weirdchronicles.entity;

import com.weirdchronicles.client.ClientScreenOpener;
import com.weirdchronicles.quest.QuestService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.registries.ForgeRegistries;

public class WeirdNpcEntity extends WeirdGeoEntity {
    public WeirdNpcEntity(EntityType<? extends PathfinderMob> type, Level level,
                          String geoFile, String textureFile, String animationFile,
                          String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
        this.setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null) {
            String id = key.toString();
            if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
                // WeirdChroniclesHUD.py L59-67: interacting with beggar completes quest tag 7
                if ("weird_chronicles:beggar".equals(id)) {
                    QuestService.triggerTag(sp, "7");
                }
            } else if (this.level().isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientScreenOpener.openStoreScreen(id));
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }
}
"""
    open(p, "w", encoding="utf-8").write(new_code)
    print("[3/10] Fixed WeirdNpcEntity.java so interacting with beggar triggers QuestService tag 7.")


def fix_4_unify_seven_bows():
    # 1. Update ModItems.java
    mi_path = os.path.join(JAVA_DIR, "registry/ModItems.java")
    mi = open(mi_path, encoding="utf-8").read()
    if "import net.minecraft.world.item.BowItem;" not in mi:
        mi = mi.replace("import net.minecraft.world.item.Item;\n", "import net.minecraft.world.item.BowItem;\nimport net.minecraft.world.item.Item;\n", 1)

    old_names_to_new = [
        ("BOW", "bow", "HUNTER_BOW", "hunter_bow", 384),
        ("BOW_ITEM", "bow_item", "TUNGSTEN_STEEL_BOW", "tungsten_steel_bow", 520),
        ("BOW_ITEM_2", "bow_item_2", "HEROIC_BOW", "heroic_bow", 680),
        ("BOW_ITEM_3", "bow_item_3", "BLACK_IRON_BOW", "black_iron_bow", 850),
        ("BOW_ITEM_4", "bow_item_4", "SEAL_DEMON_BOW", "seal_demon_bow", 1024),
        ("BOW_ITEM_5", "bow_item_5", "WRONG_SOUL_BOW", "wrong_soul_bow", 1280),
        ("BOW_ITEM_6", "bow_item_6", "REBIRTH_BOW", "rebirth_bow", 1560),
    ]
    for old_const, old_id, new_const, new_id, dur in old_names_to_new:
        pat = re.compile(
            rf'public static final RegistryObject<Item> {old_const} = ITEMS\.register\("{old_id}", \(\) -> new Item\(new Item\.Properties\(\)\.stacksTo\(64\)\)\);'
        )
        rep = f'public static final RegistryObject<Item> {new_const} = ITEMS.register("{new_id}", () -> new BowItem(new Item.Properties().durability({dur})));'
        assert pat.search(mi), f"Could not find {old_const} ({old_id}) in ModItems.java"
        mi = pat.sub(rep, mi, count=1)
    open(mi_path, "w", encoding="utf-8").write(mi)

    # 2. Update bow_config.json
    bc_path = os.path.join(DATA_DIR, "config/bow_config.json")
    bc = json.load(open(bc_path, encoding="utf-8"))
    new_bc = {}
    old_to_new_id = {old_k: f"weird_chronicles:{new_id}" for old_k, new_id, _, _, _ in BOW_MAP}
    for k, v in bc.items():
        new_bc[old_to_new_id.get(k, k)] = v
    json.dump(new_bc, open(bc_path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    # 3. Update all recipes referencing weird_chronicles_*:bow
    rec_dir = os.path.join(DATA_DIR, "recipes")
    rec_fixed = 0
    for fn in sorted(os.listdir(rec_dir)):
        if not fn.endswith(".json"):
            continue
        fp = os.path.join(rec_dir, fn)
        txt = open(fp, encoding="utf-8").read()
        orig = txt
        for old_k, new_id in old_to_new_id.items():
            txt = txt.replace(f'"{old_k}"', f'"{new_id}"')
        if txt != orig:
            open(fp, "w", encoding="utf-8").write(txt)
            rec_fixed += 1

    # 4. Export textures & item models for all 7 bows + clean up old bow*.json models
    tex_item_dir = os.path.join(ASSETS_DIR, "textures/item")
    mdl_item_dir = os.path.join(ASSETS_DIR, "models/item")
    with zipfile.ZipFile(SRC_ZIP) as z:
        for _, new_id, _, _, _ in BOW_MAP:
            base_src = f"{RP_ROOT}/textures/items/weird_chronicles/{new_id}.png"
            open(os.path.join(tex_item_dir, f"{new_id}.png"), "wb").write(z.read(base_src))
            for stage in (0, 1, 2):
                pull_src = f"{RP_ROOT}/textures/items/weird_chronicles/bow/{new_id}_{stage}.png"
                open(os.path.join(tex_item_dir, f"{new_id}_pulling_{stage}.png"), "wb").write(z.read(pull_src))
                pull_mdl = {
                    "parent": "item/bow",
                    "textures": {"layer0": f"weird_chronicles:item/{new_id}_pulling_{stage}"},
                }
                json.dump(pull_mdl, open(os.path.join(mdl_item_dir, f"{new_id}_pulling_{stage}.json"), "w", encoding="utf-8"), indent=2)

            base_mdl = {
                "parent": "item/bow",
                "textures": {"layer0": f"weird_chronicles:item/{new_id}"},
                "overrides": [
                    {"predicate": {"pulling": 1}, "model": f"weird_chronicles:item/{new_id}_pulling_0"},
                    {"predicate": {"pulling": 1, "pull": 0.65}, "model": f"weird_chronicles:item/{new_id}_pulling_1"},
                    {"predicate": {"pulling": 1, "pull": 0.9}, "model": f"weird_chronicles:item/{new_id}_pulling_2"},
                ],
            }
            json.dump(base_mdl, open(os.path.join(mdl_item_dir, f"{new_id}.json"), "w", encoding="utf-8"), indent=2)

    for old_f in ("bow.json", "bow_item.json", "bow_item_2.json", "bow_item_3.json", "bow_item_4.json", "bow_item_5.json", "bow_item_6.json"):
        op = os.path.join(mdl_item_dir, old_f)
        if os.path.isfile(op):
            os.remove(op)

    # 5. Update zh_cn.json with all 7 bow names
    lang_path = os.path.join(ASSETS_DIR, "lang/zh_cn.json")
    lang = json.load(open(lang_path, encoding="utf-8"))
    for _, new_id, zh_name, _, _ in BOW_MAP:
        lang[f"item.weird_chronicles.{new_id}"] = zh_name
    json.dump(lang, open(lang_path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print(f"[4/10] Unified all 7 bows as BowItem + textures/models/zh_cn + fixed {rec_fixed} recipes.")


def fix_5_spawn_rules_and_overworld_spawning():
    rules = []
    with zipfile.ZipFile(SRC_ZIP) as z:
        srs = sorted([n for n in z.namelist() if f"{BP_ROOT}/spawn_rules/" in n and n.endswith(".json")])
        for s in srs:
            raw = re.sub(r"//.*", "", z.read(s).decode("utf-8", errors="replace"))
            d = json.loads(raw)
            sr = d.get("minecraft:spawn_rules", {})
            ident = sr.get("description", {}).get("identifier", "")
            entity_id = ident.split(":")[-1]
            conds = sr.get("conditions", [])
            weight = 40
            min_c, max_c = 1, 2
            min_l, max_l = 0, 15
            dims = set()

            def scan_filter(node):
                if isinstance(node, list):
                    for item in node:
                        scan_filter(item)
                elif isinstance(node, dict):
                    if node.get("test") == "has_biome_tag" and node.get("operator", "==") == "==":
                        val = str(node.get("value", ""))
                        if val in DM_TO_DIM:
                            dims.add(DM_TO_DIM[val])
                        elif val in OVERWORLD_BIOME_TAGS:
                            dims.add("overworld")
                    for v in node.values():
                        if isinstance(v, (list, dict)):
                            scan_filter(v)

            for c in conds:
                if "minecraft:weight" in c:
                    weight = max(weight, int(c["minecraft:weight"].get("default", 40)))
                if "minecraft:herd" in c:
                    h = c["minecraft:herd"]
                    min_c = int(h.get("min_size", min_c))
                    max_c = int(h.get("max_size", max_c))
                if "minecraft:brightness_filter" in c:
                    bf = c["minecraft:brightness_filter"]
                    min_l = int(bf.get("min", min_l))
                    max_l = int(bf.get("max", max_l))
                if "minecraft:biome_filter" in c:
                    scan_filter(c["minecraft:biome_filter"])

            rules.append({
                "entity": entity_id,
                "weight": weight,
                "min_count": min_c,
                "max_count": max_c,
                "min_light": min_l,
                "max_light": max_l,
                "dimensions": sorted(dims) if dims else ["overworld"],
            })

    sr_path = os.path.join(DATA_DIR, "config/spawn_rules.json")
    json.dump(rules, open(sr_path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    # Patch DimensionMobSpawnService.java to support Overworld AND enforce non-empty dimension list
    dmss_path = os.path.join(JAVA_DIR, "dimension/DimensionMobSpawnService.java")
    dmss = open(dmss_path, encoding="utf-8").read()
    old_guard = """        ResourceLocation dimId = level.dimension().location();
        if (!WeirdChroniclesMod.MOD_ID.equals(dimId.getNamespace())) {
            return;
        }
        // Demon Seal Tower manages its own wave spawns via DemonSealTowerService
        String dimPath = dimId.getPath();"""
    new_guard = """        ResourceLocation dimId = level.dimension().location();
        boolean isOverworld = net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension());
        if (!isOverworld && !WeirdChroniclesMod.MOD_ID.equals(dimId.getNamespace())) {
            return;
        }
        // Demon Seal Tower manages its own wave spawns via DemonSealTowerService
        String dimPath = isOverworld ? "overworld" : dimId.getPath();"""
    assert old_guard in dmss, "old_guard not found in DimensionMobSpawnService.java"
    dmss = dmss.replace(old_guard, new_guard, 1)

    old_match = "if (r.dimensions().isEmpty() || r.dimensions().contains(dimPath))"
    new_match = "if (!r.dimensions().isEmpty() && r.dimensions().contains(dimPath))"
    assert old_match in dmss, "old_match not found in DimensionMobSpawnService.java"
    dmss = dmss.replace(old_match, new_match, 1)
    open(dmss_path, "w", encoding="utf-8").write(dmss)
    print(f"[5/10] Rebuilt {len(rules)} spawn_rules with real dimension filters + enabled Overworld spawning.")


def fix_6_overworld_worldgen_and_pomiao():
    # Create OverworldFeatureService.java:
    # - Natural surface berry & gravel in Overworld chunks (fixes main1 deadlock!)
    # - Natural underground cinnabar_ore / tungsten_steel_ore / jade_ore veins
    # - Guaranteed 2x2 Ruined Temple (pomiao_0..3) + Beggar NPC near Overworld spawn (fixes main7!)
    ofs_path = os.path.join(JAVA_DIR, "dimension/OverworldFeatureService.java")
    code = """package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Overworld natural feature generation (ported from netease_feature_rules_merge):
 * - weird_chronicles:berry & weird_chronicles:gravel on Overworld grass/dirt surfaces (required for main1)
 * - cinnabar_ore, tungsten_steel_ore, jade_ore underground veins
 * - 2x2 Ruined Temple (pomiao_0..3) with Beggar NPC near Overworld spawn (required for main7)
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class OverworldFeatureService {
    private OverworldFeatureService() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl)) return;
        if (!Level.OVERWORLD.equals(sl.dimension())) return;
        ensureRuinedTemple(sl);
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!Level.OVERWORLD.equals(sl.dimension())) return;
        ChunkPos cp = event.getChunk().getPos();
        long key = cp.toLong();

        OverworldGenState state = sl.getDataStorage().computeIfAbsent(
                OverworldGenState::load,
                OverworldGenState::new,
                "weird_chronicles_overworld_gen"
        );
        if (state.hasChunk(key)) return;
        state.markChunk(key);

        RandomSource rand = RandomSource.create(sl.getSeed() ^ (key * 341873128712L));
        Block berry = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "berry"));
        Block gravel = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "gravel"));

        // Scatter berry (wild fruit) & gravel (crushed stone) on grass/dirt surfaces
        int baseX = cp.getMinBlockX();
        int baseZ = cp.getMinBlockZ();
        if (berry != null && rand.nextInt(3) == 0) {
            placeOnSurface(sl, berry.defaultBlockState(), baseX + rand.nextInt(16), baseZ + rand.nextInt(16));
        }
        if (gravel != null && rand.nextInt(3) == 0) {
            placeOnSurface(sl, gravel.defaultBlockState(), baseX + rand.nextInt(16), baseZ + rand.nextInt(16));
        }

        // Underground ore veins: cinnabar (Y 4..96), tungsten_steel (Y -16..56), jade (Y -48..16)
        placeOreVein(sl, rand, "cinnabar_ore", baseX, baseZ, 4, 96, 4);
        placeOreVein(sl, rand, "tungsten_steel_ore", baseX, baseZ, -16, 56, 3);
        if (rand.nextInt(4) == 0) {
            placeOreVein(sl, rand, "jade_ore", baseX, baseZ, -48, 16, 2);
        }
    }

    private static void placeOnSurface(ServerLevel sl, BlockState state, int x, int z) {
        int y = sl.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        if (y <= sl.getMinBuildHeight() + 2 || y >= sl.getMaxBuildHeight() - 2) return;
        BlockPos pos = new BlockPos(x, y, z);
        BlockPos below = pos.below();
        BlockState belowState = sl.getBlockState(below);
        if ((belowState.is(Blocks.GRASS_BLOCK) || belowState.is(Blocks.DIRT) || belowState.is(Blocks.PODZOL))
                && sl.getBlockState(pos).isAir()) {
            sl.setBlock(pos, state, 2);
        }
    }

    private static void placeOreVein(ServerLevel sl, RandomSource rand, String oreId, int baseX, int baseZ, int minY, int maxY, int count) {
        Block ore = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, oreId));
        if (ore == null || ore == Blocks.AIR) return;
        int ox = baseX + 2 + rand.nextInt(12);
        int oy = minY + rand.nextInt(Math.max(1, maxY - minY));
        int oz = baseZ + 2 + rand.nextInt(12);
        for (int i = 0; i < count; i++) {
            BlockPos p = new BlockPos(ox + rand.nextInt(3) - 1, oy + rand.nextInt(3) - 1, oz + rand.nextInt(3) - 1);
            BlockState cur = sl.getBlockState(p);
            if (cur.is(Blocks.STONE) || cur.is(Blocks.DEEPSLATE)) {
                sl.setBlock(p, ore.defaultBlockState(), 2);
            }
        }
    }

    private static void ensureRuinedTemple(ServerLevel sl) {
        OverworldGenState state = sl.getDataStorage().computeIfAbsent(
                OverworldGenState::load,
                OverworldGenState::new,
                "weird_chronicles_overworld_gen"
        );
        if (state.isTemplePlaced()) return;

        BlockPos spawn = sl.getSharedSpawnPos();
        int bx = ((spawn.getX() + 64) >> 4) << 4;
        int bz = ((spawn.getZ() + 64) >> 4) << 4;
        for (int dx = 0; dx <= 32; dx += 16) {
            for (int dz = 0; dz <= 32; dz += 16) {
                sl.getChunk((bx + dx) >> 4, (bz + dz) >> 4);
            }
        }
        int y = Math.max(63, sl.getHeight(Heightmap.Types.WORLD_SURFACE, bx + 16, bz + 16) - 1);
        placeStruct(sl, "pomiao_0", new BlockPos(bx, y, bz));
        placeStruct(sl, "pomiao_1", new BlockPos(bx + 16, y, bz));
        placeStruct(sl, "pomiao_2", new BlockPos(bx, y, bz + 16));
        placeStruct(sl, "pomiao_3", new BlockPos(bx + 16, y, bz + 16));

        // Spawn Beggar NPC inside Ruined Temple for main7 quest
        EntityType<?> beggarType = ModEntities.getById("beggar");
        if (beggarType != null) {
            Entity beggar = beggarType.create(sl);
            if (beggar != null) {
                beggar.moveTo(bx + 16.5, y + 2.0, bz + 16.5, 0, 0);
                sl.addFreshEntity(beggar);
            }
        }
        state.markTemplePlaced();
    }

    private static void placeStruct(ServerLevel sl, String name, BlockPos pos) {
        Optional<StructureTemplate> opt = sl.getStructureManager().get(new ResourceLocation(WeirdChroniclesMod.MOD_ID, name));
        if (opt.isEmpty()) return;
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(false);
        opt.get().placeInWorld(sl, pos, pos, settings, sl.random, 2);
    }

    public static class OverworldGenState extends SavedData {
        private final Set<Long> decoratedChunks = new HashSet<>();
        private boolean templePlaced = false;

        public boolean hasChunk(long key) { return decoratedChunks.contains(key); }
        public void markChunk(long key) { decoratedChunks.add(key); setDirty(); }
        public boolean isTemplePlaced() { return templePlaced; }
        public void markTemplePlaced() { templePlaced = true; setDirty(); }

        public static OverworldGenState load(CompoundTag tag) {
            OverworldGenState s = new OverworldGenState();
            s.templePlaced = tag.getBoolean("templePlaced");
            for (long k : tag.getLongArray("chunks")) {
                s.decoratedChunks.add(k);
            }
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("templePlaced", templePlaced);
            long[] arr = new long[decoratedChunks.size()];
            int i = 0;
            for (Long k : decoratedChunks) arr[i++] = k;
            tag.put("chunks", new LongArrayTag(arr));
            return tag;
        }
    }
}
"""
    open(ofs_path, "w", encoding="utf-8").write(code)
    print("[6/10] Created OverworldFeatureService.java (berry, gravel, ores, Ruined Temple pomiao_0..3 + Beggar NPC).")


def fix_7_food_effects_and_cleansing():
    # Upgrade WorldGameplayEventHandler.java to execute full food_config effect & remove_effect (antidote, hangover_pill, liquor, etc.)
    p = os.path.join(JAVA_DIR, "combat/WorldGameplayEventHandler.java")
    code = """package com.weirdchronicles.combat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Full port of food_config consumption (health, effect, remove_effect for antidote/hangover_pill),
 * lucky_money, Jingyang Ridge liquor boss summon, entity kill rank-exp grants, and bench seat cleanup.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class WorldGameplayEventHandler {
    private static Map<String, JsonObject> rawFoodConfig = null;

    private WorldGameplayEventHandler() {}

    private static Map<String, JsonObject> getRawFoodConfig() {
        if (rawFoodConfig != null) return rawFoodConfig;
        rawFoodConfig = new HashMap<>();
        try (InputStream in = WorldGameplayEventHandler.class.getResourceAsStream("/data/weird_chronicles/config/food_config.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                    if (e.getValue().isJsonObject()) {
                        rawFoodConfig.put(e.getKey(), e.getValue().getAsJsonObject());
                    }
                }
            }
        } catch (Exception ignored) {}
        return rawFoodConfig;
    }

    private static MobEffect resolveEffect(String name) {
        return switch (name) {
            case "poison" -> MobEffects.POISON;
            case "nausea" -> MobEffects.CONFUSION;
            case "strength" -> MobEffects.DAMAGE_BOOST;
            case "regeneration" -> MobEffects.REGENERATION;
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "slowness" -> MobEffects.MOVEMENT_SLOWDOWN;
            case "resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "weakness" -> MobEffects.WEAKNESS;
            case "blindness" -> MobEffects.BLINDNESS;
            case "wither" -> MobEffects.WITHER;
            case "night_vision" -> MobEffects.NIGHT_VISION;
            case "fire_resistance" -> MobEffects.FIRE_RESISTANCE;
            case "haste" -> MobEffects.DIG_SPEED;
            case "absorption" -> MobEffects.ABSORPTION;
            default -> ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(name.contains(":") ? name : "minecraft:" + name));
        };
    }

    @SubscribeEvent
    public static void onItemFinishUse(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String itemId = PlayerAttributeService.itemId(event.getItem());
        if (itemId == null) return;

        // 1. food_config.json: health + effect + remove_effect (antidote, hangover_pill, liquor, etc.)
        JsonObject foodObj = getRawFoodConfig().get(itemId);
        if (foodObj != null) {
            if (foodObj.has("health") && foodObj.get("health").isJsonPrimitive()) {
                double h = foodObj.get("health").getAsDouble();
                float healAmount = (h > 0 && h <= 1.0) ? (float) (player.getMaxHealth() * h) : (float) h;
                player.heal(healAmount);
            }
            if (foodObj.has("effect") && foodObj.get("effect").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : foodObj.getAsJsonObject("effect").entrySet()) {
                    MobEffect me = resolveEffect(e.getKey());
                    if (me != null && e.getValue().isJsonArray()) {
                        JsonArray ea = e.getValue().getAsJsonArray();
                        int dur = ea.size() > 0 ? ea.get(0).getAsInt() : 10;
                        int amp = ea.size() > 1 ? ea.get(1).getAsInt() : 0;
                        player.addEffect(new MobEffectInstance(me, dur * 20, amp));
                    }
                }
            }
            if (foodObj.has("remove_effect") && foodObj.get("remove_effect").isJsonArray()) {
                for (JsonElement el : foodObj.getAsJsonArray("remove_effect")) {
                    MobEffect me = resolveEffect(el.getAsString());
                    if (me != null) {
                        player.removeEffect(me);
                    }
                }
            }
        }

        // 2. Lucky Money (红包): 1..66 copper, or 666 on jackpots
        if ("weird_chronicles:lucky_money".equals(itemId)) {
            int roll = player.getRandom().nextInt(66) + 1;
            int amount = (roll == 1) ? 666 : roll;
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                data.addMoney(0, amount);
                player.sendSystemMessage(Component.literal("§a打开红包，获得 §f" + amount + " 铜币!"));
            });
            PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
        }

        // 3. Liquor (烈酒) in Jingyang Ridge (景阳冈) -> summons Red Tiger (赤虎)
        if ("weird_chronicles:liquor".equals(itemId) && player.level() instanceof ServerLevel sl) {
            if (ModDimensions.JINGYANG_RIDGE.equals(sl.dimension())) {
                EntityType<?> tigerType = ModEntities.getById("red_tiger");
                if (tigerType != null) {
                    Entity tiger = tigerType.create(sl);
                    if (tiger != null) {
                        double ox = player.getRandom().nextInt(25) - 12;
                        double oz = player.getRandom().nextInt(25) - 12;
                        tiger.moveTo(player.getX() + ox, player.getY(), player.getZ() + oz, 0, 0);
                        sl.addFreshEntity(tiger);
                        player.sendSystemMessage(Component.literal("§c酒香四溢，景阳冈赤虎现身！"));
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
        if (key == null) return;
        JsonObject cfg = ConfigManager.ENTITY_CONFIG.get(key.toString());
        if (cfg == null) return;
        if (cfg.has("ignore_ranks") && cfg.get("ignore_ranks").getAsBoolean()) return;

        final int grant = EntityRankService.hasRanks(event.getEntity())
            ? EntityRankService.getExpPoint(event.getEntity())
            : (cfg.has("point") && cfg.get("point").isJsonPrimitive() ? cfg.get("point").getAsInt() : 10);
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            data.addRankValue(0, grant);
            ArtifactEffectRegistry.onAddRanks(player, data, grant);
        });
    }

    @SubscribeEvent
    public static void onDismountBench(EntityMountEvent event) {
        if (!event.isDismounting()) return;
        Entity vehicle = event.getEntityBeingMounted();
        if (vehicle == null || vehicle.level().isClientSide) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(vehicle.getType());
        if (key != null && "weird_chronicles:common_bench".equals(key.toString())) {
            vehicle.discard();
        }
    }
}
"""
    open(p, "w", encoding="utf-8").write(code)
    print("[7/10] Upgraded WorldGameplayEventHandler.java with full food_config effect + remove_effect (antidote, hangover_pill).")


def fix_8_npc_store_selling_and_quest_ui():
    # 1. Add SHOP_SELL & SHOW_QUEST to WeirdActionPacket.java
    wap_path = os.path.join(JAVA_DIR, "network/WeirdActionPacket.java")
    wap = open(wap_path, encoding="utf-8").read()
    if "SHOP_SELL" not in wap:
        wap = wap.replace("        SHOP_BUY\n", "        SHOP_BUY,\n        SHOP_SELL,\n        SHOW_QUEST\n", 1)
    if "case SHOP_SELL" not in wap:
        # Insert SHOP_SELL and SHOW_QUEST handling in switch
        if "import com.weirdchronicles.quest.QuestService;" not in wap:
            wap = wap.replace("import com.weirdchronicles.service.PlayerAttributeService;\n",
                              "import com.weirdchronicles.quest.QuestService;\nimport com.weirdchronicles.service.PlayerAttributeService;\n", 1)
        if "net.minecraft.world.item.Item;" not in wap:
            wap = wap.replace("import net.minecraft.world.item.ItemStack;\n",
                              "import net.minecraft.resources.ResourceLocation;\nimport net.minecraft.world.item.Item;\nimport net.minecraft.world.item.ItemStack;\nimport net.minecraft.world.item.Items;\nimport net.minecraftforge.registries.ForgeRegistries;\n", 1)
        if "com.google.gson.JsonArray" not in wap:
            wap = wap.replace("import com.weirdchronicles.capability.WeirdPlayerData;\n",
                              "import com.google.gson.JsonArray;\nimport com.google.gson.JsonObject;\nimport com.weirdchronicles.capability.WeirdPlayerData;\n", 1)

        anchor = "case SHOP_BUY ->"
        idx = wap.find(anchor)
        assert idx != -1, "SHOP_BUY case not found in WeirdActionPacket.java"
        # Find end of switch block (the closing brace after SHOP_BUY)
        end_line = wap.find("\n            }", idx)
        assert end_line != -1
        insert_cases = """
                case SHOP_SELL -> handleShopSell(player, strArg, intArg);
                case SHOW_QUEST -> handleShowQuest(player);"""
        wap = wap[:end_line] + insert_cases + wap[end_line:]

        helper_methods = """
    private static void handleShopSell(ServerPlayer player, String shopkeeperId, int index) {
        JsonObject entityObj = ConfigManager.ENTITY_CONFIG.get(shopkeeperId);
        if (entityObj == null || !entityObj.has("store")) return;
        JsonObject store = entityObj.getAsJsonObject("store");
        if (!store.has("sell")) return;
        JsonArray sellList = store.getAsJsonArray("sell");
        if (index < 0 || index >= sellList.size()) return;
        JsonObject entry = sellList.get(index).getAsJsonObject();
        String itemName = entry.getAsJsonObject("item").get("itemName").getAsString();
        int needCount = entry.getAsJsonObject("item").has("count") ? entry.getAsJsonObject("item").get("count").getAsInt() : 1;
        Item targetItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemName));
        if (targetItem == null || targetItem == Items.AIR) return;

        int have = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && st.getItem() == targetItem) have += st.getCount();
        }
        if (have < needCount) {
            player.sendSystemMessage(Component.literal("§c你背包没有足够多的物品，无法出售。"));
            return;
        }
        int rem = needCount;
        for (int i = 0; i < player.getInventory().getContainerSize() && rem > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && st.getItem() == targetItem) {
                int take = Math.min(rem, st.getCount());
                st.shrink(take);
                rem -= take;
            }
        }
        JsonArray m = entry.getAsJsonArray("money");
        int copper = m.size() > 0 ? m.get(0).getAsInt() : 0;
        int silver = m.size() > 1 ? m.get(1).getAsInt() : 0;
        int gold = m.size() > 2 ? m.get(2).getAsInt() : 0;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> {
            if (copper > 0) d.addMoney(0, copper);
            if (silver > 0) d.addMoney(1, silver);
            if (gold > 0) d.addMoney(2, gold);
        });
        PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
        player.sendSystemMessage(Component.literal("§a出售成功！获得 " + gold + "金 " + silver + "银 " + copper + "铜。"));
    }

    private static void handleShowQuest(ServerPlayer player) {
        if (player.getServer() == null) return;
        com.weirdchronicles.quest.QuestSavedData qd = com.weirdchronicles.quest.QuestSavedData.get(player.getServer());
        String curId = qd.getCurrentQuestId();
        JsonObject q = ConfigManager.QUESTS.get(curId);
        if (q == null) {
            player.sendSystemMessage(Component.literal("§6[怪异录主线] §a当前已完成全部主线任务！"));
            return;
        }
        String title = q.has("title") ? q.get("title").getAsString() : curId;
        String desc = q.has("description") ? q.get("description").getAsString() : "";
        player.sendSystemMessage(Component.literal("§6§l[当前主线] §e" + title + " §7(" + curId + ")"));
        if (!desc.isEmpty()) {
            player.sendSystemMessage(Component.literal("§f" + desc));
        }
    }
"""
        last_brace = wap.rfind("}")
        wap = wap[:last_brace] + helper_methods + "\n}\n"
    open(wap_path, "w", encoding="utf-8").write(wap)

    # 2. Upgrade WeirdStoreScreen.java with Buy / Sell tab toggle + pagination
    wss_path = os.path.join(JAVA_DIR, "client/screen/WeirdStoreScreen.java")
    wss_code = """package com.weirdchronicles.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * NPC 商店买卖界面 (Full port of WeirdChroniclesStore.py: Buy & Sell modes + pagination).
 */
public class WeirdStoreScreen extends Screen {
    private static final int PAGE_SIZE = 7;
    private final String shopkeeperId;
    private boolean sellMode = false;
    private int page = 0;

    public WeirdStoreScreen(String shopkeeperId) {
        super(Component.literal("商铺"));
        this.shopkeeperId = shopkeeperId;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;

        addRenderableWidget(Button.builder(Component.literal(sellMode ? "购买" : "§a[购买]"), b -> {
            this.sellMode = false;
            this.page = 0;
            this.rebuildWidgets();
        }).bounds(cx - 110, 30, 105, 18).build());

        addRenderableWidget(Button.builder(Component.literal(sellMode ? "§e[出售]" : "出售"), b -> {
            this.sellMode = true;
            this.page = 0;
            this.rebuildWidgets();
        }).bounds(cx + 5, 30, 105, 18).build());

        JsonObject entityObj = ConfigManager.ENTITY_CONFIG.get(shopkeeperId);
        if (entityObj == null || !entityObj.has("store")) return;
        JsonObject store = entityObj.getAsJsonObject("store");
        String modeKey = sellMode ? "sell" : "buy";
        if (!store.has(modeKey)) return;
        JsonArray list = store.getAsJsonArray(modeKey);

        int start = page * PAGE_SIZE;
        int end = Math.min(list.size(), start + PAGE_SIZE);
        int startY = 54;
        for (int i = start; i < end; i++) {
            final int idx = i;
            JsonObject entry = list.get(i).getAsJsonObject();
            JsonObject itemObj = entry.getAsJsonObject("item");
            String itemName = itemObj.get("itemName").getAsString().replace("weird_chronicles:", "");
            int cnt = itemObj.has("count") ? itemObj.get("count").getAsInt() : 1;
            JsonArray m = entry.getAsJsonArray("money");
            String price = m.get(2).getAsInt() + "金" + m.get(1).getAsInt() + "银" + m.get(0).getAsInt() + "铜";
            String label = (sellMode ? "出售 " : "购买 ") + itemName + " x" + cnt + " (" + price + ")";
            WeirdActionPacket.Action act = sellMode ? WeirdActionPacket.Action.SHOP_SELL : WeirdActionPacket.Action.SHOP_BUY;
            addRenderableWidget(Button.builder(Component.literal(label), b ->
                ModNetwork.sendToServer(new WeirdActionPacket(act, shopkeeperId, idx, false))
            ).bounds(cx - 120, startY + (i - start) * 22, 240, 20).build());
        }

        if (list.size() > PAGE_SIZE) {
            int navY = startY + PAGE_SIZE * 22 + 4;
            if (page > 0) {
                addRenderableWidget(Button.builder(Component.literal("上一页"), b -> {
                    this.page--;
                    this.rebuildWidgets();
                }).bounds(cx - 110, navY, 90, 18).build());
            }
            if (end < list.size()) {
                addRenderableWidget(Button.builder(Component.literal("下一页"), b -> {
                    this.page++;
                    this.rebuildWidgets();
                }).bounds(cx + 20, navY, 90, 18).build());
            }
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx);
        gfx.drawCenteredString(this.font, "§6§l商铺交易 (" + shopkeeperId.replace("weird_chronicles:", "") + ")", this.width / 2, 12, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
"""
    open(wss_path, "w", encoding="utf-8").write(wss_code)

    # 3. Add Quest Progress button to WeirdChroniclesInfoScreen.java
    wcis_path = os.path.join(JAVA_DIR, "client/screen/WeirdChroniclesInfoScreen.java")
    wcis = open(wcis_path, encoding="utf-8").read()
    if "SHOW_QUEST" not in wcis:
        btn = """
        addRenderableWidget(Button.builder(Component.literal("查看当前主线任务"), b -> {
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.SHOW_QUEST, "", 0, false));
            this.onClose();
        }).bounds(cx - 75, top + 136, 150, 20).build());
    }"""
        wcis = wcis.replace("        ).bounds(cx - 75, top + 110, 150, 20).build());\n    }",
                            "        ).bounds(cx - 75, top + 110, 150, 20).build());\n" + btn, 1)
        open(wcis_path, "w", encoding="utf-8").write(wcis)
    print("[8/10] Added NPC Store Selling (all 26 sell items) + Quest Progress viewer.")


def sanitize_molang(obj):
    if isinstance(obj, dict):
        return {k: sanitize_molang(v) for k, v in obj.items() if k != "anim_time_update"}
    if isinstance(obj, list):
        return [sanitize_molang(v) for v in obj]
    if isinstance(obj, str):
        s = obj
        s = s.replace("query.modified_distance_moved", "query.anim_time * 8.0")
        s = s.replace("query.modified_move_speed", "1.0")
        s = s.replace("query.target_x_rotation", "0")
        s = s.replace("query.target_y_rotation", "0")
        s = re.sub(r"variable\.[a-zA-Z0-9_]+", "0", s)
        s = re.sub(r"v\.[a-zA-Z0-9_]+", "0", s)
        return s
    return obj


def fix_9_merge_all_entity_animations():
    anim_out_dir = os.path.join(ASSETS_DIR, "animations")
    merged_by_entity = {}
    with zipfile.ZipFile(SRC_ZIP) as z:
        for n in sorted(z.namelist()):
            if f"{RP_ROOT}/animations/weird_chronicles/" not in n or not n.endswith(".json"):
                continue
            bn = os.path.basename(n)
            if bn == "weird_chronicles_item.json":
                continue
            stem = bn.replace(".animation.json", "").replace(".json", "")
            raw = re.sub(r"//.*", "", z.read(n).decode("utf-8", errors="replace"))
            try:
                d = json.loads(raw)
            except Exception:
                continue
            anims = d.get("animations", {})
            if not anims:
                continue
            bucket = merged_by_entity.setdefault(stem, {})
            for k, v in anims.items():
                bucket[k] = sanitize_molang(v)

    for stem, anims in sorted(merged_by_entity.items()):
        out_path = os.path.join(anim_out_dir, f"{stem}.animation.json")
        # Also preserve any existing animations already in out_path
        existing = {}
        if os.path.isfile(out_path):
            try:
                existing = json.load(open(out_path, encoding="utf-8")).get("animations", {})
            except Exception:
                existing = {}
        existing.update(anims)
        json.dump({"format_version": "1.8.0", "animations": existing}, open(out_path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    # Ensure zhongkui_s.animation.json exists as a copy of merged zhongkui.animation.json
    zk_path = os.path.join(anim_out_dir, "zhongkui.animation.json")
    zks_path = os.path.join(anim_out_dir, "zhongkui_s.animation.json")
    if os.path.isfile(zk_path):
        open(zks_path, "wb").write(open(zk_path, "rb").read())

    # Audit ALL EntityAnimationProfiles entries now!
    eap_path = os.path.join(JAVA_DIR, "entity/EntityAnimationProfiles.java")
    eap = open(eap_path, encoding="utf-8").read()
    # Map entity -> its actual animationFile from ModEntities.java
    me_txt = open(os.path.join(JAVA_DIR, "registry/ModEntities.java"), encoding="utf-8").read()
    eid_to_anim_file = {}
    for m in re.finditer(r'register\("([^"]+)"[^;]+?"([^"]+\.animation\.json)"', me_txt):
        eid_to_anim_file[m.group(1)] = m.group(2)

    missing_clips = []
    for m in re.finditer(r'PROFILES\.put\("([^"]+)",\s*new\s+EntityAnimationProfile\(([^;]+)\)\);', eap):
        eid = m.group(1)
        af_name = eid_to_anim_file.get(eid, f"{eid}.animation.json")
        af_path = os.path.join(anim_out_dir, af_name)
        if not os.path.isfile(af_path):
            missing_clips.append((eid, f"MISSING FILE {af_name}"))
            continue
        clips = set(json.load(open(af_path, encoding="utf-8")).get("animations", {}).keys())
        # Check all quoted animation.* strings in the profile
        for clip in re.findall(r'"(animation\.[^"]+)"', m.group(2)):
            if clip not in clips:
                missing_clips.append((eid, f"MISSING CLIP {clip} in {af_name}"))

    print(f"[9/10] Merged {len(merged_by_entity)} entity animation files. Missing clip audit across ALL profiles: {len(missing_clips)}")
    for mc in missing_clips[:15]:
        print("  WARN:", mc)


if __name__ == "__main__":
    fix_1_compile_errors_and_purify()
    fix_2_demon_seal_tower_init()
    fix_3_beggar_quest_tag_7()
    fix_4_unify_seven_bows()
    fix_5_spawn_rules_and_overworld_spawning()
    fix_6_overworld_worldgen_and_pomiao()
    fix_7_food_effects_and_cleansing()
    fix_8_npc_store_selling_and_quest_ui()
    fix_9_merge_all_entity_animations()
    print("[10/10] M11 PASS 1 COMPLETE.")
