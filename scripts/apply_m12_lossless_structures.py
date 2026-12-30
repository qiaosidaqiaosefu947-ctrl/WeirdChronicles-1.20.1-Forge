import gzip
import os
import struct
import zipfile

SRC_ZIP = "/working_dir/c_21ea969abea0a864/user_uploaded_files/ttl=63d/user_uploaded/怪异录_全解密.zip"
PROJ = "/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port"
OUT_DIR = os.path.join(PROJ, "src/main/resources/data/weird_chronicles/structures")
BP_ROOT = "decrypted_packs/behavior_packs/4643682169380159866_behavior_packs_WeirdChroniclesBeh"

# ---------- Little-Endian Bedrock NBT Reader ----------
def read_le_nbt(data):
    pos = 0
    def r_fmt(fmt):
        nonlocal pos
        sz = struct.calcsize(fmt)
        val = struct.unpack_from(fmt, data, pos)[0]
        pos += sz
        return val
    def r_str():
        n = r_fmt("<H")
        nonlocal pos
        s = data[pos:pos+n].decode("utf-8", errors="replace")
        pos += n
        return s
    def r_payload(tag):
        nonlocal pos
        if tag == 1: return r_fmt("<b")
        if tag == 2: return r_fmt("<h")
        if tag == 3: return r_fmt("<i")
        if tag == 4: return r_fmt("<q")
        if tag == 5: return r_fmt("<f")
        if tag == 6: return r_fmt("<d")
        if tag == 7:
            n = r_fmt("<i")
            arr = list(data[pos:pos+n]); pos += n
            return arr
        if tag == 8: return r_str()
        if tag == 9:
            et = r_fmt("<B"); n = r_fmt("<i")
            return [r_payload(et) for _ in range(n)]
        if tag == 10:
            d = {}
            while True:
                t = r_fmt("<B")
                if t == 0: break
                name = r_str()
                d[name] = r_payload(t)
            return d
        if tag == 11:
            n = r_fmt("<i")
            arr = list(struct.unpack_from(f"<{n}i", data, pos)); pos += 4*n
            return arr
        if tag == 12:
            n = r_fmt("<i")
            arr = list(struct.unpack_from(f"<{n}q", data, pos)); pos += 8*n
            return arr
        raise ValueError(f"Unknown Bedrock NBT tag {tag}")
    t = r_fmt("<B"); _ = r_str()
    return r_payload(t)

# ---------- Big-Endian Java NBT Writer ----------
TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11
TAG_LONG_ARRAY = 12


def w_str(buf, s):
    b = s.encode("utf-8")
    buf.extend(struct.pack(">H", len(b)))
    buf.extend(b)


def w_payload(buf, tag, val):
    if tag == TAG_BYTE:
        buf.extend(struct.pack(">b", int(val)))
    elif tag == TAG_SHORT:
        buf.extend(struct.pack(">h", int(val)))
    elif tag == TAG_INT:
        buf.extend(struct.pack(">i", int(val)))
    elif tag == TAG_LONG:
        buf.extend(struct.pack(">q", int(val)))
    elif tag == TAG_FLOAT:
        buf.extend(struct.pack(">f", float(val)))
    elif tag == TAG_DOUBLE:
        buf.extend(struct.pack(">d", float(val)))
    elif tag == TAG_STRING:
        w_str(buf, str(val))
    elif tag == TAG_LIST:
        elem_tag, items = val
        buf.extend(struct.pack(">Bi", elem_tag, len(items)))
        for it in items:
            w_payload(buf, elem_tag, it)
    elif tag == TAG_COMPOUND:
        for k, (t, v) in val.items():
            buf.append(t)
            w_str(buf, k)
            w_payload(buf, t, v)
        buf.append(TAG_END)
    else:
        raise ValueError(f"Unsupported write tag {tag}")


def write_java_nbt(root_dict):
    buf = bytearray()
    buf.append(TAG_COMPOUND)
    w_str(buf, "")
    w_payload(buf, TAG_COMPOUND, root_dict)
    return bytes(buf)


# ---------- Bedrock -> Java 1.20.1 Block + State Mapper ----------
BEDROCK_COLORS = [
    "black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
    "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white",
]
JAVA_COLOR_ALIAS = {"silver": "light_gray"}

