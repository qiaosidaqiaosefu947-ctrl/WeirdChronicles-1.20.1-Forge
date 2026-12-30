#!/usr/bin/env python3
"""
Independent Round 3 Regression & Integrity Audit Suite for WeirdChronicles (1.20.1 Forge + GeckoLib 4).
Verifies Java static syntax, dedicated-server safety, registries, recipes, quests, spawn rules,
128 lossless NBT structures, GeckoLib animations, particles, fog profiles, and translations.
"""
import gzip
import json
import os
import re
import struct
import zipfile
from pathlib import Path

BASE = Path(__file__).resolve().parent.parent
JAVA_ROOT = BASE / "src/main/java"
RES_ROOT = BASE / "src/main/resources"


def read_text(p: Path) -> str:
    return p.read_text(encoding="utf-8")


# --- Minimal big-endian NBT parser for .nbt structure verification ---
class NBTReader:
    def __init__(self, data: bytes):
        self.data = data
        self.pos = 0

    def read_byte(self):
        v = struct.unpack_from(">b", self.data, self.pos)[0]
        self.pos += 1
        return v

    def read_short(self):
        v = struct.unpack_from(">h", self.data, self.pos)[0]
        self.pos += 2
        return v

    def read_int(self):
        v = struct.unpack_from(">i", self.data, self.pos)[0]
        self.pos += 4
        return v

    def read_long(self):
        v = struct.unpack_from(">q", self.data, self.pos)[0]
        self.pos += 8
        return v

    def read_float(self):
        v = struct.unpack_from(">f", self.data, self.pos)[0]
        self.pos += 4
        return v

    def read_double(self):
        v = struct.unpack_from(">d", self.data, self.pos)[0]
        self.pos += 8
        return v

    def read_string(self):
        n = struct.unpack_from(">H", self.data, self.pos)[0]
        self.pos += 2
        s = self.data[self.pos : self.pos + n].decode("utf-8", errors="replace")
        self.pos += n
        return s

    def read_payload(self, tag_type: int):
        if tag_type == 1:
            return self.read_byte()
        if tag_type == 2:
            return self.read_short()
        if tag_type == 3:
            return self.read_int()
        if tag_type == 4:
            return self.read_long()
        if tag_type == 5:
            return self.read_float()
        if tag_type == 6:
            return self.read_double()
        if tag_type == 7:
            n = self.read_int()
            b = self.data[self.pos : self.pos + n]
            self.pos += n
            return b
        if tag_type == 8:
            return self.read_string()
        if tag_type == 9:
            sub = self.read_byte()
            n = self.read_int()
            return [self.read_payload(sub) for _ in range(n)]
        if tag_type == 10:
            d = {}
            while True:
                t = self.read_byte()
                if t == 0:
                    break
                name = self.read_string()
                d[name] = self.read_payload(t)
            return d
        if tag_type == 11:
            n = self.read_int()
            arr = list(struct.unpack_from(f">{n}i", self.data, self.pos))
            self.pos += 4 * n
            return arr
        if tag_type == 12:
            n = self.read_int()
            arr = list(struct.unpack_from(f">{n}q", self.data, self.pos))
            self.pos += 8 * n
            return arr
        raise ValueError(f"Unknown NBT tag type {tag_type} at {self.pos}")

    def parse_root(self):
        t = self.read_byte()
        assert t == 10, f"Root tag must be TAG_Compound (10), got {t}"
        _ = self.read_string()
        return self.read_payload(10)


def parse_nbt_file(path: Path):
    raw = gzip.decompress(path.read_bytes())
    return NBTReader(raw).parse_root()


def strip_java_comments_and_strings(src: str) -> str:
    # Remove block comments, line comments, and string/char literals for brace checking
    out = []
    i = 0
    n = len(src)
    while i < n:
        c = src[i]
        if c == "/" and i + 1 < n and src[i + 1] == "/":
            while i < n and src[i] != "\n":
                i += 1
        elif c == "/" and i + 1 < n and src[i + 1] == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
        elif c == '"':
            i += 1
            while i < n and src[i] != '"':
                if src[i] == "\\":
                    i += 2
                else:
                    i += 1
            i += 1
        elif c == "'":
            i += 1
            while i < n and src[i] != "'":
                if src[i] == "\\":
                    i += 2
                else:
                    i += 1
            i += 1
        else:
            out.append(c)
            i += 1
    return "".join(out)


