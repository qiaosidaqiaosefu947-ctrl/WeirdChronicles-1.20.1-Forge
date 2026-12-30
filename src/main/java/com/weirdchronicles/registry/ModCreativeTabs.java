package com.weirdchronicles.registry;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.item.WeirdBowItem;
import com.weirdchronicles.item.WeirdGeoAxeItem;
import com.weirdchronicles.item.WeirdGeoPickaxeItem;
import com.weirdchronicles.item.WeirdGeoShovelItem;
import com.weirdchronicles.item.WeirdGeoSwordItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.Set;

/**
 * R12.3: Five cleanly separated Creative Mode Tabs:
 * 1) 怪异录 · 装备 (Armor)
 * 2) 怪异录 · 武器 (3D Weapons, Tools, Bows, Arrows)
 * 3) 怪异录 · 饰品 (Artifacts / 法宝)
 * 4) 怪异录 · 实用与食用 (Player-usable items, foods, chapters, talismans, and ONLY blank soul_talisman)
 * 5) 怪异录 · 杂物 (Materials, ores, blocks, coins, chapter chips, spawn eggs)
 *
 * Pre-filled mob soul talismans (soul_talisman_*) and internal/technical items are excluded.
 */
public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WeirdChroniclesMod.MOD_ID);

    public enum Category {
        EQUIPMENT,
        WEAPONS,
        ACCESSORIES,
        CONSUMABLES,
        MISC,
        HIDDEN
    }

    private static final Set<String> ACCESSORY_IDS = Set.of(
        "black_hand", "black_iron_essence", "blast", "blood_jade_necklace",
        "chain_iron_horn", "chain_iron_strip", "corpse_talisman", "demon_sword",
        "experience_scroll", "fallen_sword_mourn", "fox_tail", "god_heart",
        "heroic_heart", "hunter_heart", "jade_bracelet", "karma",
        "make_money", "peach_hairpin", "refraction", "revolt_heart",
        "shroud", "spring_aegis", "suppress_evil", "sword_shell",
        "tiger_bone", "tiger_stick"
    );

    private static final Set<String> USABLE_UTILITY_IDS = Set.of(
        "weird_chronicles",
        "soul_talisman",
        "gossip_compass",
        "increase_stone",
        "protection_scroll",
        "repair_stone",
        "pig_bait",
        "firecracker_small",
        "firecracker_large",
        "dead_soul_bell",
        "yama_token",
        "demon_sword_seal",
        "fallen_sword_mourn_seal"
    );

    private static final Set<String> HIDDEN_IDS = Set.of(
        "evil_slave_weapon",
        "mountain_weapon",
        "poacher_weapon",
        "weird_chronicles_barrier",
        "weird_chronicles_entity_spawn",
        "common_bench_spawn_egg",
        "fan_spawn_egg",
        "soul_spawn_egg",
        "teleport_stone_spawn_egg"
    );

    /**
     * Pure deterministic classifier used by all 5 creative tabs and verified by JUnit 5.
     */
    public static Category classify(String path, Item item) {
        if (path == null || path.isEmpty()) return Category.HIDDEN;

        // Hide pre-filled soul talismans (keep ONLY blank soul_talisman), internal items, and pet spawn eggs
        if (path.startsWith("soul_talisman_") || path.endsWith("_pet_spawn_egg") || HIDDEN_IDS.contains(path)) {
            return Category.HIDDEN;
        }

        // 1. 装备 (Armor)
        if (item instanceof ArmorItem) {
            return Category.EQUIPMENT;
        }

        // 2. 武器 (Combat weapons only: Swords, Axes, Bows, Arrows)
        if (item instanceof WeirdGeoSwordItem
            || item instanceof WeirdGeoAxeItem
            || item instanceof WeirdBowItem
            || path.endsWith("_arrow")) {
            return Category.WEAPONS;
        }

        // 3. 饰品 (法宝 artifacts & stone_ring_0..8)
        if (ACCESSORY_IDS.contains(path) || path.startsWith("stone_ring_")) {
            return Category.ACCESSORIES;
        }

        // 4. 实用与食用 (Tools: Pickaxes/Shovels, Foods, chapters, usable scrolls/items, consumable talismans, blank soul_talisman)
        if (item instanceof WeirdGeoPickaxeItem || item instanceof WeirdGeoShovelItem) {
            return Category.CONSUMABLES;
        }
        if (item != null && item.isEdible()) {
            return Category.CONSUMABLES;
        }
        if (USABLE_UTILITY_IDS.contains(path)
            || path.startsWith("talisman_")
            || (path.startsWith("chapter_dim") && !path.startsWith("chapter_chip_"))) {
            return Category.CONSUMABLES;
        }

        // 5. 杂物 (Materials, ores, blocks, coins, chips, spawn eggs)
        return Category.MISC;
    }

    private static int weaponSortOrder(String path, Item item) {
        if (item instanceof WeirdGeoSwordItem) return 0;
        if (item instanceof WeirdGeoAxeItem) return 1;
        if (item instanceof WeirdBowItem) return 2;
        if (path != null && path.endsWith("_arrow")) return 3;
        return 4;
    }

    private static void populateCategory(Category target, CreativeModeTab.Output output) {
        java.util.List<java.util.Map.Entry<String, Item>> matched = new java.util.ArrayList<>();
        for (RegistryObject<Item> ro : ModItems.ITEMS.getEntries()) {
            ResourceLocation id = ro.getId();
            Item item = ro.get();
            if (id != null && classify(id.getPath(), item) == target) {
                matched.add(java.util.Map.entry(id.getPath(), item));
            }
        }
        if (target == Category.WEAPONS) {
            matched.sort((a, b) -> {
                int cmp = Integer.compare(weaponSortOrder(a.getKey(), a.getValue()),
                                          weaponSortOrder(b.getKey(), b.getValue()));
                return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
            });
        }
        for (var e : matched) {
            output.accept(e.getValue());
        }
    }

    public static final RegistryObject<CreativeModeTab> EQUIPMENT_TAB = TABS.register("equipment", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + WeirdChroniclesMod.MOD_ID + ".equipment"))
            .icon(() -> new ItemStack(ModItems.BLACK_IRON_CHESTPLATE.get()))
            .displayItems((params, output) -> populateCategory(Category.EQUIPMENT, output))
            .build()
    );

    public static final RegistryObject<CreativeModeTab> WEAPONS_TAB = TABS.register("weapons", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + WeirdChroniclesMod.MOD_ID + ".weapons"))
            .icon(() -> new ItemStack(ModItems.SEAL_DEMON_SWORD.get()))
            .displayItems((params, output) -> populateCategory(Category.WEAPONS, output))
            .build()
    );

    public static final RegistryObject<CreativeModeTab> ACCESSORIES_TAB = TABS.register("accessories", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + WeirdChroniclesMod.MOD_ID + ".accessories"))
            .icon(() -> new ItemStack(ModItems.JADE_BRACELET.get()))
            .displayItems((params, output) -> populateCategory(Category.ACCESSORIES, output))
            .build()
    );

    public static final RegistryObject<CreativeModeTab> CONSUMABLES_TAB = TABS.register("consumables", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + WeirdChroniclesMod.MOD_ID + ".consumables"))
            .icon(() -> new ItemStack(ModItems.WEIRD_CHRONICLES.get()))
            .displayItems((params, output) -> populateCategory(Category.CONSUMABLES, output))
            .build()
    );

    public static final RegistryObject<CreativeModeTab> MISC_TAB = TABS.register("misc", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + WeirdChroniclesMod.MOD_ID + ".misc"))
            .icon(() -> new ItemStack(ModItems.GOLD_COIN.get()))
            .displayItems((params, output) -> populateCategory(Category.MISC, output))
            .build()
    );
}
