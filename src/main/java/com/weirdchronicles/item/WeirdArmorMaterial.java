package com.weirdchronicles.item;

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