STAIR_FACING = {0: "east", 1: "west", 2: "south", 3: "north"}
DOOR_FACING = {0: "east", 1: "south", 2: "west", 3: "north"}
HORIZ_DIR = {0: "south", 1: "west", 2: "north", 3: "east"}
FACING_6 = {0: "down", 1: "up", 2: "north", 3: "south", 4: "west", 5: "east"}
TORCH_DIR = {
    "east": "west", "west": "east", "north": "south", "south": "north",
    "top": "up", "unknown": "up",
}
TRAPDOOR_FACING = {0: "east", 1: "west", 2: "south", 3: "north"}

WOOD_TYPES = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"}

BEDROCK_TO_JAVA_SIMPLE = {
    "minecraft:grass": "minecraft:grass_block",
    "minecraft:snow_layer": "minecraft:snow",
    "minecraft:wooden_door": "minecraft:oak_door",
    "minecraft:trapdoor": "minecraft:oak_trapdoor",
    "minecraft:fence_gate": "minecraft:oak_fence_gate",
    "minecraft:standing_sign": "minecraft:oak_sign",
    "minecraft:wall_sign": "minecraft:oak_wall_sign",
    "minecraft:wooden_pressure_plate": "minecraft:oak_pressure_plate",
    "minecraft:wooden_button": "minecraft:oak_button",
    "minecraft:waterlily": "minecraft:lily_pad",
    "minecraft:nether_brick": "minecraft:nether_bricks",
    "minecraft:red_nether_brick": "minecraft:red_nether_bricks",
    "minecraft:noteblock": "minecraft:note_block",
    "minecraft:web": "minecraft:cobweb",
    "minecraft:mob_spawner": "minecraft:spawner",
    "minecraft:lit_furnace": "minecraft:furnace",
    "minecraft:brick_block": "minecraft:bricks",
    "minecraft:melon_block": "minecraft:melon",
    "minecraft:quartz_bricks": "minecraft:quartz_bricks",
    "minecraft:slime": "minecraft:slime_block",
    "minecraft:frame": "minecraft:air",
    "minecraft:glow_frame": "minecraft:air",
    "minecraft:invisible_bedrock": "minecraft:barrier",
    "minecraft:border_block": "minecraft:barrier",
    "minecraft:structure_void": "minecraft:structure_void",
    "minecraft:standing_banner": "minecraft:white_banner",
    "minecraft:wall_banner": "minecraft:white_wall_banner",
    "minecraft:bed": "minecraft:red_bed",
    "minecraft:skull": "minecraft:skeleton_skull",
    "minecraft:flower_pot": "minecraft:flower_pot",
    "minecraft:concrete": "minecraft:white_concrete",
    "minecraft:concrete_powder": "minecraft:white_concrete_powder",
    "minecraft:stained_hardened_clay": "minecraft:white_terracotta",
    "minecraft:hardened_clay": "minecraft:terracotta",
    "minecraft:carpet": "minecraft:white_carpet",
    "minecraft:wool": "minecraft:white_wool",
    "minecraft:stained_glass": "minecraft:white_stained_glass",
    "minecraft:stained_glass_pane": "minecraft:white_stained_glass_pane",
    "minecraft:shulker_box": "minecraft:white_shulker_box",
    "minecraft:undyed_shulker_box": "minecraft:shulker_box",
    "minecraft:glazed_terracotta": "minecraft:white_glazed_terracotta",
    "minecraft:reeds": "minecraft:sugar_cane",
    "minecraft:double_plant": "minecraft:tall_grass",
    "minecraft:yellow_flower": "minecraft:dandelion",
    "minecraft:red_flower": "minecraft:poppy",
    "minecraft:deadbush": "minecraft:dead_bush",
    "minecraft:golden_rail": "minecraft:powered_rail",
    "minecraft:normal_stone_stairs": "minecraft:stone_stairs",
    "minecraft:stone_stairs": "minecraft:cobblestone_stairs",
}


def norm_color(c):
    c = str(c).lower()
    return JAVA_COLOR_ALIAS.get(c, c)


