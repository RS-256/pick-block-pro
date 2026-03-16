package io.github.sjouwer.pickblockpro;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sjouwer.pickblockpro.picker.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.parse("key.categories." + PickBlockPro.NAMESPACE));
    private static final String BASE_KEY = "key." + PickBlockPro.NAMESPACE;

    private KeyBindings() {
    }

    public static void registerKeyBindings() {
        registerPickIdKey();
        registerPickToolKey();
    }

    private static void registerPickIdKey() {
        KeyMapping idPickerKey = new KeyMapping(BASE_KEY + ".idPicker", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
        KeyBindingHelper.registerKeyBinding(idPickerKey);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (idPickerKey.consumeClick()) {
                IdPicker.pickId();
            }
        });
    }

    private static void registerPickToolKey() {
        KeyMapping toolPickerKey = new KeyMapping(BASE_KEY + ".toolPicker", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
        KeyBindingHelper.registerKeyBinding(toolPickerKey);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toolPickerKey.consumeClick()) {
                ToolPicker.pickTool();
            }
        });
    }
}
