package io.github.sjouwer.pickblockpro.util;

import com.mojang.authlib.GameProfile;
import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.config.ModConfig;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class DataComponentUtil {
    private static final ModConfig config = PickBlockPro.getConfig();
    private static final String ID_KEY = "id";
    private static final String COUNT_KEY = "count";
    private static final String LEVEL_KEY = "level";

    private DataComponentUtil() {
    }

    public static void setEntityData(ItemStack stack, Entity entity, boolean addLore) {
        CompoundTag entityCompound = getEntityNbt(entity);
        config.entityTagBlacklist().forEach(entityCompound::remove);
        if (entityCompound.isEmpty()) {
            return;
        }

        stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(entity.getType(), entityCompound));

        if (addLore) {
            addLore(stack, "+Entity Data");
        }
    }

    public static CompoundTag getEntityNbt(Entity entity) {
        TagValueOutput output = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING,
                entity.level().registryAccess()
        );
        entity.saveWithoutId(output);
        CompoundTag entityCompound = output.buildResult();

        /*
        if (entity instanceof Saddleable saddleable && saddleable.isSaddled()) {
            CompoundTag saddleCompound = new CompoundTag();
            saddleCompound.putString(ID_KEY, Items.SADDLE.toString());
            saddleCompound.putInt(COUNT_KEY, 1);
            entityCompound.put("SaddleItem", saddleCompound);
        }
         */

        Identifier resourceLocation = EntityType.getKey(entity.getType());
        entityCompound.putString(ID_KEY, resourceLocation.toString());

        return entityCompound;
    }

    @SuppressWarnings("deprecation")
    public static void setBlockEntityData(ItemStack stack, BlockEntity blockEntity, RegistryAccess registryAccess, boolean addLore) {
        boolean dataAdded = false;
        TagValueOutput output = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING,
                registryAccess
        );
        blockEntity.saveWithFullMetadata(output);
        blockEntity.removeComponentsFromTag(output);
        CompoundTag blockEntityCompound = output.buildResult();

        config.blockEntityTagBlacklist().forEach(blockEntityCompound::remove);
        if (blockEntity instanceof SkullBlockEntity) {
            blockEntityCompound.remove("x");
            blockEntityCompound.remove("y");
            blockEntityCompound.remove("z");
        }

        if (!blockEntityCompound.isEmpty()) {
            BlockItem.setBlockEntityData(stack, blockEntity.getType(), output);
            dataAdded = true;
        }

        DataComponentMap components = blockEntity.collectComponents();
        DataComponentPatch changes = removeBlacklistedComponents(components, config.blockEntityTagBlacklist());
        if (components.size() != changes.size()) {
            stack.applyComponents(components);
            stack.applyComponentsAndValidate(changes);
            dataAdded = true;

            if (components.size() == 1 && components.has(DataComponents.PROFILE)) {
                addLore = false;
            }
        }

        if (addLore && dataAdded) {
            addLore(stack, "+BlockEntity Data");
        }
    }

    private static DataComponentPatch removeBlacklistedComponents(DataComponentMap components, List<String> blacklist) {
        var componentsToDelete = components.stream()
                .filter(c -> isBlacklisted(c, blacklist))
                .map(TypedDataComponent::type)
                .toList();

        DataComponentPatch.Builder changes = DataComponentPatch.builder();
        componentsToDelete.forEach(changes::remove);
        return changes.build();
    }

    private static boolean isBlacklisted(TypedDataComponent<?> component, List<String> blacklist) {
        String typeName = component.type().toString();
        if (typeName.contains(":")) {
            typeName = typeName.substring(typeName.indexOf(":") + 1);
        }

        return blacklist.contains(typeName);
    }

    public static void setBlockStateData(ItemStack stack, BlockState blockState, boolean addLore) {
        Map<String, String> properties = new HashMap<>();
        for (Property<?> property : blockState.getProperties()) {
            String key = property.getName();
            if (!config.blockStateTagBlacklist().contains(key)) {
                String value = blockState.getValue(property).toString().toLowerCase();
                properties.put(key, value);
            }
        }

        if (properties.isEmpty()) {
            return;
        }

        stack.set(DataComponents.BLOCK_STATE, new BlockItemStateProperties(properties));

        if (addLore) {
            addLore(stack, "+BlockState Data");
        }
    }

    public static void addLore(ItemStack stack, String loreLine) {
        Component loreTextLine = Component.literal(loreLine);
        ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        if (!lore.lines().contains(loreTextLine)) {
            stack.set(DataComponents.LORE, lore.withLineAdded(loreTextLine));
        }
    }

    public static void setLightLevel(ItemStack light, int level) {
        BlockItemStateProperties state = light.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        Map<String, String> properties = new HashMap<>(state.properties());
        properties.put(LEVEL_KEY, Integer.toString(level));

        light.set(DataComponents.BLOCK_STATE, new BlockItemStateProperties(properties));
    }

    public static void cycleLightLevel(ItemStack light) {
        BlockItemStateProperties state = light.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        Map<String, String> properties = new HashMap<>(state.properties());

        if (properties.containsKey(LEVEL_KEY)) {
            int lightLvl = Integer.parseInt(properties.get(LEVEL_KEY));
            String newLightLvl = lightLvl == 15 ? "0" : String.valueOf(lightLvl + 1);
            properties.replace(LEVEL_KEY, newLightLvl);
        }
        else {
            properties.put(LEVEL_KEY, "0");
        }

        light.set(DataComponents.BLOCK_STATE, new BlockItemStateProperties(properties));
    }

    public static void setSkullOwner(ItemStack skull, Player player) {
        GameProfile profile = player.getGameProfile();
        ResolvableProfile component = ResolvableProfile.createResolved(profile);
        skull.set(DataComponents.PROFILE, component);
    }

    public static int getAmountStored(ItemStack storage, Item item) {
        final int[] amount = {0};

        if (storage.has(DataComponents.CONTAINER)) {
            ItemContainerContents container = storage.get(DataComponents.CONTAINER);
            container.stream().forEach(stack -> {
                if (stack.getItem().equals(item)) {
                    amount[0] += stack.getCount();
                }
            });
        }

        if (storage.has(DataComponents.BUNDLE_CONTENTS)) {
            BundleContents bundleContents = storage.get(DataComponents.BUNDLE_CONTENTS);
            bundleContents.itemCopyStream().forEach(stack -> {
                if (stack.getItem().equals(item)) {
                    amount[0] += stack.getCount();
                }
            });
        }

        return amount[0];
    }
}
