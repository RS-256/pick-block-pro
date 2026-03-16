package io.github.sjouwer.pickblockpro.picker;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.config.ModConfig;
import io.github.sjouwer.pickblockpro.config.PickBlockOverrides;
import io.github.sjouwer.pickblockpro.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariant;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public class BlockPicker {
    private static final Minecraft client = Minecraft.getInstance();
    private static final ModConfig config = PickBlockPro.getConfig();

    private BlockPicker() {
    }

    /**
     * Provide the player with the item of the block or entity they are looking at
     */
    public static void pickBlock() {
        Player player = client.player;
        if (player == null || client.level == null) {
            PickBlockPro.LOGGER.error("Pick Block called outside of play; no world and/or player");
            return;
        }

        if (!config.blockPickEntities() && !config.blockPickBlocks()) {
            InfoProvider.sendError(Component.translatable("text.pickblockpro.message.nothingToPick"));
            return;
        }

        HitResult hit = RaycastUtil.getHit(config.blockBlockPickRange(player), config.entityBlockPickRange(player), !config.blockPickFluids(), !config.blockPickEntities());
        if (hit == null) {
            return;
        }
        ItemStack item = ItemStack.EMPTY;
        if (hit.getType() == HitResult.Type.ENTITY) {
            item = getEntityItemStack(hit, item);
        }

        if (hit.getType() == HitResult.Type.BLOCK && config.blockPickBlocks()) {
            item = getBlockItemStack(hit, item);
        }

        if (item.isEmpty() && hit.getType() == HitResult.Type.MISS && config.blockPickLight()) {
            item = getLightFromSunOrMoon();
        }

        if (!item.isEmpty()) {
            InventoryManager.pickOrPlaceItemInInventory(item);
        }
    }

    private static ItemStack getEntityItemStack(HitResult hit, ItemStack item) {
        Entity entity = ((EntityHitResult) hit).getEntity();

        ItemStack override = PickBlockOverrides.getEntityOverride(entity.getType());
        if (override != null) {
            item = override;
        }

        if (item.isEmpty()) {
            item = entity.getPickResult();
        }

        if (item != null && client.player.isCreative() && KeyUtil.isCtrlDown()) {
            switch (entity) {
                case ItemFrame itemFrame -> item = createFramedItemStack(itemFrame);
                case Painting paintingEntity -> item = createPaintingVariantStack(paintingEntity);
                default -> DataComponentUtil.setEntityData(item, entity, true);
            }
        }

        if (entity instanceof Player player) {
            item = new ItemStack(Items.PLAYER_HEAD);
            DataComponentUtil.setSkullOwner(item, player);
        }

        if (entity instanceof FallingBlockEntity fallingBlock) {
            item = getFallingBlockItemStack(fallingBlock);
        }

        return item == null ? ItemStack.EMPTY : item;
    }

    private static ItemStack createFramedItemStack(ItemFrame itemFrame) {
        ItemStack itemFrameStack = new ItemStack(itemFrame instanceof GlowItemFrame ? Items.GLOW_ITEM_FRAME : Items.ITEM_FRAME);
        ItemStack framedItem = itemFrame.getItem();
        if (framedItem.is(Items.AIR)) {
            return itemFrameStack;
        }

        MutableComponent name = Component.translatable("text.pickblockpro.itemName.framed", framedItem.getHoverName());
        name.setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.YELLOW));
        itemFrameStack.set(DataComponents.CUSTOM_NAME, name);

        DataComponentUtil.setEntityData(itemFrameStack, itemFrame, false);
        return itemFrameStack;
    }

    private static ItemStack createPaintingVariantStack(Painting painting) {
        ItemStack paintingStack = new ItemStack(Items.PAINTING);
        Optional<ResourceKey<PaintingVariant>> key = painting.getVariant().unwrapKey();
        if (key.isPresent()) {
            String translationKey = key.get().identifier().toLanguageKey("painting", "title");
            MutableComponent name = Component.translatable(translationKey);
            name.setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.YELLOW));
            paintingStack.set(DataComponents.CUSTOM_NAME, name);
        }

        DataComponentUtil.setEntityData(paintingStack, painting, false);
        return paintingStack;
    }

    private static ItemStack getFallingBlockItemStack(FallingBlockEntity fallingBlock) {
        ItemStack item = new ItemStack(fallingBlock.getBlockState().getBlock());
        if (client.player.isCreative() && KeyUtil.isAltDown()) {
            DataComponentUtil.setBlockStateData(item, fallingBlock.getBlockState(), true);
        }

        return item;
    }

    private static ItemStack getBlockItemStack(HitResult hit, ItemStack item) {
        BlockPos blockPos = ((BlockHitResult) hit).getBlockPos();
        BlockState state = client.level.getBlockState(blockPos);
        Block block = state.getBlock();

        ItemStack override = PickBlockOverrides.getBlockOverride(block);
        if (override != null) {
            item = override;
        }

        if (item.isEmpty() && block instanceof LiquidBlock) {
            item = state.getFluidState().getType().getBucket().getDefaultInstance();
        }

        if (item.isEmpty()) {
            item = state.getCloneItemStack(client.level, blockPos, false);
        }

        if (!item.isEmpty() && client.player.isCreative()) {
            if (KeyUtil.isCtrlDown() && state.hasBlockEntity()) {
                BlockEntity blockEntity = client.level.getBlockEntity(blockPos);
                DataComponentUtil.setBlockEntityData(item, blockEntity, client.level.registryAccess(), true);
            }
            if (KeyUtil.isAltDown()) {
                DataComponentUtil.setBlockStateData(item, state, true);
            }
        }

        return item;
    }

    private static ItemStack getLightFromSunOrMoon() {
        //Make sure we're in the overworld
        if (client.level.registryAccess() != Level.OVERWORLD) {
            return ItemStack.EMPTY;
        }

        //Do another raycast with a longer reach to make sure there is nothing in the way of the sun or moon
        int distance = client.options.renderDistance().get() * 32;
        HitResult hit = RaycastUtil.getHit(distance, distance, false, false);
        if (hit == null || hit.getType() != HitResult.Type.MISS) {
            return ItemStack.EMPTY;
        }

        float tickDelta = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        long dayTime = client.level.getDayTime();

        if (client.level.dimensionType().hasFixedTime()) {
            return ItemStack.EMPTY;
        }

        double d = Mth.frac((double) dayTime / (double)24000.0F - (double)0.25F);
        double e = (double)0.5F - Math.cos(d * Math.PI) / (double)2.0F;

        double skyAngle = (float)(d * (double)2.0F + e) / 3.0F + .25;
        if (skyAngle > 1) {
            skyAngle --;
        }
        skyAngle *= 360;

        Vec3 playerVector = client.player.getViewVector(tickDelta);
        double playerAngle = Math.atan2(playerVector.y, playerVector.x) * 180 / Math.PI;
        if (playerAngle < 0) {
            playerAngle += 360;
        }

        double angleDifference = skyAngle - playerAngle;

        //Sun
        if (Math.abs(playerVector.z) < 0.076 && Math.abs(angleDifference) < 4.3) {
            return giveOrCycleLight(15);
        }

        //Moon
        if (Math.abs(playerVector.z) < 0.051 && Math.abs(angleDifference - 180) < 3) {
            return giveOrCycleLight(7);
        }

        return ItemStack.EMPTY;
    }

    private static ItemStack giveOrCycleLight(int lightLvl) {
        Player player = client.player;
        ItemStack mainHandStack = player.getMainHandItem();
        if (mainHandStack.is(Items.LIGHT) && player.isCreative()) {
            DataComponentUtil.cycleLightLevel(mainHandStack);
            InventoryManager.updateCreativeSlot(player.getInventory().getSelectedSlot());
            return ItemStack.EMPTY;
        }

        ItemStack light = new ItemStack(Items.LIGHT);
        DataComponentUtil.setLightLevel(light, lightLvl);
        return light;
    }
}
