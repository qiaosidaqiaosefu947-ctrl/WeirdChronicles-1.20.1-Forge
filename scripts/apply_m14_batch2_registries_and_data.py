#!/usr/bin/env python3
"""
Batch 2 Fixes (#01, #03, #09, #10, #14, #15, #16, #24, #25, #27, #28, #30 hitboxes/textures):
- #01: Import WeirdBowItem in ModItems.java
- #15: Exact attack damage for all 34 weapons/tools + 13 indestructible god weapons
- #16: Exact defense/enchantmentValue/unbreakable for all 34 armors in WeirdArmorMaterial.java & ModItems.java
- #27: 16 non-food consumables -> nutrition(0).saturationMod(0.0f).alwaysEat()
- #03, #09, #10, #30: Exact ATTACK_DAMAGE (105 entities), KNOCKBACK_RESISTANCE (<=1.0), .fireImmune(),
  NPC/Utility/Monster classification (WeirdUtilityEntity), 6 exact collision boxes, COMMON_BENCH/FAN textures
- #14, #24, #25, #28: 12 lightLevel 1->15, 44 WeirdGeoBlock -> registerGeoBlock,
  requiresCorrectToolForDrops + data/minecraft/tags/blocks/mineable/* & needs_*_tool.json,
  leaf loot tables match_tool (shears/silk touch)
"""
import json
import re
import zipfile
from pathlib import Path

INTER = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate")
BASE = INTER / "WeirdChronicles-1.20.1-Forge-Port"
ORIG_ZIP = Path("/working_dir/c_21ea969abea0a864/user_uploaded_files/ttl=63d/user_uploaded/怪异录_全解密.zip")

orig_entities = json.loads((INTER / "orig_entities_truth.json").read_text(encoding="utf-8"))
orig_weapons = json.loads((INTER / "orig_weapons_truth.json").read_text(encoding="utf-8"))
orig_armors = json.loads((INTER / "orig_armors_truth.json").read_text(encoding="utf-8"))

# ==============================================================================
# 1. Create WeirdUtilityEntity.java (#10)
# ==============================================================================
utility_java = """package com.weirdchronicles.entity;

import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Stationary, non-hostile functional entity for teleport_stone, scarecrow, common_bench.
 */
public class WeirdUtilityEntity extends WeirdGeoEntity {
    public WeirdUtilityEntity(EntityType<? extends PathfinderMob> type, Level level,
                              String geo, String tex, String anim, String idleAnim, String walkAnim) {
        super(type, level, geo, tex, anim, idleAnim, walkAnim);
    }

    @Override
    protected void registerGoals() {
        // Stationary utility entity: no movement or attack goals
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null && "scarecrow".equals(key.getPath())) {
            // Scarecrow accepts damage hits as a training dummy without dying
            return super.hurt(source, Math.min(amount, 0.0f));
        }
        return false;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null && "teleport_stone".equals(key.getPath())) {
            if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
                ModNetwork.sendToPlayer(OpenGuiPacket.towerScreen(), sp);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }
}
"""
(BASE / "src/main/java/com/weirdchronicles/entity/WeirdUtilityEntity.java").write_text(utility_java, encoding="utf-8")
print("WROTE WeirdUtilityEntity.java")