def main():
    results = {}

    # 1. Java static checks & dedicated server safety
    java_files = sorted(JAVA_ROOT.rglob("*.java"))
    java_errors = []
    server_leaks = []
    for jf in java_files:
        txt = read_text(jf)
        rel = str(jf.relative_to(BASE))
        cleaned = strip_java_comments_and_strings(txt)
        if cleaned.count("{") != cleaned.count("}"):
            java_errors.append(f"{rel}: brace mismatch")
        if cleaned.count("(") != cleaned.count(")"):
            java_errors.append(f"{rel}: paren mismatch")
        # Check package matches path
        m_pkg = re.search(r"^\s*package\s+([\w.]+)\s*;", txt, re.M)
        expected_pkg = ".".join(jf.relative_to(JAVA_ROOT).parent.parts)
        if not m_pkg or m_pkg.group(1) != expected_pkg:
            java_errors.append(f"{rel}: package mismatch ({m_pkg.group(1) if m_pkg else None} vs {expected_pkg})")
        # Dedicated server leak check: non-client files importing client packages
        is_client = "/client/" in rel or jf.name.endswith("Client.java")
        if not is_client:
            for line_no, line in enumerate(txt.splitlines(), 1):
                if re.match(r"^\s*import\s+(net\.minecraft\.client|com\.weirdchronicles\.client)\.", line):
                    server_leaks.append(f"{rel}:L{line_no}: {line.strip()}")
        # Check old Double->float bug pattern
        if "(float) stats.getOrDefault(" in txt:
            java_errors.append(f"{rel}: unfixed (float) Double cast")

    results["java_static"] = {
        "total_files": len(java_files),
        "syntax_errors": java_errors,
        "dedicated_server_import_leaks": server_leaks,
    }

    # 2. Registries
    mb_txt = read_text(JAVA_ROOT / "com/weirdchronicles/registry/ModBlocks.java")
    blocks = sorted(set(re.findall(r'register(?:Geo)?Block\("([^"]+)"', mb_txt)))

    mi_txt = read_text(JAVA_ROOT / "com/weirdchronicles/registry/ModItems.java")
    items = sorted(set(re.findall(r'ITEMS\.register\("([^"]+)"', mi_txt)))
    weird_bows = len(re.findall(r"new WeirdBowItem\(", mi_txt))
    geo_weapons = len(re.findall(r"new WeirdGeo(?:Sword|Axe|Pickaxe|Shovel)Item\(", mi_txt))

    me_txt = read_text(JAVA_ROOT / "com/weirdchronicles/registry/ModEntities.java")
    entities = sorted(set(re.findall(r'register(?:Mob|Effect|Npc|Projectile|Boss|Entity)?\w*\("([^"]+)"', me_txt)))
    if not entities:
        entities = sorted(set(re.findall(r'ENTITY_TYPES\.register\("([^"]+)"', me_txt)))
    # Also catch helper calls like register("id", ...)
    entities = sorted(set(entities) | set(re.findall(r'\bregister\w*\(\s*"([a-z0-9_]+)"', me_txt)))

    mef_txt = read_text(JAVA_ROOT / "com/weirdchronicles/registry/ModEffects.java")
    effects = sorted(set(re.findall(r'(?:MOB_EFFECTS|EFFECTS)\.register\("([^"]+)"', mef_txt)))

    ms_txt = read_text(JAVA_ROOT / "com/weirdchronicles/registry/ModSounds.java")
    sounds = sorted(set(re.findall(r'register(?:Sound)?\("([^"]+)"', ms_txt)) | set(re.findall(r'SOUND_EVENTS\.register\("([^"]+)"', ms_txt)))

    md_txt = read_text(JAVA_ROOT / "com/weirdchronicles/registry/ModDimensions.java")
    dimensions = sorted(set(re.findall(r'register\("([^"]+)"\)', md_txt)))

    all_valid_items = set(items) | set(blocks)

    results["registries"] = {
        "blocks": len(blocks),
        "standalone_items": len(items),
        "total_items_including_blockitems": len(all_valid_items),
        "entities": len(entities),
        "effects": len(effects),
        "sounds": len(sounds),
        "dimensions": len(dimensions),
        "weird_bow_items": weird_bows,
        "geo_3d_weapons": geo_weapons,
    }

    # 3. JSON / MCMETA syntax
    json_files = sorted(list(RES_ROOT.rglob("*.json")) + list(RES_ROOT.rglob("*.mcmeta")))
    bad_jsons = []
    for jf in json_files:
        try:
            json.loads(read_text(jf))
        except Exception as e:
            bad_jsons.append(f"{jf.relative_to(BASE)}: {e}")
    results["json_syntax"] = {"total": len(json_files), "errors": bad_jsons}

    # 4. Recipes (151)
    recipe_files = sorted((RES_ROOT / "data/weird_chronicles/recipes").glob("*.json"))
    bad_recipe_refs = []
    for rf in recipe_files:
        data = json.loads(read_text(rf))
        refs = []
        res = data.get("result")
        if isinstance(res, dict) and "item" in res:
            refs.append(res["item"])
        elif isinstance(res, str):
            refs.append(res)
        if "key" in data and isinstance(data["key"], dict):
            for v in data["key"].values():
                if isinstance(v, dict) and "item" in v:
                    refs.append(v["item"])
        for ing in data.get("ingredients", []):
            if isinstance(ing, dict) and "item" in ing:
                refs.append(ing["item"])
        if "ingredient" in data and isinstance(data["ingredient"], dict) and "item" in data["ingredient"]:
            refs.append(data["ingredient"]["item"])
        for r in refs:
            if r.startswith("weird_chronicles:"):
                short = r.split(":", 1)[1]
                if short not in all_valid_items:
                    bad_recipe_refs.append(f"{rf.name} -> {r}")
            elif r.startswith("weird_chronicles_"):
                bad_recipe_refs.append(f"{rf.name} -> {r} (legacy namespace)")
    results["recipes"] = {"total": len(recipe_files), "bad_refs": bad_recipe_refs}

    # 5. Quests (30)
    quests = json.loads(read_text(RES_ROOT / "data/weird_chronicles/config/quest_config.json"))
    quest_issues = []
    all_java_text = "\n".join(read_text(jf) for jf in java_files)
    triggered_tags = set(re.findall(r'triggerTag\([^,]+,\s*"([^"]+)"\)', all_java_text))
    for qid, q in quests.items():
        for cond in q.get("condition", []):
            ctype, target = cond[0], str(cond[1])
            if ctype == "break" and target.startswith("weird_chronicles:"):
                if target.split(":", 1)[1] not in blocks:
                    quest_issues.append(f"{qid}: missing block {target}")
            elif ctype == "kill" and target.startswith("weird_chronicles:"):
                if target.split(":", 1)[1] not in entities:
                    quest_issues.append(f"{qid}: missing entity {target}")
            elif ctype in ("pickup", "crafted") and target.startswith("weird_chronicles:"):
                if target.split(":", 1)[1] not in all_valid_items:
                    quest_issues.append(f"{qid}: missing item {target}")
        for nxt in q.get("next", []):
            if nxt not in quests:
                quest_issues.append(f"{qid}: next quest '{nxt}' does not exist (original pack defect)")
    results["quests"] = {
        "total": len(quests),
        "java_triggered_tags": sorted(triggered_tags),
        "issues": quest_issues,
    }

    # 6. Spawn rules (29)
    spawns = json.loads(read_text(RES_ROOT / "data/weird_chronicles/config/spawn_rules.json"))
    spawn_list = spawns if isinstance(spawns, list) else list(spawns.values())
    empty_dim_spawns = 0
    bad_spawn_entities = []
    for s in spawn_list:
        dims = s.get("dimensions", [])
        if not dims:
            empty_dim_spawns += 1
        eid = s.get("entity", "")
        if eid.startswith("weird_chronicles:") and eid.split(":", 1)[1] not in entities:
            bad_spawn_entities.append(eid)
    results["spawn_rules"] = {
        "total": len(spawn_list),
        "empty_dimension_rules": empty_dim_spawns,
        "bad_entities": bad_spawn_entities,
    }

    # 7. Structures (128 lossless NBT read-back)
    nbt_files = sorted((RES_ROOT / "data/weird_chronicles/structures").glob("*.nbt"))
    nbt_errors = []
    stateful_entries = 0
    stateful_structs = 0
    be_total = 0
    spawner_total = 0
    banner_total = 0
    ent_total = 0
    struct_details = []
    for nf in nbt_files:
        try:
            root = parse_nbt_file(nf)
            dv = root.get("DataVersion")
            if dv != 3465:
                nbt_errors.append(f"{nf.name}: DataVersion={dv} != 3465")
            palette = root.get("palette", [])
            props_cnt = sum(1 for p in palette if "Properties" in p and p["Properties"])
            if props_cnt > 0:
                stateful_structs += 1
                stateful_entries += props_cnt
            blocks_list = root.get("blocks", [])
            be_cnt = 0
            sp_cnt = 0
            bn_cnt = 0
            for b in blocks_list:
                if "nbt" in b and b["nbt"]:
                    be_cnt += 1
                    bid = b["nbt"].get("id", "")
                    if bid == "minecraft:mob_spawner":
                        sp_cnt += 1
                    elif bid == "minecraft:banner":
                        bn_cnt += 1
            e_cnt = len(root.get("entities", []))
            be_total += be_cnt
            spawner_total += sp_cnt
            banner_total += bn_cnt
            ent_total += e_cnt
            sz = root.get("size", [0, 0, 0])
            struct_details.append({
                "name": nf.stem,
                "size": f"{sz[0]}x{sz[1]}x{sz[2]}",
                "palette": len(palette),
                "stateful": props_cnt,
                "block_entities": be_cnt,
                "spawners": sp_cnt,
                "banners": bn_cnt,
                "entities": e_cnt,
            })
        except Exception as e:
            nbt_errors.append(f"{nf.name}: {e}")
    results["structures"] = {
        "total": len(nbt_files),
        "errors": nbt_errors,
        "stateful_structures": stateful_structs,
        "stateful_palette_entries": stateful_entries,
        "block_entities": be_total,
        "mob_spawners": spawner_total,
        "banners": banner_total,
        "builtin_entities": ent_total,
        "details": struct_details,
    }

    # 8. Translations (zh_cn.json)
    zh = json.loads(read_text(RES_ROOT / "assets/weird_chronicles/lang/zh_cn.json"))
    missing_zh = []
    for b in blocks:
        if f"block.weird_chronicles.{b}" not in zh:
            missing_zh.append(f"block.weird_chronicles.{b}")
    for it in items:
        if f"item.weird_chronicles.{it}" not in zh:
            missing_zh.append(f"item.weird_chronicles.{it}")
    for en in entities:
        if f"entity.weird_chronicles.{en}" not in zh:
            missing_zh.append(f"entity.weird_chronicles.{en}")
    for ef in effects:
        if f"effect.weird_chronicles.{ef}" not in zh:
            missing_zh.append(f"effect.weird_chronicles.{ef}")
    results["translations"] = {
        "total_keys": len(zh),
        "missing_count": len(missing_zh),
        "missing": missing_zh,
    }

    # 9. Assets, Particles, Fog, OverworldFeatureService
    png_count = len(list((RES_ROOT / "assets/weird_chronicles/textures").rglob("*.png")))
    ogg_count = len(list((RES_ROOT / "assets/weird_chronicles/sounds").rglob("*.ogg")))
    item_geo_count = len(list((RES_ROOT / "assets/weird_chronicles/geo/item").glob("*.geo.json")))
    entity_geo_count = len(list((RES_ROOT / "assets/weird_chronicles/geo").glob("*.geo.json")))
    entity_anim_count = len(list((RES_ROOT / "assets/weird_chronicles/animations").glob("*.animation.json")))

    wpe_txt = read_text(JAVA_ROOT / "com/weirdchronicles/effect/WeirdParticleEffects.java")
    particle_profiles = len(re.findall(r'register\("[^"]+"', wpe_txt))

    dce_txt = read_text(JAVA_ROOT / "com/weirdchronicles/client/DimensionClientEffects.java")
    fog_profiles = len(re.findall(r"FOG_PROFILES\.put\(", dce_txt))

    ofs_txt = read_text(JAVA_ROOT / "com/weirdchronicles/dimension/OverworldFeatureService.java")
    ofs_ids = [x for x in re.findall(r'"(weird_chronicles_[a-z0-9_]+)"', ofs_txt) if x != "weird_chronicles_overworld_gen"]
    ofs_missing = [x for x in ofs_ids if x not in blocks]

    # Boss animation spot checks
    boss_anims = {}
    for bname in ["zhongkui", "zhongkui_s", "drought_demon"]:
        ap = RES_ROOT / f"assets/weird_chronicles/animations/{bname}.animation.json"
        if ap.exists():
            ajson = json.loads(read_text(ap))
            boss_anims[bname] = sorted(ajson.get("animations", {}).keys())

    results["assets_and_systems"] = {
        "png_textures": png_count,
        "ogg_sounds": ogg_count,
        "item_geo_models": item_geo_count,
        "entity_geo_models": entity_geo_count,
        "entity_animation_files": entity_anim_count,
        "particle_profiles": particle_profiles,
        "dimension_fog_profiles": fog_profiles,
        "overworld_feature_block_ids_checked": ofs_ids,
        "overworld_feature_missing_blocks": ofs_missing,
        "boss_animation_clips": boss_anims,
    }

    out_path = BASE / "scripts/audit_results.json"
    out_path.write_text(json.dumps(results, ensure_ascii=False, indent=2), encoding="utf-8")

    # Print concise verification summary
    print("=== ROUND 3 AUDIT SUMMARY ===")
    print(f"Java files: {results['java_static']['total_files']} | syntax_errors={len(java_errors)} | server_leaks={len(server_leaks)}")
    print(f"Registries: blocks={len(blocks)}, standalone_items={len(items)}, total_items={len(all_valid_items)}, entities={len(entities)}, effects={len(effects)}, sounds={len(sounds)}, dims={len(dimensions)}, weird_bows={weird_bows}, 3d_geo_weapons={geo_weapons}")
    print(f"JSON/MCMETA: {len(json_files)} total | errors={len(bad_jsons)}")
    print(f"Recipes: {len(recipe_files)} total | bad_refs={len(bad_recipe_refs)}")
    print(f"Quests: {len(quests)} total | issues={len(quest_issues)} ({quest_issues})")
    print(f"Spawn rules: {len(spawn_list)} total | empty_dims={empty_dim_spawns} | bad_entities={len(bad_spawn_entities)}")
    print(f"Structures: {len(nbt_files)} total | errors={len(nbt_errors)} | stateful={stateful_structs}({stateful_entries}) | BE={be_total} | spawners={spawner_total} | banners={banner_total} | entities={ent_total}")
    print(f"Translations: {len(zh)} keys | missing={len(missing_zh)}")
    print(f"Assets: png={png_count}, ogg={ogg_count}, item_geo={item_geo_count}, entity_geo={entity_geo_count}, entity_anim={entity_anim_count}, particles={particle_profiles}, dim_fogs={fog_profiles}")
    print(f"OverworldFeatureService IDs: {ofs_ids} | missing={ofs_missing}")
    print(f"Boss anim clips: { {k: len(v) for k, v in boss_anims.items()} }")


if __name__ == "__main__":
    main()