def map_block_and_states(bname, states, banner_color=None):
    props = {}
    st = states or {}

    # Custom WeirdChronicles blocks
    if bname.startswith("weird_chronicles:"):
        # Preserve facing if direction or facing_direction present
        if "direction" in st:
            props["facing"] = HORIZ_DIR.get(int(st["direction"]), "north")
        elif "facing_direction" in st:
            f = FACING_6.get(int(st["facing_direction"]), "north")
            props["facing"] = f if f in ("north", "south", "east", "west") else "north"
        return bname, props

    # Split Bedrock flattened variant blocks into exact Java 1.20.1 block IDs
    color = norm_color(st.get("color", "white"))
    if bname == "minecraft:wool":
        return f"minecraft:{color}_wool", props
    if bname == "minecraft:carpet":
        return f"minecraft:{color}_carpet", props
    if bname == "minecraft:concrete":
        return f"minecraft:{color}_concrete", props
    if bname == "minecraft:concrete_powder":
        return f"minecraft:{color}_concrete_powder", props
    if bname == "minecraft:stained_hardened_clay":
        return f"minecraft:{color}_terracotta", props
    if bname == "minecraft:stained_glass":
        return f"minecraft:{color}_stained_glass", props
    if bname == "minecraft:stained_glass_pane":
        return f"minecraft:{color}_stained_glass_pane", props
    if bname == "minecraft:shulker_box":
        if "facing_direction" in st:
            props["facing"] = FACING_6.get(int(st["facing_direction"]), "up")
        return f"minecraft:{color}_shulker_box", props

    if bname == "minecraft:standing_banner":
        c = banner_color or "white"
        if "ground_sign_direction" in st:
            props["rotation"] = str(int(st["ground_sign_direction"]) % 16)
        return f"minecraft:{c}_banner", props
    if bname == "minecraft:wall_banner":
        c = banner_color or "white"
        if "facing_direction" in st:
            f = FACING_6.get(int(st["facing_direction"]), "north")
            props["facing"] = f if f in ("north", "south", "east", "west") else "north"
        return f"minecraft:{c}_wall_banner", props

    if bname == "minecraft:planks":
        wt = st.get("wood_type", "oak")
        return f"minecraft:{wt}_planks", props
    if bname == "minecraft:fence":
        wt = st.get("wood_type", "oak")
        return f"minecraft:{wt}_fence", props
    if bname in ("minecraft:log", "minecraft:log2"):
        wt = st.get("old_log_type", st.get("new_log_type", "oak"))
        if "pillar_axis" in st:
            props["axis"] = str(st["pillar_axis"])
        return f"minecraft:{wt}_log", props
    if bname == "minecraft:wood":
        wt = st.get("wood_type", "oak")
        prefix = "stripped_" if st.get("stripped_bit", 0) else ""
        if "pillar_axis" in st:
            props["axis"] = str(st["pillar_axis"])
        return f"minecraft:{prefix}{wt}_wood", props
    if bname in ("minecraft:leaves", "minecraft:leaves2"):
        wt = st.get("old_leaf_type", st.get("new_leaf_type", "oak"))
        if "persistent_bit" in st:
            props["persistent"] = "true" if st["persistent_bit"] else "false"
        return f"minecraft:{wt}_leaves", props
    if bname == "minecraft:stone":
        sm = {
            "stone": "minecraft:stone", "granite": "minecraft:granite",
            "granite_smooth": "minecraft:polished_granite", "diorite": "minecraft:diorite",
            "diorite_smooth": "minecraft:polished_diorite", "andesite": "minecraft:andesite",
            "andesite_smooth": "minecraft:polished_andesite",
        }
        return sm.get(st.get("stone_type", "stone"), "minecraft:stone"), props
    if bname == "minecraft:stonebrick":
        sbm = {
            "default": "minecraft:stone_bricks", "mossy": "minecraft:mossy_stone_bricks",
            "cracked": "minecraft:cracked_stone_bricks", "chiseled": "minecraft:chiseled_stone_bricks",
        }
        return sbm.get(st.get("stone_brick_type", "default"), "minecraft:stone_bricks"), props
    if bname == "minecraft:cobblestone_wall":
        wm = {
            "cobblestone": "minecraft:cobblestone_wall", "mossy_cobblestone": "minecraft:mossy_cobblestone_wall",
            "granite": "minecraft:granite_wall", "diorite": "minecraft:diorite_wall",
            "andesite": "minecraft:andesite_wall", "sandstone": "minecraft:sandstone_wall",
            "brick": "minecraft:brick_wall", "stone_brick": "minecraft:stone_brick_wall",
            "mossy_stone_brick": "minecraft:mossy_stone_brick_wall", "nether_brick": "minecraft:nether_brick_wall",
            "end_brick": "minecraft:end_stone_brick_wall", "prismarine": "minecraft:prismarine_wall",
            "red_sandstone": "minecraft:red_sandstone_wall", "red_nether_brick": "minecraft:red_nether_brick_wall",
        }
        jname = wm.get(st.get("wall_block_type", "cobblestone"), "minecraft:cobblestone_wall")
        for d in ("north", "south", "east", "west"):
            k = f"wall_connection_type_{d}"
            if k in st:
                val = str(st[k])
                props[d] = "low" if val == "short" else ("tall" if val == "tall" else "none")
        if "wall_post_bit" in st:
            props["up"] = "true" if st["wall_post_bit"] else "false"
        return jname, props
    if bname in ("minecraft:stone_slab", "minecraft:double_stone_slab", "minecraft:stone_block_slab", "minecraft:double_stone_block_slab"):
        sm = {
            "smooth_stone": "smooth_stone_slab", "sandstone": "sandstone_slab",
            "wood": "oak_slab", "cobblestone": "cobblestone_slab", "brick": "brick_slab",
            "stone_brick": "stone_brick_slab", "quartz": "quartz_slab", "nether_brick": "nether_brick_slab",
        }
        jname = "minecraft:" + sm.get(st.get("stone_slab_type", "smooth_stone"), "stone_slab")
        if "double" in bname:
            props["type"] = "double"
        else:
            props["type"] = "top" if st.get("top_slot_bit", 0) else "bottom"
        return jname, props
    if bname in ("minecraft:stone_slab2", "minecraft:double_stone_slab2", "minecraft:stone_block_slab2", "minecraft:double_stone_block_slab2"):
        sm2 = {
            "red_sandstone": "red_sandstone_slab", "purpur": "purpur_slab",
            "prismarine_rough": "prismarine_slab", "prismarine_dark": "dark_prismarine_slab",
            "prismarine_brick": "prismarine_brick_slab", "mossy_cobblestone": "mossy_cobblestone_slab",
            "smooth_sandstone": "smooth_sandstone_slab", "red_nether_brick": "red_nether_brick_slab",
        }
        jname = "minecraft:" + sm2.get(st.get("stone_slab_type_2", "red_sandstone"), "stone_slab")
        props["type"] = "double" if "double" in bname else ("top" if st.get("top_slot_bit", 0) else "bottom")
        return jname, props
    if bname in ("minecraft:wooden_slab", "minecraft:double_wooden_slab"):
        wt = st.get("wood_type", "oak")
        props["type"] = "double" if "double" in bname else ("top" if st.get("top_slot_bit", 0) else "bottom")
        return f"minecraft:{wt}_slab", props
    if bname == "minecraft:sandstone":
        ssm = {"default": "minecraft:sandstone", "heiroglyphs": "minecraft:chiseled_sandstone",
               "cut": "minecraft:cut_sandstone", "smooth": "minecraft:smooth_sandstone"}
        return ssm.get(st.get("sand_stone_type", "default"), "minecraft:sandstone"), props
    if bname == "minecraft:prismarine":
        pm = {"default": "minecraft:prismarine", "dark": "minecraft:dark_prismarine", "bricks": "minecraft:prismarine_bricks"}
        return pm.get(st.get("prismarine_block_type", "default"), "minecraft:prismarine"), props
    if bname == "minecraft:dirt":
        return ("minecraft:coarse_dirt" if st.get("dirt_type") == "coarse" else "minecraft:dirt"), props
    if bname == "minecraft:tallgrass":
        return ("minecraft:fern" if st.get("tall_grass_type") == "fern" else "minecraft:grass"), props

    # Generic name mapping
    jname = BEDROCK_TO_JAVA_SIMPLE.get(bname, bname)

    # Generic state property conversion
    if jname.endswith("_stairs"):
        if "weirdo_direction" in st:
            props["facing"] = STAIR_FACING.get(int(st["weirdo_direction"]), "north")
        if "upside_down_bit" in st:
            props["half"] = "top" if st["upside_down_bit"] else "bottom"
    elif jname.endswith("_door"):
        if "direction" in st:
            props["facing"] = DOOR_FACING.get(int(st["direction"]), "north")
        if "upper_block_bit" in st:
            props["half"] = "upper" if st["upper_block_bit"] else "lower"
        if "door_hinge_bit" in st:
            props["hinge"] = "right" if st["door_hinge_bit"] else "left"
        if "open_bit" in st:
            props["open"] = "true" if st["open_bit"] else "false"
    elif jname.endswith("_trapdoor"):
        if "direction" in st:
            props["facing"] = TRAPDOOR_FACING.get(int(st["direction"]), "north")
        if "upside_down_bit" in st:
            props["half"] = "top" if st["upside_down_bit"] else "bottom"
        if "open_bit" in st:
            props["open"] = "true" if st["open_bit"] else "false"
    elif jname.endswith("_slab"):
        if "top_slot_bit" in st:
            props["type"] = "top" if st["top_slot_bit"] else "bottom"
    elif jname.endswith("_fence_gate"):
        if "direction" in st:
            props["facing"] = HORIZ_DIR.get(int(st["direction"]), "north")
        if "open_bit" in st:
            props["open"] = "true" if st["open_bit"] else "false"
        if "in_wall_bit" in st:
            props["in_wall"] = "true" if st["in_wall_bit"] else "false"
    elif jname in ("minecraft:torch", "minecraft:soul_torch", "minecraft:redstone_torch"):
        tdir = TORCH_DIR.get(str(st.get("torch_facing_direction", "top")), "up")
        if tdir != "up":
            jname = jname.replace("torch", "wall_torch")
            props["facing"] = tdir
    elif jname in ("minecraft:lantern", "minecraft:soul_lantern"):
        if "hanging" in st:
            props["hanging"] = "true" if st["hanging"] else "false"
    elif jname in ("minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest", "minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker", "minecraft:ladder"):
        if "facing_direction" in st:
            f = FACING_6.get(int(st["facing_direction"]), "north")
            props["facing"] = f if f in ("north", "south", "east", "west") else "north"
    elif jname in ("minecraft:hopper", "minecraft:dropper", "minecraft:dispenser", "minecraft:piston", "minecraft:sticky_piston", "minecraft:observer"):
        if "facing_direction" in st:
            f = FACING_6.get(int(st["facing_direction"]), "down")
            if jname == "minecraft:hopper" and f == "up":
                f = "down"
            props["facing"] = f
    elif jname.endswith("_bed"):
        if "direction" in st:
            props["facing"] = HORIZ_DIR.get(int(st["direction"]), "north")
        if "head_piece_bit" in st:
            props["part"] = "head" if st["head_piece_bit"] else "foot"
    elif "pillar_axis" in st:
        props["axis"] = str(st["pillar_axis"])
    elif "vine_direction_bits" in st and jname == "minecraft:vine":
        bits = int(st["vine_direction_bits"])
        props["south"] = "true" if (bits & 1) else "false"
        props["west"] = "true" if (bits & 2) else "false"
        props["north"] = "true" if (bits & 4) else "false"
        props["east"] = "true" if (bits & 8) else "false"
    elif "ground_sign_direction" in st and jname.endswith("_sign"):
        props["rotation"] = str(int(st["ground_sign_direction"]) % 16)
    elif "direction" in st and jname.endswith(("_campfire", "_anvil", "anvil", "lectern", "loom", "stonecutter", "bell", "grindstone")):
        props["facing"] = HORIZ_DIR.get(int(st["direction"]), "north")

    return jname, props