# ==============================================================================
# 2. Fix WeirdArmorMaterial.java (#16)
# ==============================================================================
armor_mat_java = """package com.weirdchronicles.item;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Armor materials calibrated 1:1 against original netease_items_beh armor JSONs.
 * Slot order matches EquipmentSlot.getIndex(): [boots(0), leggings(1), chestplate(2), helmet(3)].
 * getDurabilityForType returns 0 to preserve original max_damage: -1 (indestructible).
 */
public enum WeirdArmorMaterial implements ArmorMaterial {
    HUNTER("hunter", 0, new int[]{2, 5, 6, 2}, 9, 0.0F, 0.00F),
    TUNGSTEN_STEEL("tungsten_steel", 0, new int[]{2, 5, 6, 2}, 10, 0.5F, 0.00F),
    BLACK_IRON("black_iron", 0, new int[]{3, 6, 8, 3}, 15, 1.5F, 0.05F),
    SEAL_DEMON("seal_demon", 0, new int[]{3, 6, 8, 3}, 15, 2.0F, 0.05F),
    COW("cow", 0, new int[]{0, 0, 0, 20}, 15, 2.0F, 0.10F),
    LION("lion", 0, new int[]{0, 0, 0, 3}, 15, 1.5F, 0.05F),
    HEROIC("heroic", 0, new int[]{3, 6, 8, 3}, 25, 2.5F, 0.10F),
    WRONG_SOUL("wrong_soul", 0, new int[]{5, 5, 5, 5}, 25, 3.0F, 0.15F),
    REBIRTH("rebirth", 0, new int[]{5, 5, 5, 5}, 25, 3.5F, 0.15F),
    YAMA("yama", 0, new int[]{5, 5, 5, 5}, 25, 4.0F, 0.20F),
    DEFAULT("weird_chronicles_default", 0, new int[]{3, 6, 8, 3}, 15, 1.0F, 0.00F);

    private final String name;
    private final int durabilityMultiplier;
    private final int[] defenseForSlot;
    private final int enchantmentValue;
    private final float toughness;
    private final float knockbackResistance;

    WeirdArmorMaterial(String name, int durabilityMultiplier, int[] defenseForSlot, int enchantmentValue, float toughness, float knockbackResistance) {
        this.name = name;
        this.durabilityMultiplier = durabilityMultiplier;
        this.defenseForSlot = defenseForSlot;
        this.enchantmentValue = enchantmentValue;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    @Override public int getDurabilityForType(ArmorItem.Type type) { return durabilityMultiplier; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return defenseForSlot[type.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return enchantmentValue; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public String getName() { return WeirdChroniclesMod.MOD_ID + ":" + name; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return knockbackResistance; }
}
"""
(BASE / "src/main/java/com/weirdchronicles/item/WeirdArmorMaterial.java").write_text(armor_mat_java, encoding="utf-8")
print("UPDATED WeirdArmorMaterial.java (#16)")

# ==============================================================================
# 3. Fix ModItems.java (#01, #15, #16, #27)
# ==============================================================================
mi_path = BASE / "src/main/java/com/weirdchronicles/registry/ModItems.java"
mi_lines = mi_path.read_text(encoding="utf-8").splitlines()

# #01: Ensure WeirdBowItem import exists
if not any("import com.weirdchronicles.item.WeirdBowItem;" in l for l in mi_lines):
    for i, l in enumerate(mi_lines):
        if "import com.weirdchronicles.item.WeirdArmorMaterial;" in l:
            mi_lines.insert(i + 1, "import com.weirdchronicles.item.WeirdBowItem;")
            break
assert any("import com.weirdchronicles.item.WeirdBowItem;" in l for l in mi_lines), "Failed to add WeirdBowItem import"

non_food_consumables = {
    "antidote", "chapter_dim0", "chapter_dim1", "chapter_dim2", "chapter_dim3",
    "chapter_dim4", "chapter_dim5", "chapter_dim6", "chapter_dim7", "chapter_dim8",
    "chapter_dim9", "hangover_pill", "liquor", "lucky_money", "seal_demon_scroll",
    "wrong_soul_fruit"
}

weapons_fixed = 0
indestructible_weapons = 0
armors_fixed = 0
consumables_fixed = 0

new_mi_lines = []
for line in mi_lines:
    m_id = re.search(r'ITEMS\.register\("([^"]+)"', line)
    if not m_id:
        new_mi_lines.append(line)
        continue
    iid = m_id.group(1)
    full_id = f"weird_chronicles:{iid}"

    # #27: 16 non-food consumables -> nutrition(0).saturationMod(0.0f).alwaysEat()
    if iid in non_food_consumables and "FoodProperties.Builder()" in line:
        line = re.sub(
            r'nutrition\(\d+\)\.saturationMod\([0-9.]+f\)',
            'nutrition(0).saturationMod(0.0f)',
            line
        )
        consumables_fixed += 1

    # #16: 34 armors -> remove .durability(400) so WeirdArmorMaterial's 0 durability makes them unbreakable
    if "new ArmorItem(" in line:
        line = line.replace("new Item.Properties().durability(400)", "new Item.Properties().stacksTo(1)")
        armors_fixed += 1

    # #15: 34 weapons/tools -> exact attackDamageModifier = orig_damage - 4 (player base 1 + Tiers.DIAMOND 3 = 4)
    # and remove .durability(500) for original indestructible weapons (max_damage is None or <= 0)
    if full_id in orig_weapons and "WeirdGeo" in line:
        w = orig_weapons[full_id]
        orig_dmg = int(w["attack_damage"])
        max_dmg = w.get("max_damage")
        # Sword/Pickaxe take int modifier; Axe/Shovel take float modifier
        bonus = orig_dmg - 4
        if "WeirdGeoAxeItem(" in line or "WeirdGeoShovelItem(" in line:
            line = re.sub(
                r'(Tiers\.DIAMOND,\s*)-?[0-9.]+f(\s*,)',
                lambda m: f"{m.group(1)}{float(bonus):.1f}f{m.group(2)}",
                line
            )
        else:
            line = re.sub(
                r'(Tiers\.DIAMOND,\s*)-?\d+(\s*,)',
                lambda m: f"{m.group(1)}{bonus}{m.group(2)}",
                line
            )
        if max_dmg is None or int(max_dmg) <= 0:
            line = re.sub(r'new Item\.Properties\(\)\.durability\(\d+\)', 'new Item.Properties().stacksTo(1)', line)
            indestructible_weapons += 1
        else:
            line = re.sub(r'new Item\.Properties\(\)\.durability\(\d+\)', f'new Item.Properties().durability({int(max_dmg)})', line)
        weapons_fixed += 1

    new_mi_lines.append(line)

