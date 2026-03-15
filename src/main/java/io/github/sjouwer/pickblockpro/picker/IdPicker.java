package io.github.sjouwer.pickblockpro.picker;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.config.ModConfig;
import io.github.sjouwer.pickblockpro.mixin.BucketItemAccessor;
import io.github.sjouwer.pickblockpro.mixin.VerticallyAttachableBlockItemAccessor;
import io.github.sjouwer.pickblockpro.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;

public class IdPicker {
    private static final Minecraft client = Minecraft.getInstance();
    private static final ModConfig config = PickBlockPro.getConfig();

    private IdPicker() {
    }

    /**
     * Provide the player with the configured ID of the block or entity they are looking at
     */
    public static void pickId() {
        if (client.player == null || client.level == null) {
            PickBlockPro.LOGGER.error("Pick ID called outside of play; no world and/or player");
            return;
        }

        if (!config.idPickEntities() && !config.idPickBlocks()) {
            InfoProvider.sendError(Component.translatable("text.pickblockpro.message.nothingToPick"));
            return;
        }

        HitResult hit = RaycastUtil.getHit(config.blockIdPickRange(client.player), config.entityIdPickRange(client.player), !config.idPickFluids(), !config.idPickEntities());
        if (hit == null) {
            return;
        }

        Component id = Component.empty();
        if (hit instanceof EntityHitResult entityHit) {
            id = getEntityDataAsText(entityHit.getEntity());
        }

        if (hit instanceof BlockHitResult blockHit && config.idPickBlocks()) {
            id = getBlockDataAsText(blockHit.getBlockPos());
        }

        if (id.getString().isEmpty()) {
            return;
        }

        if (config.copyToClipboard()){
            client.keyboardHandler.setClipboard(id.getString());
            InfoProvider.sendMessage(Component.translatable("text.pickblockpro.message.copied").withStyle(ChatFormatting.DARK_GREEN));
        }

        InfoProvider.sendMessage(id);
    }

    private static Component getEntityDataAsText(Entity entity) {
        return (Screen.hasControlDown() && config.tagPickerEnabled()) ? getEntityTag(entity) : getEntityId(entity);
    }

    private static Component getBlockDataAsText(BlockPos blockPos) {
        BlockState blockState = client.level.getBlockState(blockPos);
        if (Screen.hasControlDown() && config.tagPickerEnabled() && blockState.hasBlockEntity()) {
            BlockEntity blockEntity = client.level.getBlockEntity(blockPos);
            return getBlockEntityTag(blockEntity);
        }

        return getBlockId(blockState);
    }

    /**
     * Method to get the configured ID of a block
     * @param blockState Block to get the ID from
     * @return ID as Text
     */
    public static Component getBlockId(BlockState blockState) {
        String fullId = BuiltInRegistries.BLOCK.getKey(blockState.getBlock()).toString();

        if (!config.addNamespace()) {
            fullId = fullId.substring(fullId.indexOf(":") + 1);
        }

        if (config.addProperties() && !blockState.getProperties().isEmpty()) {
            return Component.literal(fullId).append(getBlockStateTag(blockState));
        }

        return Component.literal(fullId);
    }

    /**
     * Method to get the configured tag of a BlockState
     * @param blockState BlockState to get the tag from
     * @return Tag as Text
     */
    public static Component getBlockStateTag(BlockState blockState) {
        Map<String, String> properties = new HashMap<>();
        for (Property<?> property : blockState.getProperties()) {
            String key = property.getName();
            if (!config.blockStateTagIdBlacklist().contains(key)) {
                String value = blockState.getValue(property).toString();
                properties.put(key, value);
            }
        }

        return Component.literal(convertBlockState(new BlockItemStateProperties(properties)));
    }

    /**
     * Method to get the configured tag of a BlockEntity
     * @param blockEntity BlockEntity to get the tag from
     * @return Tag as Text
     */
    public static Component getBlockEntityTag(BlockEntity blockEntity) {
        CompoundTag tag = blockEntity.saveWithoutMetadata(client.level.registryAccess());
        config.blockEntityTagIdBlacklist().forEach(tag::remove);

        return config.prettyTagEnabled() ? NbtUtils.toPrettyComponent(tag) : Component.literal(tag.toString());
    }

    /**
     * Method to get the configured ID of an entity
     * @param entity Entity to get the ID from
     * @return ID as Text
     */
    public static Component getEntityId(Entity entity) {
        String fullId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        if (!config.addNamespace() && fullId.contains(":")) {
            fullId = fullId.substring(fullId.indexOf(":") + 1);
        }

        return Component.literal(fullId);
    }

    /**
     * Method to get the configured tag of an entity
     * @param entity Entity to get the tag from
     * @return Tag as Text
     */
    public static Component getEntityTag(Entity entity) {
        CompoundTag entityTag = DataComponentUtil.getEntityNbt(entity);
        config.entityTagIdBlacklist().forEach(entityTag::remove);
        return config.prettyTagEnabled() ? NbtUtils.toPrettyComponent(entityTag) : Component.literal(entityTag.toString());
    }

    /**
     * Method to get the configured ID of an item
     * @param itemStack Item to get the ID from
     * @return ID as String
     */
    public static String getItemId(ItemStack itemStack) {
        BlockItemStateProperties blockState = itemStack.getComponents().get(DataComponents.BLOCK_STATE);

        String fullId = "";
        if (config.convertItemToBlock()) {
            fullId = convertToBlockId(itemStack, blockState);
        }

        if (fullId.isEmpty()) {
            fullId = BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString();
        }

        if (!config.addNamespace()) {
            fullId = fullId.substring(fullId.indexOf(":") + 1);
        }

        if (config.addProperties() && blockState != null) {
            fullId = fullId + convertBlockState(blockState);
        }

        return fullId;
    }

    private static String convertBlockState(BlockItemStateProperties blockState) {
        StringBuilder properties = new StringBuilder();
        StringJoiner stateJoiner = new StringJoiner(",");

        blockState.properties().forEach((key, value) -> stateJoiner.add(key + "=" + value));

        properties.append("[");
        properties.append(stateJoiner);
        properties.append("]");

        return properties.toString();
    }

    private static String convertToBlockId(ItemStack itemStack, BlockItemStateProperties blockState) {
        String id = "";

        Item item = itemStack.getItem();
        if (item instanceof BucketItem && !(item instanceof MobBucketItem)) {
            Fluid fluid = ((BucketItemAccessor) item).getFluid();
            id = BuiltInRegistries.FLUID.getKey(fluid).toString();
        }
        else {
            Block block;
            if (blockState != null && blockState.properties().containsKey("facing") && item instanceof StandingAndWallBlockItem) {
                block = ((VerticallyAttachableBlockItemAccessor) item).getWallBlock();
            }
            else {
                block = Block.byItem(item);
            }

            if (block != Blocks.AIR) {
                id = BuiltInRegistries.BLOCK.getKey(block).toString();
            }
        }

        return id;
    }
}
