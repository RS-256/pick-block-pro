package io.github.sjouwer.pickblockpro.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.util.InfoProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class PickBlockOverrides {
    private static final HashMap<Block, ItemStack> blockOverrides = new HashMap<>();
    private static final HashMap<EntityType<?>, ItemStack> entityOverrides = new HashMap<>();
    private static final Gson gson = new Gson();
    private static int errors = 0;

    private PickBlockOverrides() {
    }

    public static ItemStack getBlockOverride(Block block) {
        if (blockOverrides.containsKey(block)) {
            return blockOverrides.get(block).copy();
        }
        return null;
    }

    public static ItemStack getEntityOverride(EntityType<?> entity) {
        if (entityOverrides.containsKey(entity)) {
            return entityOverrides.get(entity).copy();
        }
        return null;
    }

    public static boolean parseOverrides() {
        File file = FileHandler.getOverridesFile();
        if (!file.exists()) {
            PickBlockPro.LOGGER.warn("Failed to load \"{}\" because it doesn't exist (anymore)", file.getName());
            return false;
        }

        try (FileReader reader = new FileReader(file)) {
            JsonElement rootElement = JsonParser.parseReader(reader);
            if (!rootElement.isJsonObject()) {
                PickBlockPro.LOGGER.warn("\"{}\" doesn't appear to be an actual json and could not be loaded", file.getName());
                return false;
            }

            ItemParser itemReader = new ItemParser(VanillaRegistries.createLookup());
            Map<String, JsonElement> objectMap = new HashMap<>();
            rootElement.getAsJsonObject().entrySet().forEach(s -> objectMap.put(s.getKey(), s.getValue()));

            JsonElement blockOverridesElement = objectMap.get("Block to ItemStack");
            if (blockOverridesElement != null) {
                parseBlockOverrides(blockOverridesElement, itemReader);
            }
            else {
                InfoProvider.sendMessage(Component.literal("No Block Overrides found"));
            }

            JsonElement entityOverridesElement = objectMap.get("Entity to ItemStack");
            if (entityOverridesElement != null) {
                parseEntityOverrides(entityOverridesElement, itemReader);
            }
            else {
                InfoProvider.sendMessage(Component.literal("No Entity Overrides found"));
            }

            return true;
        }
        catch (JsonSyntaxException e) {
            PickBlockPro.LOGGER.warn("\"{}\" is not properly formatted and could not be loaded: {}", file.getName(), e.getCause().getMessage());
        }
        catch (IllegalStateException e) {
            PickBlockPro.LOGGER.warn("Unable load Pick Block Overrides, another mod causes registry issues:");
            for (Throwable issue : e.getSuppressed()) {
                PickBlockPro.LOGGER.warn(issue.getMessage());
            }
        }
        catch (IOException e) {
            PickBlockPro.LOGGER.error("Failed to load \"{}\"", file.getName());
            e.printStackTrace();
        }

        return false;
    }

    private static void parseBlockOverrides(JsonElement blockOverridesElement, ItemParser itemReader) {
        blockOverrides.clear();
        errors = 0;
        LinkedHashMap<String, String> overrideMap = gson.fromJson(blockOverridesElement, new TypeToken<LinkedHashMap<String, String>>(){}.getType());
        for (Map.Entry<String, String> entry : overrideMap.entrySet()) {
            Block block = idToBlock(entry.getKey());
            ItemStack stack = idToItemStack(entry.getValue(), itemReader);
            if (block != null && !stack.isEmpty()) {
                blockOverrides.put(block, stack);
            }
        }

        sendResultMessage("block", blockOverrides.size(), errors);
    }

    private static void parseEntityOverrides(JsonElement entityOverridesElement, ItemParser itemReader) {
        entityOverrides.clear();
        errors = 0;
        LinkedHashMap<String, String> overrideMap = gson.fromJson(entityOverridesElement, new TypeToken<LinkedHashMap<String, String>>(){}.getType());
        for (Map.Entry<String, String> entry : overrideMap.entrySet()) {
            EntityType<?> entity = idToEntity(entry.getKey());
            ItemStack stack = idToItemStack(entry.getValue(), itemReader);
            if (entity != null && !stack.isEmpty()) {
                entityOverrides.put(entity, stack);
            }
        }

        sendResultMessage("entity", entityOverrides.size(), errors);
    }

    private static void sendResultMessage(String type, int overrides, int errors) {
        MutableComponent message = Component.literal("Loaded ").withStyle(ChatFormatting.GREEN);
        message.append(Component.literal(String.valueOf(overrides)).withStyle(ChatFormatting.WHITE));
        message.append(Component.literal(" " + type + (overrides == 1 ? " override" : " overrides") + " and encountered ").withStyle(ChatFormatting.DARK_GREEN));
        message.append(Component.literal(String.valueOf(errors)).withStyle(ChatFormatting.WHITE));
        message.append(Component.literal(" error" + (errors == 1 ? "" : "s")).withStyle(ChatFormatting.DARK_GREEN));
        InfoProvider.sendMessage(message);
    }

    private static Block idToBlock(String id) {
        ResourceLocation resourceLocation = stringToId(id);
        Block block = BuiltInRegistries.BLOCK.getValue(resourceLocation);
        if (block.equals(Blocks.AIR)) {
            InfoProvider.sendWarning(Component.literal("Failed to parse Block ID: " + id));
            errors++;
            return null;
        }
        return block;
    }

    private static EntityType<?> idToEntity(String id) {
        Optional<EntityType<?>> entity = EntityType.byString(id);
        if (entity.isPresent()) {
            return entity.get();
        }
        else {
            InfoProvider.sendWarning(Component.literal("Failed to parse Entity ID: " + id));
            errors++;
            return null;
        }
    }

    private static ItemStack idToItemStack(String id, ItemParser itemParser) {
        try {
            ItemParser.ItemResult itemResult = itemParser.parse(new StringReader(id));
            ItemStack stack = new ItemStack(itemResult.item());
            stack.applyComponentsAndValidate(itemResult.components());

            return stack;
        }
        catch (CommandSyntaxException e) {
            InfoProvider.sendWarning(Component.literal("Failed to parse item: " + id));
            InfoProvider.sendError(Component.literal(e.getMessage()));
            errors++;
        }

        return ItemStack.EMPTY;
    }

    private static ResourceLocation stringToId(String id) {
        ResourceLocation resourceLocation = ResourceLocation.tryParse(id);
        if (resourceLocation == null) {
            return ResourceLocation.parse("minecraft:air");
        }
        return resourceLocation;
    }
}