mi_path.write_text("\n".join(new_mi_lines) + "\n", encoding="utf-8")
print(f"UPDATED ModItems.java: #01 import OK, #15 weapons={weapons_fixed} (indestructible={indestructible_weapons}), #16 armors={armors_fixed}, #27 consumables={consumables_fixed}")

# ==============================================================================
# 4. Fix ModEntities.java (#03, #09, #10, #30 hitboxes & COMMON_BENCH/FAN textures)
# ==============================================================================
me_path = BASE / "src/main/java/com/weirdchronicles/registry/ModEntities.java"
me_lines = me_path.read_text(encoding="utf-8").splitlines()

peaceful_npcs = {"taoist_lin", "weird_traveler", "waiter", "secret_woman", "sword_idiot"}
utility_entities = {"teleport_stone", "scarecrow", "common_bench"}
exact_hitboxes = {
    "chain_iron_beast": (3.0, 5.1),
    "chain_iron_man": (1.5, 6.1),
    "drought_demon": (2.5, 7.2),
    "rattan": (1.0, 5.5),
    "rattan_gg": (1.0, 5.5),
    "sword_soul": (1.5, 6.1),
}

# Check original textures for common_bench and fan in original RP
orig_tex_fix = {}
with zipfile.ZipFile(ORIG_ZIP) as zf:
    for ename in ["common_bench", "fan"]:
        for n in zf.namelist():
            if f"/entity/{ename}.json" in n or f"/entity/{ename}.entity.json" in n:
                raw = zf.read(n).decode("utf-8", errors="ignore")
                m_t = re.search(r'"default"\s*:\s*"([^"]+)"', raw)
                if m_t:
                    tpath = m_t.group(1)
                    tbase = tpath.split("/")[-1] + ".png"
                    orig_tex_fix[ename] = tbase
print("Original texture check for common_bench/fan:", orig_tex_fix)

# Make sure common_bench.png / fan.png exist in assets/weird_chronicles/textures/entity/
tex_dir = BASE / "src/main/resources/assets/weird_chronicles/textures/entity"
with zipfile.ZipFile(ORIG_ZIP) as zf:
    all_pngs = [n for n in zf.namelist() if n.endswith(".png")]
    for ename, tfile in orig_tex_fix.items():
        if not (tex_dir / tfile).exists():
            matches = [n for n in all_pngs if n.endswith("/" + tfile)]
            if matches:
                (tex_dir / tfile).write_bytes(zf.read(matches[0]))
                print(f"EXTRACTED missing entity texture {tfile} from {matches[0]}")

new_me_lines = []
atk_updated = 0
kbr_added = 0
fire_added = 0
class_fixed = 0
hitbox_fixed = 0