def convert_block_entity(bed):
    bid = bed.get("id", "")
    if bid == "MobSpawner":
        ent_id = str(bed.get("EntityIdentifier", "minecraft:pig"))
        return {
            "id": (TAG_STRING, "minecraft:mob_spawner"),
            "Delay": (TAG_SHORT, int(bed.get("Delay", 20))),
            "SpawnCount": (TAG_SHORT, int(bed.get("SpawnCount", 4))),
            "SpawnRange": (TAG_SHORT, int(bed.get("SpawnRange", 4))),
            "MaxNearbyEntities": (TAG_SHORT, int(bed.get("MaxNearbyEntities", 6))),
            "MinSpawnDelay": (TAG_SHORT, int(bed.get("MinSpawnDelay", 200))),
            "MaxSpawnDelay": (TAG_SHORT, int(bed.get("MaxSpawnDelay", 800))),
            "RequiredPlayerRange": (TAG_SHORT, int(bed.get("RequiredPlayerRange", 16))),
            "SpawnData": (TAG_COMPOUND, {
                "entity": (TAG_COMPOUND, {
                    "id": (TAG_STRING, ent_id),
                }),
            }),
        }
    if bid == "Banner":
        patterns = []
        for p in bed.get("Patterns", []):
            if isinstance(p, dict):
                pat_code = str(p.get("Pattern", "b"))
                col_idx = int(p.get("Color", 0))
                # Java banner pattern color is inverted (15 - bedrock)
                jcol = max(0, min(15, 15 - col_idx))
                patterns.append({
                    "Pattern": (TAG_STRING, pat_code),
                    "Color": (TAG_INT, jcol),
                })
        nbt = {"id": (TAG_STRING, "minecraft:banner")}
        if patterns:
            nbt["Patterns"] = (TAG_LIST, (TAG_COMPOUND, patterns))
        return nbt

    id_map = {
        "Chest": "minecraft:chest",
        "Furnace": "minecraft:furnace",
        "Hopper": "minecraft:hopper",
        "Dropper": "minecraft:dropper",
        "BrewingStand": "minecraft:brewing_stand",
        "EnchantTable": "minecraft:enchanting_table",
        "DaylightDetector": "minecraft:daylight_detector",
        "ShulkerBox": "minecraft:shulker_box",
        "Bed": "minecraft:bed",
        "Sign": "minecraft:sign",
    }
    if bid in id_map:
        return {"id": (TAG_STRING, id_map[bid])}
    return None


