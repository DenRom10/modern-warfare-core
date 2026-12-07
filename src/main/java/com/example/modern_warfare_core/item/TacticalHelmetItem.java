package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * FAST-style ballistic tactical helmet with dual-tube NVG & FLIR thermal optics.
 * While equipped on the head, press [R] to cycle OFF -> FLIR White-Hot -> FLIR Black-Hot -> NVG Green.
 */
public class TacticalHelmetItem extends ArmorItem {
    public static final ArmorMaterial TACTICAL_MATERIAL = new ArmorMaterial() {
        @Override
        public int getDurabilityForType(Type type) {
            return 385;
        }

        @Override
        public int getDefenseForType(Type type) {
            return 3;
        }

        @Override
        public int getEnchantmentValue() {
            return 12;
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_IRON;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.IRON_INGOT);
        }

        @Override
        public String getName() {
            return ModernWarfareCore.MOD_ID + ":tactical";
        }

        @Override
        public float getToughness() {
            return 2.0F;
        }

        @Override
        public float getKnockbackResistance() {
            return 0.05F;
        }
    };

    public TacticalHelmetItem(Properties properties) {
        super(TACTICAL_MATERIAL, Type.HELMET, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.tactical_helmet.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.tactical_helmet.stats").withStyle(ChatFormatting.GREEN));
    }
}
