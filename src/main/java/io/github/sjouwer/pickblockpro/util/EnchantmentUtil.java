package io.github.sjouwer.pickblockpro.util;

import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.item.enchantment.effects.EnchantmentValueEffect;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EnchantmentUtil {
    private static final Minecraft client = Minecraft.getInstance();

    private EnchantmentUtil() {
    }

    public static Holder<Enchantment> getHolder(String name) {
        return getHolder(ResourceLocation.tryParse(name));
    }

    public static Holder<Enchantment> getHolder(ResourceKey<Enchantment> key) {
        return getHolder(key.location());
    }

    public static Holder<Enchantment> getHolder(ResourceLocation resourceLocation) {
        if (client.level == null) {
            return null;
        }

        Optional<Registry<Enchantment>> registry = client.level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (registry.isEmpty()) {
            return null;
        }

        Optional<Holder.Reference<Enchantment>> enchantment = registry.get().get(resourceLocation);
        return enchantment.orElse(null);
    }

    public static int getLevel(ResourceKey<Enchantment> enchantmentKey, ItemStack stack) {
        return EnchantmentHelper.getItemEnchantmentLevel(getHolder(enchantmentKey), stack);
    }

    public static int getLevel(ItemEnchantments.Mutable enchantmentsMutable, ResourceKey<Enchantment> key) {
        return enchantmentsMutable.getLevel(getHolder(key));
    }

    public static boolean isVanillaEnchantment(ResourceLocation resourceLocation) {
        try {
            Field[] enchantments = Enchantments.class.getDeclaredFields();
            for(Field enchantment: enchantments) {
                if (enchantment.getType().equals(ResourceKey.class)) {
                    ResourceKey<?> key = (ResourceKey<?>) enchantment.get(Enchantments.class);
                    if (key.location().equals(resourceLocation)) return true;
                }
            }
        }
        catch (Exception e) {
            return false;
        }

        return false;
    }

    public static double getItemEnchantmentsTotalDamage(ItemStack stack, EntityType<?> entityType) {
        List<Double> damage = new ArrayList<>();
        EnchantmentHelper
                .getEnchantmentsForCrafting(stack)
                .keySet()
                .forEach(en -> en.value().getEffects(EnchantmentEffectComponents.DAMAGE)
                .forEach(ef -> damage.add(getEffectDamage(ef, EnchantmentHelper.getItemEnchantmentLevel(en, stack), entityType))));

        return damage.stream().reduce(0d, Double::sum);
    }

    public static double getEffectDamage(ConditionalEffect<EnchantmentValueEffect> effectEntry, int level, EntityType<?> entityType) {
        float effectDamage = effectEntry.effect().process(level, RandomSource.create(), 0);

        if (effectEntry.requirements().isPresent() && effectEntry.requirements().get() instanceof LootItemEntityPropertyCondition condition) {
            if (condition.predicate().isPresent()) {
                EntityPredicate predicate = condition.predicate().get();
                if (predicate.entityType().isPresent()) {
                    return predicate.entityType().get().matches(entityType) ? effectDamage : 0;
                }
            }
        }

        return effectDamage;
    }
}