for line in me_lines:
    # Entity registration lines
    m_reg = re.search(r'register\("([^"]+)",\s*ENTITIES\.register\("([^"]+)"', line)
    if m_reg:
        eid = m_reg.group(1)
        truth = orig_entities.get(eid, {})

        # #10: NPC / Utility / Monster classification
        if eid in peaceful_npcs:
            line = line.replace("WeirdMonsterEntity", "WeirdNpcEntity").replace("MobCategory.MONSTER", "MobCategory.CREATURE")
            class_fixed += 1
        elif eid in utility_entities:
            line = line.replace("WeirdMonsterEntity", "WeirdUtilityEntity").replace("WeirdNpcEntity", "WeirdUtilityEntity")
            line = line.replace("MobCategory.MONSTER", "MobCategory.MISC").replace("MobCategory.CREATURE", "MobCategory.MISC")
            class_fixed += 1
        elif eid == "a_song":
            line = line.replace("WeirdNpcEntity", "WeirdMonsterEntity").replace("MobCategory.CREATURE", "MobCategory.MONSTER")
            class_fixed += 1

        # #30: Exact hitboxes for 6 entities
        if eid in exact_hitboxes:
            w, h = exact_hitboxes[eid]
            line = re.sub(r'\.sized\([0-9.]+f,\s*[0-9.]+f\)', f'.sized({w:.1f}f, {h:.1f}f)', line)
            hitbox_fixed += 1

        # #30: Fix COMMON_BENCH / FAN placeholder textures if matched
        if eid in orig_tex_fix:
            tfile = orig_tex_fix[eid]
            if (tex_dir / tfile).exists():
                line = re.sub(r'"[^"]+\.png"', f'"{tfile}"', line, count=1)

        # #09: .fireImmune() on EntityType.Builder
        if truth.get("fire_immune") and ".fireImmune()" not in line:
            line = line.replace('.build("', '.fireImmune().build("')
            fire_added += 1

        new_me_lines.append(line)
        continue

    # Entity attribute lines: event.put(CONST.get(), PathfinderMob.createMobAttributes()...)
    m_attr = re.search(r'event\.put\(([A-Z0-9_]+)\.get\(\),', line)
    if m_attr:
        const_name = m_attr.group(1)
        eid = const_name.lower()
        truth = orig_entities.get(eid)
        if truth is not None:
            # #03: Exact ATTACK_DAMAGE
            orig_atk = truth.get("attack")
            if orig_atk is not None:
                line = re.sub(
                    r'\.add\(Attributes\.ATTACK_DAMAGE,\s*[0-9.]+D\)',
                    f'.add(Attributes.ATTACK_DAMAGE, {float(orig_atk):.1f}D)',
                    line
                )
                atk_updated += 1
            # #09: Exact KNOCKBACK_RESISTANCE (clamped <= 1.0)
            kbr = truth.get("kbr", 0.0)
            if kbr > 0.0 and "KNOCKBACK_RESISTANCE" not in line:
                line = line.replace('.build());', f'.add(Attributes.KNOCKBACK_RESISTANCE, {min(1.0, float(kbr)):.2f}D).build());')
                kbr_added += 1

    new_me_lines.append(line)

me_path.write_text("\n".join(new_me_lines) + "\n", encoding="utf-8")
print(f"UPDATED ModEntities.java: #03 atk={atk_updated}, #09 kbr={kbr_added} fireImmune={fire_added}, #10 class={class_fixed}, #30 hitbox={hitbox_fixed}")

# ==============================================================================
# 5. Fix ModBlocks.java (#14, #24, #25) & Create Minecraft Block Tags (#14)
# ==============================================================================
mb_path = BASE / "src/main/java/com/weirdchronicles/registry/ModBlocks.java"
mb_lines = mb_path.read_text(encoding="utf-8").splitlines()

light_fixed = 0
geo_fixed = 0
tool_req_fixed = 0

pickaxe_blocks = []
axe_blocks = []
shovel_blocks = []
hoe_blocks = []
needs_stone = []
needs_iron = []
needs_diamond = []

new_mb_lines = []
for line in mb_lines:
    m_b = re.search(r'register(?:Geo)?Block\("([^"]+)"', line)
    if not m_b:
        new_mb_lines.append(line)
        continue
    bid = m_b.group(1)

    # #24: lightLevel(s -> 1) -> lightLevel(s -> 15)
    if ".lightLevel(s -> 1)" in line:
        line = line.replace(".lightLevel(s -> 1)", ".lightLevel(s -> 15)")
        light_fixed += 1

    # #25: All WeirdGeoBlock must use registerGeoBlock
    if "new WeirdGeoBlock(" in line and "registerBlock(" in line:
        line = line.replace("registerBlock(", "registerGeoBlock(", 1)
        geo_fixed += 1

    # #14: Classify mining tags & requiresCorrectToolForDrops
    is_unbreakable = "strength(-1.0f" in line
    if not is_unbreakable:
        if any(k in bid for k in ["_ore", "_brick", "_block", "_stone", "tombstone_stone", "statue_", "lantern", "vase", "cup"]):
            pickaxe_blocks.append(f"weird_chronicles:{bid}")
            if any(k in bid for k in ["_ore", "_brick", "_block", "dark_soul_stone"]):
                if ".requiresCorrectToolForDrops()" not in line:
                    line = line.replace("BlockBehaviour.Properties.of()", "BlockBehaviour.Properties.of().requiresCorrectToolForDrops()", 1)
                    tool_req_fixed += 1
                if any(k in bid for k in ["rebirth", "wrong_soul", "dark_soul"]):
                    needs_diamond.append(f"weird_chronicles:{bid}")
                elif any(k in bid for k in ["black_iron", "blood_jade", "jade", "tungsten_steel", "gloomy", "ruin"]):
                    needs_iron.append(f"weird_chronicles:{bid}")
                else:
                    needs_stone.append(f"weird_chronicles:{bid}")
        elif any(k in bid for k in ["_log", "_plank", "_bench", "_table", "_screen", "coffin", "tombstone_wood"]):
            axe_blocks.append(f"weird_chronicles:{bid}")
        elif any(k in bid for k in ["_dirt", "_grass", "_gravel"]):
            shovel_blocks.append(f"weird_chronicles:{bid}")
        elif any(k in bid for k in ["_leaves"]):
            hoe_blocks.append(f"weird_chronicles:{bid}")

    new_mb_lines.append(line)

