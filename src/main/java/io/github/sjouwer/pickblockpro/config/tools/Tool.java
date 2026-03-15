package io.github.sjouwer.pickblockpro.config.tools;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.util.EnchantmentUtil;
import io.github.sjouwer.pickblockpro.util.InfoProvider;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.function.Predicate;

import static io.github.sjouwer.pickblockpro.util.EnchantmentUtil.getLevel;

//Field stuff needed to get it to work with Auto Config without needing to use a lot of duplicate code
public class Tool {
    public ItemEnchantments getEnchantments(boolean allowIncompatibleEnchantments, EntityType<?> entity) {
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        Field[] fields = this.getClass().getDeclaredFields();
        for(Field field: fields) {
            try {
                Holder<Enchantment> enchantment = EnchantmentUtil.getHolder(field.getName());
                if (enchantment == null) continue;

                if (field.getType().equals(int.class)) {
                    int level = Math.min(field.getInt(this), allowIncompatibleEnchantments ? 255 : enchantment.value().getMaxLevel());
                    enchantments.upgrade(enchantment, level);
                }
                if (field.getType().equals(boolean.class) && field.getBoolean(this)) {
                    enchantments.upgrade(enchantment, 1);
                }
            }
            catch (Exception e) {
                InfoProvider.sendError(Component.literal("Issue setting " + field.getName() + " enchantment"));
                e.printStackTrace();
            }
        }

        if(!allowIncompatibleEnchantments) {
            filterEnchantments(enchantments, entity);
        }

        return enchantments.toImmutable();
    }

    public Item getItem() {
        try {
            Field field = this.getClass().getDeclaredField("item");
            String itemId = (String) field.get(this);
            ResourceLocation resourceLocation = ResourceLocation.tryParse(itemId);
            if(resourceLocation == null) {
                InfoProvider.sendWarning(Component.literal("Failed to parse Item ID: " + itemId));
                return Items.AIR;
            }

            Item item = BuiltInRegistries.ITEM.getValue(resourceLocation);
            if(item.equals(Items.AIR)) {
                InfoProvider.sendWarning(Component.literal("Unknown Item ID: " + itemId));
            }

            return item;
        } catch (Exception e) {
            InfoProvider.sendError(Component.literal("Pick Block Pro config error"));
            e.printStackTrace();
            return Items.AIR;
        }
    }

    public ItemStack getItemStack(boolean enchantItem, boolean allowIncompatibleEnchantments) {
        return getItemStack(enchantItem, allowIncompatibleEnchantments, null);
    }

    public ItemStack getItemStack(boolean enchantItem, boolean allowIncompatibleEnchantments, EntityType<?> entity) {
        ItemStack toolStack = getItem().getDefaultInstance();

        if (enchantItem) {
            ItemEnchantments enchantments = getEnchantments(allowIncompatibleEnchantments, entity);
            EnchantmentHelper.setEnchantments(toolStack, enchantments);
        }

        return toolStack;
    }

    private void filterEnchantments(ItemEnchantments.Mutable enchantments, EntityType<?> entity) {
        if (entity != null && entity.is(EntityTypeTags.UNDEAD) && getLevel(enchantments, Enchantments.SMITE) > 0) {
            enchantments.removeIf(containsAny(
                    Enchantments.SHARPNESS,
                    Enchantments.BANE_OF_ARTHROPODS,
                    Enchantments.BREACH,
                    Enchantments.DENSITY));
        }
        else if (entity != null && entity.is(EntityTypeTags.ARTHROPOD) && getLevel(enchantments, Enchantments.BANE_OF_ARTHROPODS) > 0) {
            enchantments.removeIf(containsAny(
                    Enchantments.SHARPNESS,
                    Enchantments.SMITE,
                    Enchantments.BREACH,
                    Enchantments.DENSITY));
        }
        else {
            enchantments.removeIf(containsAny(
                    Enchantments.SMITE,
                    Enchantments.BANE_OF_ARTHROPODS));
        }

        if (getLevel(enchantments, Enchantments.DENSITY) > 0) {
            enchantments.removeIf(containsAny(Enchantments.BREACH));
        }

        if (getLevel(enchantments, Enchantments.SILK_TOUCH) > 0 && PickBlockPro.getConfig().preferSilkTouch()) {
            enchantments.removeIf(containsAny((Enchantments.FORTUNE)));
        }
        else if (getLevel(enchantments, Enchantments.FORTUNE) > 0) {
            enchantments.removeIf(containsAny(Enchantments.SILK_TOUCH));
        }

        if (getLevel(enchantments, Enchantments.INFINITY) > 0) {
            enchantments.removeIf(containsAny(Enchantments.MENDING));
        }

        if (getLevel(enchantments, Enchantments.MULTISHOT) > 0) {
            enchantments.removeIf(containsAny(Enchantments.PIERCING));
        }

        if (getLevel(enchantments, Enchantments.CHANNELING) > 0 || getLevel(enchantments, Enchantments.LOYALTY) > 0) {
            enchantments.removeIf(containsAny(Enchantments.RIPTIDE));
        }
    }

    @SafeVarargs
    private Predicate<Holder<Enchantment>> containsAny(ResourceKey<Enchantment>... enchantments) {
        return e -> e.unwrapKey().isPresent() && Arrays.asList(enchantments).contains(e.unwrapKey().get());
    }
}
