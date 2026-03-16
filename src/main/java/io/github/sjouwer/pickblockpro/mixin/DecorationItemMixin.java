package io.github.sjouwer.pickblockpro.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(HangingEntityItem.class)
public class DecorationItemMixin {

    /**
     * Remove the painting title from the tooltip if the itemStack's custom name is already the same title.
     * Added this mixin because CTRL + Entity Pick on a painting will give the painting with the title in
     * the item name to make it easier to distinguish from other paintings inside the hotbar/inventory.
     */
    //idk how to fix this
//    @Inject(method="appendHoverText", at=@At("TAIL"))
//    public void removeTitleTooltip(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag type, CallbackInfo ci) {
//        if (tooltip.size() > 1 && stack.getHoverName().getString().equals(tooltip.get(1).getString())) {
//            tooltip.remove(1);
//        }
//    }
}