mb_path.write_text("\n".join(new_mb_lines) + "\n", encoding="utf-8")
print(f"UPDATED ModBlocks.java: #24 light15={light_fixed}, #25 geoBlock={geo_fixed}, #14 requiresTool={tool_req_fixed}")

# Write data/minecraft/tags/blocks/mineable/* & needs_*_tool.json
tag_base = BASE / "src/main/resources/data/minecraft/tags/blocks"
def write_tag(rel, values):
    p = tag_base / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({"replace": False, "values": sorted(set(values))}, indent=2) + "\n", encoding="utf-8")

write_tag("mineable/pickaxe.json", pickaxe_blocks)
write_tag("mineable/axe.json", axe_blocks)
write_tag("mineable/shovel.json", shovel_blocks)
write_tag("mineable/hoe.json", hoe_blocks)
write_tag("needs_stone_tool.json", needs_stone)
write_tag("needs_iron_tool.json", needs_iron)
write_tag("needs_diamond_tool.json", needs_diamond)
print(f"WROTE 7 Minecraft block tags (#14): pickaxe={len(pickaxe_blocks)}, axe={len(axe_blocks)}, shovel={len(shovel_blocks)}, hoe={len(hoe_blocks)}")

# ==============================================================================
# 6. Fix Leaf Loot Tables (#28)
# ==============================================================================
lt_dir = BASE / "src/main/resources/data/weird_chronicles/loot_tables/blocks"
leaf_sapling_map = {
    "locust_leaves": "weird_chronicles:locust_sapling",
    "weird_chronicles_pink_peach_leaves": "weird_chronicles:weird_chronicles_peach_sapling",
    "weird_chronicles_pink_peach_leaves_glow": "weird_chronicles:weird_chronicles_peach_sapling",
    "weird_chronicles_red_peach_leaves": "weird_chronicles:weird_chronicles_peach_sapling",
    "weird_chronicles_red_peach_leaves_glow": "weird_chronicles:weird_chronicles_peach_sapling",
    "weird_chronicles_white_peach_leaves": "weird_chronicles:weird_chronicles_peach_sapling",
    "weird_chronicles_white_peach_leaves_glow": "weird_chronicles:weird_chronicles_peach_sapling",
}
for leaf_id, sapling_id in leaf_sapling_map.items():
    lt = {
        "type": "minecraft:block",
        "pools": [
            {
                "rolls": 1.0,
                "entries": [
                    {
                        "type": "minecraft:alternatives",
                        "children": [
                            {
                                "type": "minecraft:item",
                                "name": f"weird_chronicles:{leaf_id}",
                                "conditions": [
                                    {
                                        "condition": "minecraft:any_of",
                                        "terms": [
                                            {"condition": "minecraft:match_tool", "predicate": {"items": ["minecraft:shears"]}},
                                            {"condition": "minecraft:match_tool", "predicate": {"enchantments": [{"enchantment": "minecraft:silk_touch", "levels": {"min": 1}}]}}
                                        ]
                                    }
                                ]
                            },
                            {
                                "type": "minecraft:item",
                                "name": sapling_id,
                                "conditions": [
                                    {"condition": "minecraft:random_chance", "chance": 0.08}
                                ]
                            }
                        ]
                    }
                ]
            }
        ]
    }
    (lt_dir / f"{leaf_id}.json").write_text(json.dumps(lt, indent=2) + "\n", encoding="utf-8")
print(f"UPDATED {len(leaf_sapling_map)} leaf loot tables with minecraft:match_tool (#28)")
