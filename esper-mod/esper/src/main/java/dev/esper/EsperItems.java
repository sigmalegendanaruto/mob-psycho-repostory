package dev.esper;

import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.recipe.Ingredient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Rarity;

public class EsperItems {
    /** The implant is worn in the head slot (right-click to equip). It has no armor value. */
    public static final ArmorMaterial MATERIAL = new ArmorMaterial() {
        public int getDurability(ArmorItem.Type type) { return 5000; }
        public int getProtection(ArmorItem.Type type) { return 0; }
        public int getEnchantability() { return 0; }
        public SoundEvent getEquipSound() { return SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE; }
        public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
        public String getName() { return "esper_implant"; }
        public float getToughness() { return 0; }
        public float getKnockbackResistance() { return 0; }
    };

    public static final Item IMPLANT = new ArmorItem(MATERIAL, ArmorItem.Type.HELMET, new Item.Settings().rarity(Rarity.EPIC));
}
