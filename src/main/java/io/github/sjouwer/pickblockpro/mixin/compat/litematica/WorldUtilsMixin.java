package io.github.sjouwer.pickblockpro.mixin.compat.litematica;

import fi.dy.masa.litematica.materials.MaterialCache;
import fi.dy.masa.litematica.util.RayTraceUtils;
import fi.dy.masa.litematica.util.WorldUtils;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.config.ModConfig;
import io.github.sjouwer.pickblockpro.util.InventoryManager;
import io.github.sjouwer.pickblockpro.util.DataComponentUtil;
import io.github.sjouwer.pickblockpro.util.KeyUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldUtils.class)
public class WorldUtilsMixin {

    /**
     * Mixin to make Litematica's Pick Block use the range, modifiers and inventory management of PBP
     */
    @Inject(method = "doSchematicWorldPickBlock", at = @At("HEAD"), cancellable = true)
    private static void overrideLitematicaPickBlock(boolean closest, Minecraft mc, CallbackInfoReturnable<Boolean> info)
    {
        ModConfig config = PickBlockPro.getConfig();
        if(config.overrideLitematica()) {
            boolean isCreative = mc.player.isCreative();
            BlockPos pos;
            if (closest) {
                pos = RayTraceUtils.getSchematicWorldTraceIfClosest(mc.level, mc.player, config.blockBlockPickRange(mc.player));
            }
            else {
                pos = RayTraceUtils.getFurthestSchematicWorldBlockBeforeVanilla(mc.level, mc.player, config.blockBlockPickRange(mc.player), true);
            }

            if (pos == null) {
                info.setReturnValue(false);
                return;
            }

            Level world = SchematicWorldHandler.getSchematicWorld();
            BlockState state = world.getBlockState(pos);
            ItemStack stack = MaterialCache.getInstance().getRequiredBuildItemForState(state, world, pos);
            if (stack.isEmpty()) {
                info.setReturnValue(true);
                return;
            }

            if (isCreative) {
                if (KeyUtil.isCtrlDown() && state.hasBlockEntity()) {
                    BlockEntity blockEntity = world.getBlockEntity(pos);
                    DataComponentUtil.setBlockEntityData(stack, blockEntity, mc.level.registryAccess(), true);
                }
                if (KeyUtil.isAltDown()) {
                    DataComponentUtil.setBlockStateData(stack, state, true);
                }
            }

            InventoryManager.pickOrPlaceItemInInventory(stack);
            info.setReturnValue(true);
        }
    }
}
