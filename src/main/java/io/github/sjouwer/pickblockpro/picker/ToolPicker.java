package io.github.sjouwer.pickblockpro.picker;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.config.ModConfig;
import io.github.sjouwer.pickblockpro.util.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Arrays;
import java.util.List;

import static net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE;
import static io.github.sjouwer.pickblockpro.util.EnchantmentUtil.getLevel;

public class ToolPicker {
    private static final Minecraft client = Minecraft.getInstance();
    private static final ModConfig config = PickBlockPro.getConfig();
    private static final List<Block> shearable = Arrays.asList(
            Blocks.COBWEB, Blocks.VINE, Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT, Blocks.WEEPING_VINES,
            Blocks.TWISTING_VINES, Blocks.DEAD_BUSH, Blocks.FERN, Blocks.LARGE_FERN, Blocks.GLOW_LICHEN,
            Blocks.HANGING_ROOTS, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS,
            Blocks.TRIPWIRE, Blocks.NETHER_SPROUTS);

    private ToolPicker() {
    }

    /**
     * Provide the player with the best tool to break the block or kill the entity they are looking at
     */
    public static void pickTool() {
        if (client.player == null || client.level == null) {
            PickBlockPro.LOGGER.error("Pick Tool called outside of play; no world and/or player");
            return;
        }

        HitResult hit = RaycastUtil.getHit(config.blockToolPickRange(client.player), config.entityToolPickRange(client.player), !config.toolPickFluids(), false);
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            return;
        }

        if (hit.getType() == HitResult.Type.ENTITY) {
            Entity entity = ((EntityHitResult) hit).getEntity();
            if (entity instanceof LivingEntity livingEntity) {
                WeaponPicker.giveOrSwitchWeapon(livingEntity.getType());
            }
        }
        else {
            BlockPos blockPos = ((BlockHitResult) hit).getBlockPos();
            BlockState state = client.level.getBlockState(blockPos);
            giveOrSwitchTool(state);
        }
    }

    private static ItemStack findBestTool(BlockState state) {
        Inventory inventory = client.player.getInventory();

        ItemStack bestTool = ItemStack.EMPTY;
        boolean foundTool = false;
        float bestToolScore = -1;
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!isSuitableTool(stack, state)) {
                continue;
            }

            foundTool = true;
            if (stack.getDamageValue() > 0 && stack.getMaxDamage() - stack.getDamageValue() <= config.durabilityThreshold()) {
                continue;
            }

            float score = calculateToolScore(stack, state);
            if (score > bestToolScore || (!bestTool.isEmpty() && score == bestToolScore && stack.getDamageValue() < bestTool.getDamageValue())) {
                bestTool = stack;
                bestToolScore = score;
            }
        }

        if (foundTool && bestTool.isEmpty()) {
            InfoProvider.sendWarning(Component.translatable("text.pickblockpro.message.allToolsBelowThreshold"));
        }

        return bestTool;
    }

    @SuppressWarnings("deprecation")
    private static boolean isSuitableTool(ItemStack stack, BlockState state) {
        if (stack.is(Items.SHEARS) && (state.is(BlockTags.WOOL) || shearable.contains(state.getBlock()))) {
            return true;
        }
        if (stack.is(ItemTags.SWORDS) && state.is(Blocks.BAMBOO)) {
            return true;
        }
        if (stack.is(Items.BUCKET) && (state.liquid() || state.is(Blocks.POWDER_SNOW))) {
            return true;
        }
        if (stack.is(Items.BRUSH) && state.getBlock() instanceof BrushableBlock) {
            return true;
        }
        return stack.isCorrectToolForDrops(state);
    }

    private static float calculateToolScore(ItemStack stack, BlockState state) {
        float score = 0;

        if (stack.is(ItemTags.SWORDS) && state.is(Blocks.BAMBOO) && config.preferSwordForBamboo()
                || stack.is(Items.SHEARS) && shearable.contains(state.getBlock())
                || state.getBlock() instanceof BrushableBlock) {
            score += 100000000;
        }

        score += stack.getDestroySpeed(state) * stack.getMaxDamage() * 1000;

        if (config.preferSilkTouch()) {
            score += getLevel(Enchantments.SILK_TOUCH, stack) * 400;
            score += getLevel(Enchantments.FORTUNE, stack) * 100;
        }
        else {
            score += getLevel(Enchantments.FORTUNE, stack) * 150;
            score += getLevel(Enchantments.SILK_TOUCH, stack) * 100;
        }

        if (config.preferEfficiency()) {
            score += getLevel(Enchantments.EFFICIENCY, stack) * 500;
        }
        else {
            score += getLevel(Enchantments.EFFICIENCY, stack) * 10;
        }

        score += getLevel(Enchantments.UNBREAKING, stack);
        score += getLevel(Enchantments.MENDING, stack) * 5;

        return score;
    }

    /**
     * Give the player a fully enchanted tool
     * Only works in creative mode
     * @param tool Tool type to give and enchant
     */
    public static void giveTool(Tools tool) {
        if (!client.player.isCreative()) {
            InfoProvider.sendError(Component.translatable("text.pickblockpro.message.creativeRequired"));
            return;
        }

        ItemStack toolStack = config.getToolItemStack(tool);
        InventoryManager.pickOrPlaceItemInInventory(toolStack);
    }

    private static void giveOrSwitchTool(BlockState state) {
        ItemStack bestTool = client.player.isCreative()
                ? createBestTool(state)
                : findBestTool(state);

        if (!bestTool.isEmpty()) {
            InventoryManager.pickOrPlaceItemInInventory(bestTool);
        }
    }

    /**
     * Get the best available tool with configured enchantments of the provided tool type
     * @param state BlockState
     * @return Best available tool as ItemStack
     */
    public static ItemStack createBestTool(BlockState state) {
        Tools tool = getMostSuitableTool(state);
        if (tool == null) {
            return ItemStack.EMPTY;
        }

        return config.getToolItemStack(tool);
    }

    @SuppressWarnings("deprecation")
    private static Tools getMostSuitableTool(BlockState state) {
        if (state.is(BlockTags.WOOL) || shearable.contains(state.getBlock())) {
            return Tools.SHEARS;
        }
        if (state.is(Blocks.BAMBOO) && config.preferSwordForBamboo()) {
            return Tools.SWORD;
        }
        if (state.getBlock() instanceof BrushableBlock) {
            return Tools.BRUSH;
        }
        if (state.liquid() || state.is(Blocks.POWDER_SNOW)) {
            return Tools.BUCKET;
        }
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
            return Tools.PICKAXE;
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
            return Tools.AXE;
        }
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            return Tools.SHOVEL;
        }
        if (state.is(BlockTags.MINEABLE_WITH_HOE)) {
            return Tools.HOE;
        }

        return null;
    }

    public static void addConfiguredToolsToOpUtilities() {
        if (config.addToolsToOpUtilities() && config.enchantTools()) {
            ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.OP_BLOCKS).register(entries -> {
                for(Tools tool : Tools.values()) {
                    if (tool == Tools.BUCKET || tool == Tools.SWORD && config.addWeaponsToOpUtilities()) {
                        continue;
                    }
                    entries.accept(config.getToolItemStack(tool));
                }
            });
        }
    }

    public enum Tools {
        PICKAXE,
        AXE,
        SHOVEL,
        HOE,
        SWORD,
        SHEARS,
        BUCKET,
        FISHING_ROD,
        BRUSH
    }
}
