package io.github.sjouwer.pickblockpro.mixin;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import io.github.sjouwer.pickblockpro.picker.IdPicker;
import io.github.sjouwer.pickblockpro.util.KeyUtil;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.lwjgl.glfw.GLFW;

@Mixin(KeyboardHandler.class)
public class KeyboardMixin {
    @Unique
    private final Minecraft client = Minecraft.getInstance();

    /**
     * Mixin to provide the item ID directly in chat when using CTRL + hotbarslot when chat is open
     */
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    public void getHotbarItemId(long l, int i, KeyEvent keyEvent, CallbackInfo ci) {
        Screen screen = client.screen;
        int key = keyEvent.key();
        if (PickBlockPro.getConfig().hotbarPickerEnabled() &&
                screen instanceof ChatScreen &&
                keyEvent.hasControlDown() &&
                !keyEvent.hasAltDown() &&
                !keyEvent.hasShiftDown() &&
                !KeyUtil.isAltDown() &&
                !KeyUtil.isShiftDown() &&
                key >= GLFW.GLFW_KEY_0 &&
                key <= GLFW.GLFW_KEY_9 &&
                client.player != null) {

            ItemStack itemStack = client.player.getInventory().getItem(key == GLFW.GLFW_KEY_0 ? Inventory.SLOT_OFFHAND : key - GLFW.GLFW_KEY_1);
            String itemId = IdPicker.getItemId(itemStack);

            ((ChatScreenAccessor) screen).getChatField().insertText(itemId);
            ci.cancel();
        }
    }
}