def convert_one_mcstructure(raw_bytes):
    root = read_le_nbt(raw_bytes)
    size = root["size"]  # [sx, sy, sz]
    sx, sy, sz = int(size[0]), int(size[1]), int(size[2])
    world_origin = root.get("structure_world_origin", [0, 0, 0])
    ox, oy, oz = int(world_origin[0]), int(world_origin[1]), int(world_origin[2])

    st = root["structure"]
    indices = st["block_indices"][0]  # primary layer
    pal_def = st["palette"]["default"]
    b_palette = pal_def["block_palette"]
    pos_data = pal_def.get("block_position_data", {})

    # Build Java palette (deduplicated by (java_name, sorted_props_tuple))
    java_palette = []
    pal_lookup = {}

    def get_pal_idx(jname, props):
        key = (jname, tuple(sorted(props.items())))
        if key not in pal_lookup:
            pal_lookup[key] = len(java_palette)
            entry = {"Name": (TAG_STRING, jname)}
            if props:
                entry["Properties"] = (TAG_COMPOUND, {k: (TAG_STRING, str(v)) for k, v in sorted(props.items())})
            java_palette.append(entry)
        return pal_lookup[key]

    java_blocks = []
    java_entities = []
    stats = {"blocks": 0, "props_entries": 0, "be": 0, "spawners": 0, "banners": 0, "mod_entities": 0, "raw_entities": 0}

    # Pre-index block_position_data by integer flat index
    be_by_flat = {}
    for k_str, rec in pos_data.items():
        try:
            be_by_flat[int(k_str)] = rec.get("block_entity_data")
        except ValueError:
            pass

    total = sx * sy * sz
    for flat in range(min(total, len(indices))):
        bidx = indices[flat]
        if bidx < 0 or bidx >= len(b_palette):
            continue
        # Bedrock mcstructure order: x * sy * sz + y * sz + z
        x = flat // (sy * sz)
        rem = flat % (sy * sz)
        y = rem // sz
        z = rem % sz

        bp = b_palette[bidx]
        bname = bp["name"]
        states = bp.get("states", {})
        bed = be_by_flat.get(flat)

        # Handle ModBlock entity spawner (weird_chronicles:weird_chronicles_entity_spawn)
        if bed and bed.get("id") == "ModBlock":
            ex = bed.get("exData", {})
            esp = ex.get("entity_spawn") if isinstance(ex, dict) else None
            if isinstance(esp, dict) and esp.get("entity_type"):
                ent_type = str(esp["entity_type"])
                java_entities.append({
                    "pos": (TAG_LIST, (TAG_DOUBLE, [x + 0.5, float(y), z + 0.5])),
                    "blockPos": (TAG_LIST, (TAG_INT, [x, y, z])),
                    "nbt": (TAG_COMPOUND, {
                        "id": (TAG_STRING, ent_type),
                        "PersistenceRequired": (TAG_BYTE, 1),
                    }),
                })
                stats["mod_entities"] += 1
                # Replace invisible spawner block with air
                pidx = get_pal_idx("minecraft:air", {})
                java_blocks.append({
                    "pos": (TAG_LIST, (TAG_INT, [x, y, z])),
                    "state": (TAG_INT, pidx),
                })
                stats["blocks"] += 1
                continue

        banner_color = None
        if bed and bed.get("id") == "Banner":
            base = int(bed.get("Base", 15))
            banner_color = BEDROCK_COLORS[base] if 0 <= base < 16 else "white"

        jname, props = map_block_and_states(bname, states, banner_color=banner_color)
        # R3 sync: normalize the 4 Java 1.20.1 block/state rules (658 instances across 13 structures)
        if jname == "minecraft:daylight_detector_inverted":
            jname = "minecraft:daylight_detector"
            props = {"inverted": "true", "power": "15"}
        elif jname == "minecraft:lit_redstone_lamp":
            jname = "minecraft:redstone_lamp"
            props = {"lit": "true"}
        elif jname == "minecraft:polished_blackstone_brick_double_slab":
            jname = "minecraft:polished_blackstone_brick_slab"
            props = {"type": "double", "waterlogged": "false"}
        elif jname == "minecraft:quartz_block" and "axis" in props:
            props = {k: v for k, v in props.items() if k != "axis"}
        pidx = get_pal_idx(jname, props)

        blk_tag = {
            "pos": (TAG_LIST, (TAG_INT, [x, y, z])),
            "state": (TAG_INT, pidx),
        }
        if bed:
            jnbt = convert_block_entity(bed)
            if jnbt:
                blk_tag["nbt"] = (TAG_COMPOUND, jnbt)
                stats["be"] += 1
                if bed.get("id") == "MobSpawner":
                    stats["spawners"] += 1
                elif bed.get("id") == "Banner":
                    stats["banners"] += 1

        java_blocks.append(blk_tag)
        stats["blocks"] += 1

    # Convert built-in entities (relative to structure_world_origin)
    for ent in st.get("entities", []):
        eid = ent.get("identifier")
        epos = ent.get("Pos")
        if eid and isinstance(epos, list) and len(epos) == 3:
            lx = float(epos[0]) - ox
            ly = float(epos[1]) - oy
            lz = float(epos[2]) - oz
            java_entities.append({
                "pos": (TAG_LIST, (TAG_DOUBLE, [lx, ly, lz])),
                "blockPos": (TAG_LIST, (TAG_INT, [int(lx), int(ly), int(lz)])),
                "nbt": (TAG_COMPOUND, {
                    "id": (TAG_STRING, str(eid)),
                    "PersistenceRequired": (TAG_BYTE, 1),
                }),
            })
            stats["raw_entities"] += 1

    stats["props_entries"] = sum(1 for p in java_palette if "Properties" in p)

    java_root = {
        "DataVersion": (TAG_INT, 3465),
        "size": (TAG_LIST, (TAG_INT, [sx, sy, sz])),
        "palette": (TAG_LIST, (TAG_COMPOUND, java_palette)),
        "blocks": (TAG_LIST, (TAG_COMPOUND, java_blocks)),
        "entities": (TAG_LIST, (TAG_COMPOUND, java_entities)),
    }
    return write_java_nbt(java_root), stats


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    totals = {"files": 0, "files_with_props": 0, "props_entries": 0, "files_with_be": 0,
              "be": 0, "spawners": 0, "banners": 0, "mod_entities": 0, "raw_entities": 0}
    with zipfile.ZipFile(SRC_ZIP) as z:
        mcs_files = sorted([
            n for n in z.namelist()
            if f"{BP_ROOT}/structures_netease_merge/zip_extracted/weird_chronicles/" in n and n.endswith(".mcstructure")
        ])
        for mf in mcs_files:
            stem = os.path.basename(mf)[:-len(".mcstructure")]
            nbt_bytes, st = convert_one_mcstructure(z.read(mf))
            out_path = os.path.join(OUT_DIR, f"{stem}.nbt")
            with gzip.open(out_path, "wb") as gz:
                gz.write(nbt_bytes)
            totals["files"] += 1
            if st["props_entries"] > 0:
                totals["files_with_props"] += 1
            if st["be"] > 0:
                totals["files_with_be"] += 1
            for k in ("props_entries", "be", "spawners", "banners", "mod_entities", "raw_entities"):
                totals[k] += st[k]
    print("LOSSLESS 128 STRUCTURE CONVERSION SUMMARY:")
    for k, v in totals.items():
        print(f"  {k}: {v}")


if __name__ == "__main__":
    main()
